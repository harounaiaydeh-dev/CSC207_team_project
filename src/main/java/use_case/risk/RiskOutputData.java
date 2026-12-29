package use_case.risk;

import java.time.LocalDate;
import java.util.List;
import java.util.OptionalDouble;

/** The measured risk of a portfolio, next to a market index. */
public class RiskOutputData {
  private final List<LocalDate> dates;
  private final boolean weekly;
  private final RiskMetrics portfolio;
  private final String benchmarkName;
  private final RiskMetrics benchmark;
  private final OptionalDouble beta;
  private final CorrelationMatrix correlations;
  private final List<String> warnings;

  /**
   * Creates the output.
   *
   * @param dates the dates the portfolio was valued on
   * @param weekly whether those dates are a week apart rather than a trading day
   * @param portfolio the portfolio's risk
   * @param benchmarkName the index's name, or "" if its prices were unavailable
   * @param benchmark the index's risk, or null if its prices were unavailable
   * @param beta how much the portfolio tends to move when the index moves by 1
   * @param correlations how closely the current holdings moved together
   * @param warnings anything that makes these numbers less reliable
   */
  public RiskOutputData(
      List<LocalDate> dates,
      boolean weekly,
      RiskMetrics portfolio,
      String benchmarkName,
      RiskMetrics benchmark,
      OptionalDouble beta,
      CorrelationMatrix correlations,
      List<String> warnings) {
    this.dates = List.copyOf(dates);
    this.weekly = weekly;
    this.portfolio = portfolio;
    this.benchmarkName = benchmarkName;
    this.benchmark = benchmark;
    this.beta = beta;
    this.correlations = correlations;
    this.warnings = List.copyOf(warnings);
  }

  public List<LocalDate> getDates() {
    return dates;
  }

  public boolean isWeekly() {
    return weekly;
  }

  public RiskMetrics getPortfolio() {
    return portfolio;
  }

  public String getBenchmarkName() {
    return benchmarkName;
  }

  /** Returns the index's risk, or null if its prices were unavailable. */
  public RiskMetrics getBenchmark() {
    return benchmark;
  }

  public OptionalDouble getBeta() {
    return beta;
  }

  public CorrelationMatrix getCorrelations() {
    return correlations;
  }

  public List<String> getWarnings() {
    return warnings;
  }
}
