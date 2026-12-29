package interface_adapter.risk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import use_case.risk.CorrelationMatrix;
import use_case.risk.RiskMetrics;
import use_case.risk.RiskOutputBoundary;
import use_case.risk.RiskOutputData;

/** Turns measured risk into the text and chart points the risk screen displays. */
public class RiskPresenter implements RiskOutputBoundary {
  /** Drops smaller than this are shown as no drop at all. */
  private static final double NO_DROP = -0.00005;

  private static final String UNKNOWN = "-";
  private final RiskViewModel viewModel;

  /** Creates a new {@code RiskPresenter}. */
  public RiskPresenter(RiskViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void prepareSuccessView(RiskOutputData output) {
    final RiskState state = new RiskState();
    RiskMetrics portfolio = output.getPortfolio();
    state.setVolatility(percent(portfolio.getVolatility()));
    state.setMaxDrawdown(percent(portfolio.getMaxDrawdown()));
    state.setSharpeRatio(ratio(portfolio.getSharpeRatio()));
    state.setDates(output.getDates());
    state.setPortfolioDrawdowns(inPercent(portfolio.getDrawdowns()));

    String name = output.getBenchmarkName();
    RiskMetrics benchmark = output.getBenchmark();
    if (benchmark != null) {
      state.setBenchmarkName(name);
      state.setVolatilityNote(name + ": " + percent(benchmark.getVolatility()));
      state.setMaxDrawdownNote(name + ": " + percent(benchmark.getMaxDrawdown()));
      state.setSharpeRatioNote(name + ": " + ratio(benchmark.getSharpeRatio()));
      state.setBeta(ratio(output.getBeta()));
      state.setBetaNote(name + ": 1.00");
      state.setBenchmarkDrawdowns(inPercent(benchmark.getDrawdowns()));
    }

    CorrelationMatrix matrix = output.getCorrelations();
    state.setTickers(matrix.getTickers());
    List<List<Double>> rows = new ArrayList<>();
    for (int row = 0; row < matrix.getTickers().size(); row++) {
      List<Double> values = new ArrayList<>();
      for (int column = 0; column < matrix.getTickers().size(); column++) {
        OptionalDouble value = matrix.get(row, column);
        values.add(value.isPresent() ? value.getAsDouble() : null);
      }
      rows.add(Collections.unmodifiableList(values));
    }
    state.setCorrelations(rows);

    state.setWarning(String.join("\n", output.getWarnings()));
    state.setSummary(summarize(output));
    state.setBasis(
        String.format(
            Locale.CANADA,
            "%s to %s, %d %s price changes",
            output.getDates().get(0),
            output.getDates().get(output.getDates().size() - 1),
            output.getDates().size() - 1,
            output.isWeekly() ? "weekly" : "daily"));
    publish(state);
  }

  @Override
  public void prepareFailView(String errorMessage) {
    RiskState state = new RiskState();
    state.setError(errorMessage);
    publish(state);
  }

  private static String summarize(RiskOutputData output) {
    RiskMetrics portfolio = output.getPortfolio();
    RiskMetrics benchmark = output.getBenchmark();
    List<String> sentences = new ArrayList<>();
    sentences.add(
        "Your portfolio returned "
            + percent(portfolio.getTotalReturn())
            + ", not counting money you added or took out.");

    if (benchmark != null && benchmark.getVolatility() > 0) {
      double swing = portfolio.getVolatility() / benchmark.getVolatility();
      String compared;
      if (swing > 1.1) {
        compared = "swung more than ";
      } else if (swing < 0.9) {
        compared = "swung less than ";
      } else {
        compared = "swung about as much as ";
      }
      sentences.add("It " + compared + "the " + output.getBenchmarkName() + ".");
    }

    if (portfolio.getMaxDrawdown() > NO_DROP) {
      sentences.add("It never fell below an earlier high.");
    } else {
      sentences.add(
          String.format(
              "Its worst drop was %s, from %s to %s, and it %s.",
              percent(-portfolio.getMaxDrawdown()),
              portfolio.getPeakDate(),
              portfolio.getTroughDate(),
              portfolio.getRecoveryDate() == null
                  ? "has not fully recovered yet"
                  : "had recovered by " + portfolio.getRecoveryDate()));
    }

    if (output.getBeta().isPresent()) {
      double beta = output.getBeta().getAsDouble();
      sentences.add(
          String.format(
              Locale.CANADA,
              "When the %s moved 1%%, your portfolio tended to move %.2f%% in the %s direction.",
              output.getBenchmarkName(),
              Math.abs(beta),
              beta < 0 ? "opposite" : "same"));
    }

    closestPair(output.getCorrelations(), sentences);
    return String.join(" ", sentences);
  }

  private static void closestPair(CorrelationMatrix matrix, List<String> sentences) {
    double highest = -2;
    String pair = "";
    for (int row = 0; row < matrix.getTickers().size(); row++) {
      for (int column = 0; column < row; column++) {
        double value = matrix.get(row, column).orElse(-2);
        if (value > highest) {
          highest = value;
          pair = matrix.getTickers().get(column) + " and " + matrix.getTickers().get(row);
        }
      }
    }
    if (highest >= 0.7) {
      sentences.add(pair + " moved closely together, so owning both spreads your risk less.");
    }
  }

  private static List<Double> inPercent(List<Double> fractions) {
    return fractions.stream().map(value -> value * 100).collect(Collectors.toList());
  }

  private static String percent(double fraction) {
    // Avoids showing a tiny negative number as "-0.0%".
    double rounded = Math.round(fraction * 1000) / 10.0;
    return String.format(Locale.CANADA, "%.1f%%", rounded == 0 ? 0.0 : rounded);
  }

  private static String ratio(OptionalDouble value) {
    if (value.isEmpty()) {
      return UNKNOWN;
    }
    double rounded = Math.round(value.getAsDouble() * 100) / 100.0;
    return String.format(Locale.CANADA, "%.2f", rounded == 0 ? 0.0 : rounded);
  }

  private void publish(RiskState state) {
    viewModel.setState(state);
    viewModel.firePropertyChanged();
  }
}
