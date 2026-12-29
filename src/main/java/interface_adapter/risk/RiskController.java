package interface_adapter.risk;

import java.time.LocalDate;
import use_case.risk.RiskInputBoundary;
import use_case.risk.RiskInputData;

/** Starts the "measure my risk" use case. */
public class RiskController {
  private final RiskInputBoundary interactor;

  /** Creates a new {@code RiskController}. */
  public RiskController(RiskInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Measures the risk of the user's portfolio.
   *
   * @param username the logged-in user's username
   * @param start the first date to measure, or null for everything since the first investment
   * @param end the last date to measure
   * @param benchmarkSymbol the market index to compare with
   * @param riskFreePercent what safe savings earn in a year, in percent (3 for 3%)
   */
  public void execute(
      String username,
      LocalDate start,
      LocalDate end,
      String benchmarkSymbol,
      double riskFreePercent) {
    interactor.execute(
        new RiskInputData(username, start, end, benchmarkSymbol, riskFreePercent / 100));
  }
}
