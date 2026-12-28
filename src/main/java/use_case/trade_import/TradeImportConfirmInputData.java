package use_case.trade_import;

import java.util.List;

/** Input for importing the ready trades of a preview the user approved. */
public class TradeImportConfirmInputData {
  private final String username;
  private final List<CheckedTrade> preview;

  /** Creates a new {@code TradeImportConfirmInputData}. */
  public TradeImportConfirmInputData(String username, List<CheckedTrade> preview) {
    this.username = username;
    this.preview = List.copyOf(preview);
  }

  public String getUsername() {
    return username;
  }

  public List<CheckedTrade> getPreview() {
    return preview;
  }
}
