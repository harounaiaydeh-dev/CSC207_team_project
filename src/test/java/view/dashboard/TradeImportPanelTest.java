package view.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data_access.CsvTradeFileReader;
import data_access.DemoStockDataAccess;
import data_access.InMemoryPortfolioRepository;
import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.trade_import.TradeImportController;
import interface_adapter.trade_import.TradeImportPresenter;
import interface_adapter.trade_import.TradeImportViewModel;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import use_case.trade_import.TradeImportInteractor;

/** Drives the real import window with files on disk and demo prices. */
class TradeImportPanelTest {
  @TempDir Path folder;

  private final InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
  private final LoggedInViewModel session = new LoggedInViewModel();
  private final List<String> notices = new ArrayList<>();
  private TradeImportPanel panel;

  @BeforeEach
  void setUp() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          logIn("haroun");
          TradeImportViewModel viewModel = new TradeImportViewModel();
          panel =
              new TradeImportPanel(
                  new TradeImportController(
                      new TradeImportInteractor(
                          portfolios,
                          new DemoStockDataAccess(),
                          new CsvTradeFileReader(),
                          new TradeImportPresenter(viewModel),
                          Clock.systemDefaultZone())),
                  viewModel,
                  session,
                  notices::add);
        });
  }

  @Test
  void startsWithNothingToImport() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          assertEquals("No file chosen", label("importFile"));
          assertFalse(button("importConfirmButton").isEnabled());
          assertFalse(find(panel, "importMessage").isVisible());
        });
  }

  @Test
  void previewsAFileThenImportsItsReadyTrades() throws Exception {
    choose(
        "Date,Type,Ticker,Quantity,Price\n"
            + "2026-01-20,buy,aapl,10,150\n"
            + "2026-01-21,BUY,ZZZZ,1,5\n");
    SwingUtilities.invokeAndWait(
        () -> {
          JTable table = (JTable) find(panel, "importTable");
          assertEquals(2, table.getRowCount());
          assertEquals("AAPL", table.getValueAt(0, 3));
          assertEquals("Ready", table.getValueAt(0, 6));
          assertEquals("Needs fixing", table.getValueAt(1, 6));
          assertEquals("Unknown ticker: ZZZZ.", table.getValueAt(1, 7));
          assertEquals("trades.csv", label("importFile"));
          assertEquals("1 ready to import, 1 needs fixing", label("importSummary"));
          assertEquals("Import 1 trade", button("importConfirmButton").getText());

          button("importConfirmButton").doClick();
          assertEquals(List.of("Imported 1 trade."), notices);
          assertEquals(0, table.getRowCount());
          assertFalse(button("importConfirmButton").isEnabled(), "cannot be imported twice");
        });
    assertEquals(10, portfolios.findByOwner("haroun").getQuantityOwned("AAPL"));
  }

  @Test
  void htmlInAFileIsShownAsPlainText() throws Exception {
    choose("Date,Type,Ticker,Quantity,Price\n2026-01-20,BUY,<html><b>X</b>,10,150\n");
    SwingUtilities.invokeAndWait(
        () -> {
          JTable table = (JTable) find(panel, "importTable");
          JLabel cell = (JLabel) table.prepareRenderer(table.getCellRenderer(0, 3), 0, 3);
          assertTrue(cell.getText().startsWith("<HTML>"));
          assertNull(cell.getClientProperty("html"), "Swing must not have parsed it");
        });
  }

  @Test
  void repeatedTradesAreSkipped() throws Exception {
    String file = "Date,Type,Ticker,Quantity,Price\n2026-01-20,BUY,AAPL,10,150\n";
    choose(file);
    SwingUtilities.invokeAndWait(() -> button("importConfirmButton").doClick());
    choose(file);
    SwingUtilities.invokeAndWait(
        () -> {
          assertEquals("0 ready to import, 1 already in your portfolio", label("importSummary"));
          assertFalse(button("importConfirmButton").isEnabled());
        });
  }

  @Test
  void unreadableFileIsExplained() throws Exception {
    choose("hello");
    SwingUtilities.invokeAndWait(
        () -> {
          assertTrue(label("importMessage").contains("Date, Type, Ticker, Quantity and Price"));
          assertTrue(find(panel, "importMessage").isVisible());
          assertEquals("No file chosen", label("importFile"));
        });
  }

  @Test
  void cancellingTheFileWindowChangesNothing() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          panel.setFileChooser(() -> null);
          button("importChooseButton").doClick();
          assertEquals("No file chosen", label("importFile"));
        });
  }

  @Test
  void switchingUserClearsThePreview() throws Exception {
    choose("Date,Type,Ticker,Quantity,Price\n2026-01-20,BUY,AAPL,10,150\n");
    SwingUtilities.invokeAndWait(() -> logIn("sean"));
    SwingUtilities.invokeAndWait(
        () -> assertEquals(0, ((JTable) find(panel, "importTable")).getRowCount()));
  }

  private void choose(String text) throws Exception {
    Path file = folder.resolve("trades.csv");
    Files.writeString(file, text);
    SwingUtilities.invokeAndWait(
        () -> {
          panel.setFileChooser(() -> file);
          button("importChooseButton").doClick();
        });
  }

  private void logIn(String username) {
    LoggedInState state = new LoggedInState();
    state.setUserId(username);
    state.setUsername(username);
    session.setState(state);
    session.firePropertyChanged();
  }

  private String label(String name) {
    return ((JLabel) find(panel, name)).getText();
  }

  private JButton button(String name) {
    return (JButton) find(panel, name);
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
