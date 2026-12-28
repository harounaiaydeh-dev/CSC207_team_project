package use_case.trade_import;

/** One trade exactly as it was written in the user's file, before any of it is checked. */
public final class TradeFileRow {
  private final int line;
  private final String date;
  private final String type;
  private final String ticker;
  private final String quantity;
  private final String price;
  private final String assetClass;

  /**
   * Creates a row. A missing value is an empty string, never null.
   *
   * @param line the line of the file the trade starts on, counting from 1
   * @param date the trade date as written
   * @param type the kind of trade as written, e.g. "BUY"
   * @param ticker the ticker as written
   * @param quantity the number of shares, or the dollar amount for cash, as written
   * @param price the price per share as written
   * @param assetClass the asset class as written, or "" to detect it from the ticker
   */
  public TradeFileRow(
      int line,
      String date,
      String type,
      String ticker,
      String quantity,
      String price,
      String assetClass) {
    this.line = line;
    this.date = date;
    this.type = type;
    this.ticker = ticker;
    this.quantity = quantity;
    this.price = price;
    this.assetClass = assetClass;
  }

  public int getLine() {
    return line;
  }

  public String getDate() {
    return date;
  }

  public String getType() {
    return type;
  }

  public String getTicker() {
    return ticker;
  }

  public String getQuantity() {
    return quantity;
  }

  public String getPrice() {
    return price;
  }

  public String getAssetClass() {
    return assetClass;
  }
}
