package data_access;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import use_case.trade_import.TradeFileDataAccessInterface;
import use_case.trade_import.TradeFileException;
import use_case.trade_import.TradeFileRow;

/**
 * Reads trades from a comma-separated (CSV) file, such as one saved from a spreadsheet.
 *
 * <p>The columns may be in any order and extra ones are ignored. Lines above the headings are
 * skipped, because brokers often put an account summary there.
 */
public class CsvTradeFileReader implements TradeFileDataAccessInterface {
  static final int MAX_TRADES = 2000;
  private static final long MAX_BYTES = 5_000_000;
  private static final int HEADING_SEARCH_LINES = 30;

  /** The headings accepted for each column, the documented one first. */
  private static final List<List<String>> HEADINGS =
      List.of(
          List.of("date", "trade date", "transaction date"),
          List.of("type", "action", "transaction type", "side"),
          List.of("ticker", "symbol"),
          List.of("quantity", "shares", "qty", "units"),
          List.of("price", "price per share", "unit price", "share price"),
          List.of("asset class", "asset type"));

  /** Every column but the last, asset class, must be in the file. */
  private static final int REQUIRED_COLUMNS = 5;

  @Override
  public List<TradeFileRow> readTrades(Path file) throws TradeFileException {
    List<Record> records = parse(readText(file));
    int headingIndex = -1;
    int[] columns = {};
    for (int i = 0; i < Math.min(records.size(), HEADING_SEARCH_LINES); i++) {
      columns = findColumns(records.get(i).values);
      if (Arrays.stream(columns).limit(REQUIRED_COLUMNS).allMatch(column -> column >= 0)) {
        headingIndex = i;
        break;
      }
    }
    if (headingIndex < 0) {
      throw new TradeFileException(
          "This file needs a first row with the headings Date, Type, Ticker, Quantity and Price.");
    }

    List<TradeFileRow> rows = new ArrayList<>();
    for (Record entry : records.subList(headingIndex + 1, records.size())) {
      rows.add(
          new TradeFileRow(
              entry.line,
              entry.get(columns[0]),
              entry.get(columns[1]),
              entry.get(columns[2]),
              entry.get(columns[3]),
              entry.get(columns[4]),
              entry.get(columns[5])));
    }
    if (rows.isEmpty()) {
      throw new TradeFileException("This file has headings but no trades below them.");
    }
    if (rows.size() > MAX_TRADES) {
      throw new TradeFileException(
          String.format(
              Locale.CANADA,
              "This file has %,d trades. Split it into files of %,d or fewer.",
              rows.size(),
              MAX_TRADES));
    }
    return rows;
  }

  private static String readText(Path file) throws TradeFileException {
    try {
      if (Files.size(file) > MAX_BYTES) {
        throw new TradeFileException("This file is too large. Choose one under 5 MB.");
      }
      String text;
      try {
        text = Files.readString(file, StandardCharsets.UTF_8);
      } catch (CharacterCodingException e) {
        // Excel on Windows can save accented letters in the older Western encoding.
        text = Files.readString(file, StandardCharsets.ISO_8859_1);
      }
      // Excel marks UTF-8 files with an invisible character that would hide the first heading.
      return text.startsWith("\uFEFF") ? text.substring(1) : text;
    } catch (IOException e) {
      throw new TradeFileException("Could not open this file. Check that it still exists.");
    }
  }

  /** Returns the position of each column in a row of headings, or -1 for one it does not have. */
  private static int[] findColumns(List<String> values) {
    List<String> names = new ArrayList<>();
    for (String value : values) {
      names.add(value.strip().toLowerCase(Locale.ROOT));
    }
    int[] columns = new int[HEADINGS.size()];
    for (int i = 0; i < columns.length; i++) {
      columns[i] =
          HEADINGS.get(i).stream()
              .mapToInt(names::indexOf)
              .filter(at -> at >= 0)
              .findFirst()
              .orElse(-1);
    }
    return columns;
  }

  /**
   * Splits CSV text into its non-blank records. A value in double quotes may contain commas, line
   * breaks, and quotes written twice.
   */
  private static List<Record> parse(String text) throws TradeFileException {
    List<Record> records = new ArrayList<>();
    List<String> values = new ArrayList<>();
    StringBuilder value = new StringBuilder();
    boolean quoted = false;
    int line = 1;
    int startLine = 1;
    for (int i = 0; i <= text.length(); i++) {
      boolean end = i == text.length();
      char c = end ? '\n' : text.charAt(i);
      if (quoted && !end) {
        if (c != '"') {
          value.append(c);
        } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
          value.append(c);
          i++;
        } else {
          quoted = false;
        }
      } else if (quoted) {
        throw new TradeFileException(
            "The quotation mark opened on line " + startLine + " is never closed.");
      } else if (c == '"' && value.toString().isBlank()) {
        value.setLength(0);
        quoted = true;
      } else if (c == ',') {
        values.add(value.toString());
        value.setLength(0);
      } else if (c == '\n' || c == '\r') {
        values.add(value.toString());
        value.setLength(0);
        if (values.stream().anyMatch(entry -> !entry.isBlank())) {
          records.add(new Record(startLine, values));
        }
        values = new ArrayList<>();
      } else {
        value.append(c);
      }
      // A Windows line ends in \r\n, which counts once.
      if (c == '\n' || c == '\r' && (i + 1 >= text.length() || text.charAt(i + 1) != '\n')) {
        line++;
      }
      if (!quoted && values.isEmpty() && value.length() == 0) {
        startLine = line;
      }
    }
    return records;
  }

  /** The values on one line, or on several if a quoted value contains line breaks. */
  private static final class Record {
    private final int line;
    private final List<String> values;

    Record(int line, List<String> values) {
      this.line = line;
      this.values = values;
    }

    String get(int column) {
      return column < 0 || column >= values.size() ? "" : values.get(column).strip();
    }
  }
}
