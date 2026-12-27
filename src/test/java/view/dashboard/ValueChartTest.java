package view.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import app.DashboardApp;
import data_access.DemoStockDataAccess;
import data_access.InMemoryPortfolioRepository;
import entity.Portfolio;
import entity.Transaction;
import entity.TransactionType;
import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.dashboard.ValueHistoryState;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** Checks the value chart by itself and on the real dashboard, using demo prices. */
class ValueChartTest {
  @Test
  void drawsEveryKindOfState() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          ValueChart chart = new ValueChart();
          chart.setSize(500, 240);
          paint(chart);

          ValueHistoryState state = new ValueHistoryState();
          state.setDates(List.of("2026-03-02", "2026-03-03", "2026-03-30"));
          state.setValues(List.of(0.0, 0.0, 0.0));
          state.setCosts(List.of(0.0, 0.0, 0.0));
          state.setTrades(List.of(new ValueHistoryState.TradeMark(1, true, "B", "Bought 1 A")));
          chart.setState(state);
          paint(chart);

          state.setValues(List.of(100.0, 120.0, 90.0));
          chart.setState(state);
          for (int x : new int[] {0, 80, 250, 499}) {
            chart.dispatchEvent(
                new MouseEvent(chart, MouseEvent.MOUSE_MOVED, 0, 0, x, 100, 0, false));
            paint(chart);
          }

          chart.setState(new ValueHistoryState());
          paint(chart);
        });
  }

  @Test
  void axisLabelsUseOneUnit() {
    assertEquals("$950", ValueChart.axisLabel(950, 50, 1000));
    assertEquals("$12.5K", ValueChart.axisLabel(12_500, 500, 20_000));
    assertEquals("$1.25M", ValueChart.axisLabel(1_250_000, 250_000, 2_000_000));
  }

  @Test
  void rangesCountBackFromToday() {
    LocalDate today = LocalDate.of(2026, 12, 27);
    assertEquals(LocalDate.of(2026, 11, 27), DashboardView.rangeStart("1M", today));
    assertEquals(LocalDate.of(2026, 9, 27), DashboardView.rangeStart("3M", today));
    assertEquals(LocalDate.of(2026, 6, 27), DashboardView.rangeStart("6M", today));
    assertEquals(LocalDate.of(2025, 12, 27), DashboardView.rangeStart("1Y", today));
    assertNull(DashboardView.rangeStart("All", today));
  }

  @Test
  void dashboardLoadsTheChartAndFollowsTheRange() throws Exception {
    LocalDate today = LocalDate.now();
    DemoStockDataAccess demo = new DemoStockDataAccess(today);
    InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
    Portfolio portfolio = new Portfolio("p1", "haroun", "My Portfolio");
    portfolio.addTransaction(
        new Transaction(
            "t1", demo.findSecurity("AAPL"), TransactionType.BUY, 10, 150, today.minusMonths(8)));
    portfolios.save(portfolio);

    SwingUtilities.invokeAndWait(
        () -> {
          LoggedInViewModel session = new LoggedInViewModel();
          DashboardView view =
              DashboardApp.createView(portfolios, demo, demo::getPriceHistory, session);
          logIn(session, "haroun");
          Component chart = find(view, "dashboardValueChart");
          String threeMonths = description(chart);
          assertTrue(threeMonths.contains(today.minusMonths(3).toString()), threeMonths);

          ((JComboBox<?>) find(view, "dashboardRange")).setSelectedItem("All");
          String all = description(chart);
          assertTrue(all.contains(today.minusMonths(8).toString()), all);

          logIn(session, "");
          assertFalse(description(chart).contains(today.toString()), description(chart));
        });
  }

  @Test
  void tradeTotalIsEstimatedWhileTyping() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          DashboardView view =
              DashboardApp.createView(
                  new InMemoryPortfolioRepository(),
                  new DemoStockDataAccess(),
                  new LoggedInViewModel());
          JLabel estimate = (JLabel) find(view, "dashboardEstimate");
          assertEquals("-", estimate.getText());
          ((JTextField) find(view, "dashboardQuantity")).setText("10");
          assertEquals("-", estimate.getText());
          ((JTextField) find(view, "dashboardPrice")).setText("150.25");
          assertEquals("$1,502.50", estimate.getText());
          ((JTextField) find(view, "dashboardPrice")).setText("abc");
          assertEquals("-", estimate.getText());
        });
  }

  private static void logIn(LoggedInViewModel session, String username) {
    LoggedInState state = new LoggedInState();
    state.setUserId(username);
    state.setUsername(username);
    session.setState(state);
    session.firePropertyChanged();
  }

  private static String description(Component chart) {
    return String.valueOf(chart.getAccessibleContext().getAccessibleDescription());
  }

  private static void paint(Component component) {
    BufferedImage image = new BufferedImage(500, 240, BufferedImage.TYPE_INT_ARGB);
    component.paint(image.getGraphics());
  }

  private static Component find(Container container, String name) {
    for (Component child : container.getComponents()) {
      if (name.equals(child.getName())) {
        return child;
      }
      Component inside = child instanceof Container ? find((Container) child, name) : null;
      if (inside != null) {
        return inside;
      }
    }
    return null;
  }
}
