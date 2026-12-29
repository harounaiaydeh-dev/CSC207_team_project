package use_case.risk;

/** Input boundary for measuring how risky a portfolio has been. */
public interface RiskInputBoundary {

  /**
   * Measures the risk of the user's portfolio.
   *
   * @param inputData whose portfolio, over which dates, and what to compare it with
   */
  void execute(RiskInputData inputData);
}
