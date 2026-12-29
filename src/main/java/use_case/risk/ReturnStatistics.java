package use_case.risk;

import java.util.OptionalDouble;

/** The statistics behind the risk measures. Every method works on a series of returns. */
final class ReturnStatistics {
  /** Below this, a series is flat and only differs by rounding, so ratios would be meaningless. */
  private static final double FLAT = 1e-9;

  private ReturnStatistics() {}

  static double mean(double[] values) {
    double sum = 0;
    for (double value : values) {
      sum += value;
    }
    return sum / values.length;
  }

  /** Returns the sample standard deviation: how far values typically are from their average. */
  static double standardDeviation(double[] values) {
    return Math.sqrt(covariance(values, values));
  }

  /** Returns the sample covariance of two series of the same length, which must be at least 2. */
  static double covariance(double[] first, double[] second) {
    double firstMean = mean(first);
    double secondMean = mean(second);
    double sum = 0;
    for (int i = 0; i < first.length; i++) {
      sum += (first[i] - firstMean) * (second[i] - secondMean);
    }
    return sum / (first.length - 1);
  }

  /** Returns the correlation, from -1 to 1, or nothing if either series is flat. */
  static OptionalDouble correlation(double[] first, double[] second) {
    double firstDeviation = standardDeviation(first);
    double secondDeviation = standardDeviation(second);
    if (firstDeviation < FLAT || secondDeviation < FLAT) {
      return OptionalDouble.empty();
    }
    double correlation = covariance(first, second) / (firstDeviation * secondDeviation);
    // Rounding can push a perfect correlation slightly past 1.
    return OptionalDouble.of(Math.max(-1, Math.min(1, correlation)));
  }

  /** Returns how much a series tends to move when the market moves by 1, if the market moves. */
  static OptionalDouble beta(double[] returns, double[] marketReturns) {
    double marketDeviation = standardDeviation(marketReturns);
    return marketDeviation < FLAT
        ? OptionalDouble.empty()
        : OptionalDouble.of(
            covariance(returns, marketReturns) / (marketDeviation * marketDeviation));
  }

  /**
   * Returns the yearly Sharpe ratio: the average return above the risk-free rate, divided by the
   * standard deviation of the returns.
   *
   * @param returns the return of each period
   * @param yearlyRiskFreeRate the risk-free rate as a fraction per year
   * @param periodsPerYear how many periods there are in a year
   */
  static OptionalDouble sharpeRatio(
      double[] returns, double yearlyRiskFreeRate, double periodsPerYear) {
    double deviation = standardDeviation(returns);
    if (deviation < FLAT) {
      return OptionalDouble.empty();
    }
    double excess = mean(returns) - yearlyRiskFreeRate / periodsPerYear;
    return OptionalDouble.of(excess / deviation * Math.sqrt(periodsPerYear));
  }
}
