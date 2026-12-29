package interface_adapter.risk;

import interface_adapter.ViewModel;

/** The ViewModel for the risk screen. */
public class RiskViewModel extends ViewModel<RiskState> {

  /** Creates a new {@code RiskViewModel}. */
  public RiskViewModel() {
    super("risk");
    setState(new RiskState());
  }
}
