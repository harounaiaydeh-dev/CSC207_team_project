package use_case.trade_import;

import entity.AssetClass;
import entity.Security;
import entity.TransactionType;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.regex.Pattern;

/** The values of one row in the file, once each has been read and passed the simple rules. */
final class ParsedTrade {
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("uuuu-M-d").withResolverStyle(ResolverStyle.STRICT);

  /** Digits with optional thousands commas and decimals, e.g. 1,250.5 or .5, as in the form. */
  private static final Pattern NUMBER =
      Pattern.compile("-?(\\d{1,3}(,\\d{3})+(\\.\\d+)?|\\d+(\\.\\d*)?|\\.\\d+)");

  final TransactionType type;
  final String ticker;

  /** The asset class written in the file, or null to detect it from the ticker. */
  final AssetClass assetClass;

  final double quantity;
  final double price;
  final LocalDate date;

  private ParsedTrade(
      TransactionType type,
      String ticker,
      AssetClass assetClass,
      double quantity,
      double price,
      LocalDate date) {
    this.type = type;
    this.ticker = ticker;
    this.assetClass = assetClass;
    this.quantity = quantity;
    this.price = price;
    this.date = date;
  }

  /**
   * Reads one row.
   *
   * @param row the row as written in the file
   * @param today the latest date a trade may have
   * @throws IllegalArgumentException if a value is missing or not allowed; the message says why
   */
  static ParsedTrade parse(TradeFileRow row, LocalDate today) {
    final LocalDate date = parseDate(row.getDate(), today);
    String typeName = row.getType().strip().toUpperCase(Locale.ROOT);
    String ticker = row.getTicker().strip().toUpperCase(Locale.ROOT);
    TransactionType type;
    boolean cashType = false;
    switch (typeName) {
      case "BUY":
      case "BOUGHT":
        type = TransactionType.BUY;
        break;
      case "SELL":
      case "SOLD":
        type = TransactionType.SELL;
        break;
      case "DEPOSIT":
        type = TransactionType.BUY;
        cashType = true;
        break;
      case "WITHDRAW":
      case "WITHDRAWAL":
        type = TransactionType.SELL;
        cashType = true;
        break;
      case "":
        throw new IllegalArgumentException("The type is missing.");
      default:
        throw new IllegalArgumentException(
            "Type must be BUY, SELL, DEPOSIT or WITHDRAW, not \"" + row.getType().strip() + "\".");
    }
    if (cashType && !ticker.isEmpty() && !Security.isCashTicker(ticker)) {
      throw new IllegalArgumentException("Leave the ticker blank for a deposit or withdrawal.");
    }

    AssetClass assetClass = parseAssetClass(row.getAssetClass());
    if (cashType || Security.isCashTicker(ticker)) {
      double amount = parseNumber(row.getQuantity(), "Amount");
      if (!row.getPrice().isBlank()
          && parseNumber(row.getPrice(), "Price") != Security.CASH_PRICE) {
        throw new IllegalArgumentException(
            "For cash, put the dollar amount under Quantity and leave Price blank.");
      }
      return new ParsedTrade(
          type, Security.CASH_TICKER, AssetClass.CASH, amount, Security.CASH_PRICE, date);
    }
    if (ticker.isEmpty()) {
      throw new IllegalArgumentException("The ticker is missing.");
    }
    if (assetClass == AssetClass.CASH) {
      throw new IllegalArgumentException("Use DEPOSIT or WITHDRAW to import cash.");
    }
    return new ParsedTrade(
        type,
        ticker,
        assetClass,
        parseNumber(row.getQuantity(), "Quantity"),
        parseNumber(row.getPrice(), "Price"),
        date);
  }

  private static LocalDate parseDate(String text, LocalDate today) {
    if (text.isBlank()) {
      throw new IllegalArgumentException("The date is missing.");
    }
    LocalDate date;
    try {
      date = LocalDate.parse(text.strip().replace('/', '-'), DATE);
    } catch (DateTimeException e) {
      // 03/04/2026 could be March or April, so guessing might record the wrong day.
      throw new IllegalArgumentException("Date must look like 2026-11-29 (year-month-day).");
    }
    if (date.isAfter(today)) {
      throw new IllegalArgumentException("Trade date can't be in the future.");
    }
    return date;
  }

  private static double parseNumber(String text, String name) {
    String cleaned = text.strip();
    if (cleaned.isEmpty()) {
      throw new IllegalArgumentException(name + " is missing.");
    }
    if (cleaned.startsWith("$")) {
      cleaned = cleaned.substring(1).strip();
    }
    if (!NUMBER.matcher(cleaned).matches()) {
      throw new IllegalArgumentException(name + " must be a number, not \"" + text.strip() + "\".");
    }
    double number = Double.parseDouble(cleaned.replace(",", ""));
    if (!Double.isFinite(number) || number <= 0) {
      throw new IllegalArgumentException(name + " must be greater than 0.");
    }
    return number;
  }

  private static AssetClass parseAssetClass(String name) {
    if (name.isBlank()) {
      return null;
    }
    try {
      return AssetClass.valueOf(name.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Asset class must be STOCK, BOND, COMMODITY or blank.");
    }
  }
}
