package use_case.trade_import;

/** One trade from the file and whether it can be imported. */
public final class CheckedTrade {
  /** What importing would do with a trade. */
  public enum Status {
    /** The trade can be imported. */
    READY,
    /** The portfolio already has this trade, so importing it again would double it. */
    DUPLICATE,
    /** The trade breaks a rule or cannot be read. */
    PROBLEM
  }

  private final TradeFileRow row;
  private final Status status;
  private final String reason;

  /**
   * Creates a checked trade.
   *
   * @param row the trade as written in the file
   * @param status whether it can be imported
   * @param reason why it cannot be imported, or "" if it can
   */
  public CheckedTrade(TradeFileRow row, Status status, String reason) {
    this.row = row;
    this.status = status;
    this.reason = reason;
  }

  public TradeFileRow getRow() {
    return row;
  }

  public Status getStatus() {
    return status;
  }

  public String getReason() {
    return reason;
  }
}
