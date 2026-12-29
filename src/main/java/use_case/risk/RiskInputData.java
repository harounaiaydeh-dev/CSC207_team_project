package use_case.risk;

import java.time.LocalDate;

/** Input for measuring the risk of a portfolio. */
public class RiskInputData {
  private final String username;
  private final LocalDate startDate;
  private final LocalDate endDate;
  private final String benchmarkSymbol;
  private final double riskFreeRate;

  /**
   * Creates the input.
   *
   * @param username the logged-in user's username
   * @param startDate the first date to measure, or null for everything since the first investment
   * @param endDate the last date to measure
   * @param benchmarkSymbol the market index to compare with, e.g. "SPY"
   * @param riskFreeRate what safe savings earn in a year, as a fraction (0.03 for 3%)
   */
  public RiskInputData(
      String username,
      LocalDate startDate,
      LocalDate endDate,
      String benchmarkSymbol,
      double riskFreeRate) {
    this.username = username;
    this.startDate = startDate;
    this.endDate = endDate;
    this.benchmarkSymbol = benchmarkSymbol;
    this.riskFreeRate = riskFreeRate;
  }

  public String getUsername() {
    return username;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public String getBenchmarkSymbol() {
    return benchmarkSymbol;
  }

  public double getRiskFreeRate() {
    return riskFreeRate;
  }
}
