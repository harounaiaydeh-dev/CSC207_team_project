package interface_adapter.dashboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import use_case.dashboard.TransactionSummary;
import use_case.dashboard.ValueHistoryOutputBoundary;
import use_case.dashboard.ValueHistoryOutputData;

/** Turns the portfolio's value over time into what the chart displays. */
public class ValueHistoryPresenter implements ValueHistoryOutputBoundary {
  static final String NO_TRADES = "Record your first trade to start this chart.";
  static final String TOO_NEW =
      "This chart fills in as your trades get older. Check back tomorrow.";

  private final ValueHistoryViewModel viewModel;

  /** Creates a new {@code ValueHistoryPresenter}. */
  public ValueHistoryPresenter(ValueHistoryViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void prepareSuccessView(ValueHistoryOutputData outputData) {
    final ValueHistoryState state = new ValueHistoryState();
    List<String> dates = new ArrayList<>();
    List<Double> values = new ArrayList<>();
    List<Double> costs = new ArrayList<>();
    for (ValueHistoryOutputData.Point point : outputData.getPoints()) {
      dates.add(point.getDate().toString());
      values.add(point.getValue());
      costs.add(point.getCost());
    }
    if (dates.size() < 2) {
      state.setMessage(dates.isEmpty() ? NO_TRADES : TOO_NEW);
      publish(state);
      return;
    }
    state.setDates(dates);
    state.setValues(values);
    state.setCosts(costs);

    List<ValueHistoryState.TradeMark> marks = new ArrayList<>();
    for (TransactionSummary trade : outputData.getTrades()) {
      marks.add(
          new ValueHistoryState.TradeMark(
              dates.indexOf(trade.getDate().toString()),
              "BUY".equals(trade.getType()),
              letterFor(trade),
              describe(trade)));
    }
    state.setTrades(marks);
    if (!outputData.getTickersWithoutHistory().isEmpty()) {
      state.setNote(
          "No past prices for "
              + String.join(", ", outputData.getTickersWithoutHistory())
              + ", so the price you traded at is used instead.");
    }
    publish(state);
  }

  @Override
  public void prepareFailView(String errorMessage) {
    ValueHistoryState state = new ValueHistoryState();
    state.setMessage(errorMessage);
    publish(state);
  }

  private void publish(ValueHistoryState state) {
    viewModel.setState(state);
    viewModel.firePropertyChanged();
  }

  /** B and S for buys and sells, D and W for cash deposits and withdrawals. */
  private static String letterFor(TransactionSummary trade) {
    boolean buy = "BUY".equals(trade.getType());
    if ("CASH".equals(trade.getTicker())) {
      return buy ? "D" : "W";
    }
    return buy ? "B" : "S";
  }

  private static String describe(TransactionSummary trade) {
    boolean buy = "BUY".equals(trade.getType());
    if ("CASH".equals(trade.getTicker())) {
      return String.format(
          Locale.CANADA, "%s $%,.2f", buy ? "Deposited" : "Withdrew", trade.getTotal());
    }
    return (buy ? "Bought " : "Sold ")
        + DashboardPresenter.formatQuantity(trade.getQuantity())
        + " "
        + trade.getTicker();
  }
}
