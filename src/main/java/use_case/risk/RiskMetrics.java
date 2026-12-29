package use_case.risk;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;

/** How bumpy one investment was: its volatility, its Sharpe ratio, and its worst drop. */
public final class RiskMetrics {
  private final double totalReturn;
  private final double volatility;
  private final OptionalDouble sharpeRatio;
  private final List<Double> drawdowns;
  private final double maxDrawdown;
  private final LocalDate peakDate;
  private final LocalDate troughDate;
  private final LocalDate recoveryDate;

  /**
   * Measures a series of returns.
   *
   * @param dates the dates it was valued on; one more than there are returns
   * @param returns the return from each date to the next, or NaN if nothing was invested then
   * @param riskFreeRate the risk-free rate as a fraction per year
   * @param periodsPerYear how many of these returns there are in a year
   */
  RiskMetrics(List<LocalDate> dates, double[] returns, double riskFreeRate, double periodsPerYear) {
    double[] invested = Arrays.stream(returns).filter(r -> !Double.isNaN(r)).toArray();
    volatility = ReturnStatistics.standardDeviation(invested) * Math.sqrt(periodsPerYear);
    sharpeRatio = ReturnStatistics.sharpeRatio(invested, riskFreeRate, periodsPerYear);

    // Follow the value of 1 dollar invested at the start, and how far it is below its best so far.
    double value = 1;
    double peak = 1;
    double worst = 0;
    LocalDate peakSoFar = dates.get(0);
    LocalDate worstPeak = null;
    LocalDate worstTrough = null;
    LocalDate recovered = null;
    double worstPeakValue = 0;
    List<Double> belowPeak = new ArrayList<>(List.of(0.0));
    for (int i = 0; i < returns.length; i++) {
      value *= Double.isNaN(returns[i]) ? 1 : 1 + returns[i];
      LocalDate date = dates.get(i + 1);
      if (value >= peak) {
        peak = value;
        peakSoFar = date;
      }
      double drawdown = value / peak - 1;
      belowPeak.add(drawdown);
      if (drawdown < worst) {
        worst = drawdown;
        worstPeak = peakSoFar;
        worstPeakValue = peak;
        worstTrough = date;
        recovered = null;
      } else if (worstTrough != null && recovered == null && value >= worstPeakValue) {
        recovered = date;
      }
    }
    totalReturn = value - 1;
    drawdowns = List.copyOf(belowPeak);
    maxDrawdown = worst;
    peakDate = worstPeak;
    troughDate = worstTrough;
    recoveryDate = recovered;
  }

  /** Returns the time-weighted return over the whole period, as a fraction. */
  public double getTotalReturn() {
    return totalReturn;
  }

  /** Returns the standard deviation of the returns, scaled to a year, as a fraction. */
  public double getVolatility() {
    return volatility;
  }

  /** Returns the yearly Sharpe ratio, or nothing if the value never changed. */
  public OptionalDouble getSharpeRatio() {
    return sharpeRatio;
  }

  /** Returns how far below its best value so far it was on each date, from 0 down to -1. */
  public List<Double> getDrawdowns() {
    return drawdowns;
  }

  /** Returns the worst drop from a peak, from 0 (it never dropped) down to -1. */
  public double getMaxDrawdown() {
    return maxDrawdown;
  }

  /** Returns the date the worst drop started, or null if there was no drop. */
  public LocalDate getPeakDate() {
    return peakDate;
  }

  /** Returns the date the worst drop reached its lowest point, or null if there was no drop. */
  public LocalDate getTroughDate() {
    return troughDate;
  }

  /** Returns the date the worst drop was made back, or null if it has not been. */
  public LocalDate getRecoveryDate() {
    return recoveryDate;
  }
}
