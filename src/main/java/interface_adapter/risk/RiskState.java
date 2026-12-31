package interface_adapter.risk;

import java.time.LocalDate;
import java.util.List;

/** What the risk screen displays. */
public class RiskState {
  private String error = "";
  private String warning = "";
  private String benchmarkName = "";
  private String volatility = "-";
  private String volatilityNote = "-";
  private String maxDrawdown = "-";
  private String maxDrawdownNote = "-";
  private String sharpeRatio = "-";
  private String sharpeRatioNote = "-";
  private String beta = "-";
  private String betaNote = "-";
  private String headline = "";
  private String summary = "";
  private String basis = "";
  private List<LocalDate> dates = List.of();
  private List<Double> portfolioDrawdowns = List.of();
  private List<Double> benchmarkDrawdowns = List.of();
  private List<String> tickers = List.of();
  private List<List<Double>> correlations = List.of();

  /** Returns what went wrong, or "" if nothing did. */
  public String getError() {
    return error;
  }

  public void setError(String error) {
    this.error = error;
  }

  /** Returns anything that makes the numbers less reliable, one per line, or "". */
  public String getWarning() {
    return warning;
  }

  public void setWarning(String warning) {
    this.warning = warning;
  }

  /** Returns the market index's name, or "" if its prices were unavailable. */
  public String getBenchmarkName() {
    return benchmarkName;
  }

  public void setBenchmarkName(String benchmarkName) {
    this.benchmarkName = benchmarkName;
  }

  /** Returns how much the portfolio swings in a year, e.g. "14.2%". */
  public String getVolatility() {
    return volatility;
  }

  public void setVolatility(String volatility) {
    this.volatility = volatility;
  }

  /** Returns the index's volatility, for comparison. */
  public String getVolatilityNote() {
    return volatilityNote;
  }

  public void setVolatilityNote(String volatilityNote) {
    this.volatilityNote = volatilityNote;
  }

  /** Returns the worst drop from a peak, e.g. "-12.3%". */
  public String getMaxDrawdown() {
    return maxDrawdown;
  }

  public void setMaxDrawdown(String maxDrawdown) {
    this.maxDrawdown = maxDrawdown;
  }

  /** Returns the index's worst drop, for comparison. */
  public String getMaxDrawdownNote() {
    return maxDrawdownNote;
  }

  public void setMaxDrawdownNote(String maxDrawdownNote) {
    this.maxDrawdownNote = maxDrawdownNote;
  }

  /** Returns the return for the risk taken, e.g. "1.12". */
  public String getSharpeRatio() {
    return sharpeRatio;
  }

  public void setSharpeRatio(String sharpeRatio) {
    this.sharpeRatio = sharpeRatio;
  }

  /** Returns the index's Sharpe ratio, for comparison. */
  public String getSharpeRatioNote() {
    return sharpeRatioNote;
  }

  public void setSharpeRatioNote(String sharpeRatioNote) {
    this.sharpeRatioNote = sharpeRatioNote;
  }

  /** Returns how much the portfolio moves with the index, e.g. "0.85". */
  public String getBeta() {
    return beta;
  }

  public void setBeta(String beta) {
    this.beta = beta;
  }

  /** Returns how to read the beta. */
  public String getBetaNote() {
    return betaNote;
  }

  public void setBetaNote(String betaNote) {
    this.betaNote = betaNote;
  }

  /** Returns the results in plain language. */
  public String getSummary() {
    return summary;
  }

  public void setSummary(String summary) {
    this.summary = summary;
  }

  /** Returns what the numbers are based on, e.g. "63 daily price changes". */
  public String getBasis() {
    return basis;
  }

  public void setBasis(String basis) {
    this.basis = basis;
  }

  /** Returns the dates of the drawdown chart. */
  public List<LocalDate> getDates() {
    return dates;
  }

  public void setDates(List<LocalDate> dates) {
    this.dates = dates;
  }

  /** Returns how far below its peak the portfolio was on each date, in percent. */
  public List<Double> getPortfolioDrawdowns() {
    return portfolioDrawdowns;
  }

  public void setPortfolioDrawdowns(List<Double> portfolioDrawdowns) {
    this.portfolioDrawdowns = portfolioDrawdowns;
  }

  /** Returns the same for the index, or an empty list if it is unavailable. */
  public List<Double> getBenchmarkDrawdowns() {
    return benchmarkDrawdowns;
  }

  public void setBenchmarkDrawdowns(List<Double> benchmarkDrawdowns) {
    this.benchmarkDrawdowns = benchmarkDrawdowns;
  }

  /** Returns the holdings in the correlation table. */
  public List<String> getTickers() {
    return tickers;
  }

  public void setTickers(List<String> tickers) {
    this.tickers = tickers;
  }

  /** Returns one row of correlations per holding, with null where one is unknown. */
  public List<List<Double>> getCorrelations() {
    return correlations;
  }

  public void setCorrelations(List<List<Double>> correlations) {
    this.correlations = correlations;
  }

  /** Returns the most important finding as one short sentence. */
  public String getHeadline() {
    return headline;
  }

  public void setHeadline(String headline) {
    this.headline = headline;
  }
}
