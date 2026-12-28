package interface_adapter.trade_import;

import interface_adapter.ViewModel;

/** The ViewModel for importing trades from a file. */
public class TradeImportViewModel extends ViewModel<TradeImportState> {

  /** Creates a new {@code TradeImportViewModel}. */
  public TradeImportViewModel() {
    super("trade import");
    setState(new TradeImportState());
  }
}
