package view.risk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import app.PerformanceApp;
import app.RiskApp;
import data_access.DemoStockDataAccess;
import data_access.InMemoryPortfolioRepository;
import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Drives the real risk screen with the demo portfolio and demo prices. */
class RiskViewTest {
  private final LoggedInViewModel session = new LoggedInViewModel();
  private RiskView view;

  @BeforeEach
  void setUp() throws Exception {
    DemoStockDataAccess demo = new DemoStockDataAccess();
    InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
    portfolios.save(PerformanceApp.demoPortfolio(demo, LocalDate.now()));
    SwingUtilities.invokeAndWait(
        () -> {
          logIn("demo");
          view = RiskApp.createView(portfolios, demo, session);
          view.setSize(1100, 900);
          layOut(view);
        });
  }

  @Test
  void showsEveryMeasure() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          assertTrue(find("riskEmpty").isShowing() || find("riskEmpty").getParent().isVisible());
          measure("1Y");
          assertTrue(label("riskVolatility").matches("\\d+\\.\\d%"), label("riskVolatility"));
          assertTrue(label("riskDrawdown").matches("-?\\d+\\.\\d%"), label("riskDrawdown"));
          assertTrue(label("riskSharpe").matches("-?\\d+\\.\\d\\d"), label("riskSharpe"));
          assertTrue(label("riskBeta").matches("-?\\d+\\.\\d\\d"), label("riskBeta"));
          assertTrue(label("riskBasis").contains("daily price changes"));
          assertTrue(((JTextComponent) find("riskSummary")).getText().contains("S&P 500"));

          JTable table = (JTable) find("riskCorrelations");
          assertEquals(4, table.getRowCount(), "a heading and three holdings");
          assertEquals(table.getValueAt(1, 2), table.getValueAt(2, 1));
          assertFalse(find("riskMessage").isVisible());
        });
  }

  @Test
  void chartAndHeatmapCanBeDrawnAndHoveredOver() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          measure("All");
          layOut(view);
          paint();
          Component chart = find("riskChart");
          for (int x : new int[] {2, 60, chart.getWidth() / 2, chart.getWidth() - 20}) {
            chart.dispatchEvent(
                new MouseEvent(chart, MouseEvent.MOUSE_MOVED, 0, 0, x, 50, 0, false));
            paint();
          }
          chart.dispatchEvent(new MouseEvent(chart, MouseEvent.MOUSE_EXITED, 0, 0, 0, 0, 0, false));
          assertTrue(
              chart.getAccessibleContext().getAccessibleDescription().contains("lowest point"));
        });
  }

  @Test
  void invalidRateIsExplained() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          ((JTextComponent) find("riskFreeRate")).setText("abc");
          measure("3M");
          assertTrue(label("riskMessage").contains("must be a number"));
          ((JTextComponent) find("riskFreeRate")).setText("90%");
          measure("3M");
          assertTrue(label("riskMessage").contains("between 0% and 25%"));
        });
  }

  @Test
  void anErrorHidesTheOldNumbers() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          measure("1Y");
          assertFalse(find("riskEmpty").getParent().getParent().isVisible());
          ((JTextComponent) find("riskFreeRate")).setText("90");
          measure("1Y");
          assertTrue(find("riskEmpty").getParent().getParent().isVisible());
        });
  }

  @Test
  void pickingAnotherRangeUpdatesResultsThatAreShowing() throws Exception {
    logIn("demo");
    SwingUtilities.invokeAndWait(
        () -> {
          measure("3M");
          String quarter = label("riskBasis");
          ((JComboBox<?>) find("riskRange")).setSelectedItem("1Y");
          assertNotEquals(quarter, label("riskBasis"));
        });
  }

  @Test
  void loggingOutClearsTheResults() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          measure("1Y");
          logIn("");
          assertEquals("Not signed in", label("riskUser"));
          assertTrue(find("riskEmpty").getParent().getParent().isVisible());
          measure("1Y");
          assertTrue(label("riskMessage").contains("Please log in"));
        });
  }

  @Test
  void correlationColoursRunFromBlueToTheAccent() {
    assertEquals(CorrelationTable.OPPOSITE, CorrelationTable.colourOf(-1));
    assertEquals(CorrelationTable.UNRELATED, CorrelationTable.colourOf(0));
    assertEquals(CorrelationTable.TOGETHER, CorrelationTable.colourOf(1));
  }

  @Test
  void rangesStartOnTheRightDate() {
    LocalDate today = LocalDate.of(2026, 5, 31);
    assertEquals(LocalDate.of(2026, 2, 28), RiskView.rangeStart("3M", today));
    assertEquals(LocalDate.of(2025, 11, 30), RiskView.rangeStart("6M", today));
    assertEquals(LocalDate.of(2025, 5, 31), RiskView.rangeStart("1Y", today));
    assertEquals(null, RiskView.rangeStart("All", today));
  }

  private void measure(String range) {
    ((JComboBox<?>) find("riskRange")).setSelectedItem(range);
    ((JButton) find("riskMeasureButton")).doClick();
  }

  private void paint() {
    BufferedImage image = new BufferedImage(1100, 900, BufferedImage.TYPE_INT_ARGB);
    view.paint(image.createGraphics());
  }

  private void logIn(String username) {
    LoggedInState state = new LoggedInState();
    state.setUserId(username);
    state.setUsername(username);
    session.setState(state);
    session.firePropertyChanged();
  }

  private String label(String name) {
    return ((JLabel) find(name)).getText();
  }

  private Component find(String name) {
    return find(view, name);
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

  private static void layOut(Container container) {
    container.doLayout();
    for (Component child : List.of(container.getComponents())) {
      if (child instanceof Container) {
        layOut((Container) child);
      }
    }
  }
}
