package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.trade_import.TradeFileException;
import use_case.trade_import.TradeFileRow;

class CsvTradeFileReaderTest {
  private static final String HEADINGS = "Date,Type,Ticker,Quantity,Price\n";

  @TempDir Path folder;

  @Test
  void readsEachColumn() throws Exception {
    List<TradeFileRow> rows =
        read("Date,Type,Ticker,Quantity,Price,Asset class\n2026-01-20,BUY,GLD,10,185.50,COMMODITY");

    assertEquals(1, rows.size());
    assertRow(rows.get(0), 2, "2026-01-20", "BUY", "GLD", "10", "185.50", "COMMODITY");
  }

  @Test
  void columnsMayBeReorderedRenamedAndSurroundedByOthers() throws Exception {
    List<TradeFileRow> rows =
        read(
            "Account,Symbol,ACTION, Shares ,Price per share,Trade Date\nX1,AAPL,Buy,3,9.5,2026-01-20");

    assertRow(rows.get(0), 2, "2026-01-20", "Buy", "AAPL", "3", "9.5", "");
  }

  @Test
  void quotedValuesMayContainCommasQuotesAndLineBreaks() throws Exception {
    List<TradeFileRow> rows =
        read(
            "Note,Date,Type,Ticker,Quantity,Price\n"
                + "\"first, \"\"big\"\"\nbuy\",2026-01-20,BUY,AAPL,\"1,250.5\",\"$1,000.00\"\n"
                + ",2026-01-21,SELL,AAPL,1,9");

    assertRow(rows.get(0), 2, "2026-01-20", "BUY", "AAPL", "1,250.5", "$1,000.00", "");
    assertEquals(4, rows.get(1).getLine(), "the line break inside the note counts as a line");
  }

  @Test
  void windowsLinesBlankLinesAndHiddenMarkAreHandled() throws Exception {
    List<TradeFileRow> rows =
        read(
            "\uFEFFDate,Type,Ticker,Quantity,Price\r\n\r\n2026-01-20,BUY,AAPL,1,2\r\n,,,,\r\n"
                + "2026-01-21,BUY,AAPL,1,2\r\n");

    assertEquals(2, rows.size());
    assertEquals(3, rows.get(0).getLine());
    assertEquals(5, rows.get(1).getLine());
  }

  @Test
  void accountSummaryAboveTheHeadingsIsSkipped() throws Exception {
    List<TradeFileRow> rows =
        read("Account,123\nPrinted,2026-02-01\n\n" + HEADINGS + "2026-01-20,BUY,AAPL,1,2");

    assertEquals(1, rows.size());
    assertEquals(5, rows.get(0).getLine());
  }

  @Test
  void shortRowsHaveEmptyValues() throws Exception {
    assertRow(read(HEADINGS + "2026-01-20,BUY").get(0), 2, "2026-01-20", "BUY", "", "", "", "");
  }

  @Test
  void readsFilesInTheOlderExcelEncoding() throws Exception {
    List<TradeFileRow> rows =
        read(
            "Date,Type,Ticker,Quantity,Price,Note\n2026-01-20,BUY,AAPL,1,2,café",
            StandardCharsets.ISO_8859_1);

    assertEquals("AAPL", rows.get(0).getTicker());
  }

  @Test
  void explainsFilesThatAreNotTradeTables() {
    assertTrue(failure("").contains("Date, Type, Ticker, Quantity and Price"));
    assertTrue(failure("Date,Ticker,Quantity,Price\n2026-01-20,AAPL,1,2").contains("headings"));
    assertTrue(failure(HEADINGS).contains("no trades"));
    assertTrue(failure(HEADINGS + "2026-01-20,\"BUY,AAPL,1,2").contains("line 2"));
    String row = "2026-01-20,BUY,AAPL,1,2\n";
    assertTrue(failure(HEADINGS + row.repeat(CsvTradeFileReader.MAX_TRADES + 1)).contains("2,001"));
  }

  @Test
  void explainsMissingFile() {
    TradeFileException failure =
        assertThrows(
            TradeFileException.class,
            () -> new CsvTradeFileReader().readTrades(folder.resolve("gone.csv")));
    assertTrue(failure.getMessage().startsWith("Could not open this file"));
  }

  @Test
  void exampleInTheDocumentationIsReadable() throws Exception {
    assertEquals(4, new CsvTradeFileReader().readTrades(Path.of("docs/example-trades.csv")).size());
  }

  private List<TradeFileRow> read(String text) throws Exception {
    return read(text, StandardCharsets.UTF_8);
  }

  private List<TradeFileRow> read(String text, Charset encoding) throws Exception {
    Path file = folder.resolve("trades.csv");
    Files.writeString(file, text, encoding);
    return new CsvTradeFileReader().readTrades(file);
  }

  private String failure(String text) {
    try {
      Files.writeString(folder.resolve("trades.csv"), text);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    return assertThrows(
            TradeFileException.class,
            () -> new CsvTradeFileReader().readTrades(folder.resolve("trades.csv")))
        .getMessage();
  }

  private static void assertRow(
      TradeFileRow row,
      int line,
      String date,
      String type,
      String ticker,
      String quantity,
      String price,
      String assetClass) {
    assertEquals(line, row.getLine());
    assertEquals(
        List.of(date, type, ticker, quantity, price, assetClass),
        List.of(
            row.getDate(),
            row.getType(),
            row.getTicker(),
            row.getQuantity(),
            row.getPrice(),
            row.getAssetClass()));
  }
}
