package interface_adapter.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.dashboard.TransactionSummary;
import use_case.dashboard.ValueHistoryOutputData;

class ValueHistoryPresenterTest {
  private static final LocalDate FIRST = LocalDate.of(2026, 3, 2);
  private static final LocalDate SECOND = LocalDate.of(2026, 3, 3);

  private final ValueHistoryViewModel viewModel = new ValueHistoryViewModel();
  private final ValueHistoryPresenter presenter = new ValueHistoryPresenter(viewModel);

  @Test
  void showsValuesCostsAndLabelledTrades() {
    presenter.prepareSuccessView(
        new ValueHistoryOutputData(
            List.of(point(FIRST, 100, 90), point(SECOND, 120, 95)),
            List.of(
                trade(FIRST, "BUY", "AAPL", 2, 45),
                trade(SECOND, "SELL", "AAPL", 1, 60),
                trade(SECOND, "BUY", "CASH", 1500, 1),
                trade(SECOND, "SELL", "CASH", 20, 1)),
            List.of()));

    ValueHistoryState state = viewModel.getState();
    assertEquals(List.of("2026-03-02", "2026-03-03"), state.getDates());
    assertEquals(List.of(100.0, 120.0), state.getValues());
    assertEquals(List.of(90.0, 95.0), state.getCosts());
    assertMark(state.getTrades().get(0), 0, "Bought AAPL", "Bought 2 AAPL");
    assertMark(state.getTrades().get(1), 1, "Sold AAPL", "Sold 1 AAPL");
    assertMark(state.getTrades().get(2), 1, "Cash in", "Deposited $1,500.00");
    assertMark(state.getTrades().get(3), 1, "Cash out", "Withdrew $20.00");
    assertTrue(state.getTrades().get(2).isBuy());
    assertFalse(state.getTrades().get(3).isBuy());
    assertEquals("", state.getMessage());
    assertEquals("", state.getNote());
  }

  @Test
  void saysWhichSecuritiesHaveNoPastPrices() {
    presenter.prepareSuccessView(
        new ValueHistoryOutputData(
            List.of(point(FIRST, 1, 1), point(SECOND, 1, 1)), List.of(), List.of("ABC", "XYZ")));

    assertTrue(viewModel.getState().getNote().startsWith("No past prices for ABC, XYZ"));
  }

  @Test
  void explainsAnEmptyChart() {
    presenter.prepareSuccessView(new ValueHistoryOutputData(List.of(), List.of(), List.of()));
    assertEquals(ValueHistoryPresenter.NO_TRADES, viewModel.getState().getMessage());

    presenter.prepareSuccessView(
        new ValueHistoryOutputData(List.of(point(FIRST, 1, 1)), List.of(), List.of()));
    assertEquals(ValueHistoryPresenter.TOO_NEW, viewModel.getState().getMessage());

    presenter.prepareFailView("Something went wrong.");
    assertEquals("Something went wrong.", viewModel.getState().getMessage());
  }

  private static void assertMark(
      ValueHistoryState.TradeMark mark, int index, String label, String description) {
    assertEquals(index, mark.getIndex());
    assertEquals(label, mark.getLabel());
    assertEquals(description, mark.getDescription());
  }

  private static ValueHistoryOutputData.Point point(LocalDate date, double value, double cost) {
    return new ValueHistoryOutputData.Point(date, value, cost);
  }

  private static TransactionSummary trade(
      LocalDate date, String type, String ticker, double quantity, double price) {
    return new TransactionSummary("t", date, type, ticker, quantity, price);
  }
}
