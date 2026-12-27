package interface_adapter.dashboard;

import interface_adapter.ViewModel;

/** The ViewModel for the portfolio value chart on the dashboard. */
public class ValueHistoryViewModel extends ViewModel<ValueHistoryState> {

  /** Creates a new {@code ValueHistoryViewModel}. */
  public ValueHistoryViewModel() {
    super("value history");
    setState(new ValueHistoryState());
  }
}
