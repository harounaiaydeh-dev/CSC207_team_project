package interface_adapter.trade_import;

/** One line of the import preview, ready to display. */
public class TradeImportTableRow {
  /** Shown for a trade that can be imported. */
  public static final String READY = "Ready";

  /** Shown for a trade the portfolio already has. */
  public static final String DUPLICATE = "Skipped";

  /** Shown for a trade with something wrong. */
  public static final String PROBLEM = "Needs fixing";

  private final String[] cells;
  private final String status;
  private final String note;

  /**
   * Creates a row.
   *
   * @param status {@link #READY}, {@link #DUPLICATE} or {@link #PROBLEM}
   * @param note why the trade will not be imported, or ""
   * @param cells the line number, date, type, ticker, quantity and price
   */
  public TradeImportTableRow(String status, String note, String... cells) {
    this.status = status;
    this.note = note;
    this.cells = cells.clone();
  }

  /** Returns the line number, date, type, ticker, quantity and price. */
  public String[] getCells() {
    return cells.clone();
  }

  public String getStatus() {
    return status;
  }

  public String getNote() {
    return note;
  }
}
