package use_case.trade_import;

/** Thrown when a trade file cannot be read; the message tells the user what to fix. */
public class TradeFileException extends Exception {

  /** Creates a new {@code TradeFileException}. */
  public TradeFileException(String message) {
    super(message);
  }
}
