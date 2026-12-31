package app;

import data_access.CsvTradeFileReader;
import data_access.DemoStockDataAccess;
import data_access.FilePortfolioRepository;
import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.dashboard.AddTransactionController;
import interface_adapter.dashboard.DashboardPresenter;
import interface_adapter.dashboard.DashboardViewModel;
import interface_adapter.dashboard.DeleteTransactionController;
import interface_adapter.dashboard.LoadDashboardController;
import interface_adapter.dashboard.ValueHistoryController;
import interface_adapter.dashboard.ValueHistoryPresenter;
import interface_adapter.dashboard.ValueHistoryViewModel;
import interface_adapter.trade_import.TradeImportController;
import interface_adapter.trade_import.TradeImportPresenter;
import interface_adapter.trade_import.TradeImportViewModel;
import java.awt.Dimension;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import use_case.PortfolioRepository;
import use_case.dashboard.AddTransactionInteractor;
import use_case.dashboard.DashboardStockDataAccessInterface;
import use_case.dashboard.DeleteTransactionInteractor;
import use_case.dashboard.LoadDashboardInteractor;
import use_case.dashboard.ValueHistoryDataAccessInterface;
import use_case.dashboard.ValueHistoryInteractor;
import use_case.trade_import.TradeImportInteractor;
import view.common.AppTheme;
import view.common.Backdrop;
import view.dashboard.DashboardView;

/**
 * Wires up the Portfolio Dashboard (UC2) screen.
 *
 * <p>{@link #createView} is what the combined app should call: it takes the shared portfolio
 * repository, a price source and the shared logged-in state. {@link #main} runs the screen on its
 * own with demo prices and a demo user, so it can be tried without logging in or using any API
 * requests. Portfolios are saved to {@code portfolios.json}, so they are still there next time.
 */
public final class DashboardApp {
  private static final String DEMO_USER = "demo";
  private static final Path PORTFOLIOS_FILE = Path.of("portfolios.json");

  private DashboardApp() {}

  /** Starts this feature on its own with demo data. */
  public static void main(String[] args) {
    AppTheme.install();
    SwingUtilities.invokeLater(
        () -> {
          DemoStockDataAccess demoData = new DemoStockDataAccess();
          LoggedInViewModel session = new LoggedInViewModel();
          final DashboardView view =
              createView(
                  new FilePortfolioRepository(PORTFOLIOS_FILE),
                  demoData,
                  demoData::getPriceHistory,
                  session);

          LoggedInState demoUser = new LoggedInState();
          demoUser.setUserId(DEMO_USER);
          demoUser.setUsername(DEMO_USER);
          session.setState(demoUser);
          session.firePropertyChanged();

          JFrame window = new JFrame("Portfolio Dashboard - Demo");
          window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
          window.setContentPane(Backdrop.around(view));
          window.pack();
          window.setMinimumSize(new Dimension(880, 640));
          window.setSize(new Dimension(1120, 820));
          window.setLocationRelativeTo(null);
          window.setVisible(true);
        });
  }

  /**
   * Builds the dashboard screen without a source of past prices. Its value chart then uses the
   * prices the user traded at.
   */
  public static DashboardView createView(
      PortfolioRepository portfolios,
      DashboardStockDataAccessInterface stockData,
      LoggedInViewModel session) {
    return createView(portfolios, stockData, (ticker, start, end) -> List.of(), session);
  }

  /**
   * Builds the dashboard screen and connects it to its use cases.
   *
   * @param portfolios the shared portfolio repository
   * @param stockData where security details and current prices come from
   * @param priceHistory where past prices come from, for the value chart
   * @param session the shared logged-in state; the dashboard loads when a user logs in
   * @return the ready-to-show dashboard screen
   */
  public static DashboardView createView(
      PortfolioRepository portfolios,
      DashboardStockDataAccessInterface stockData,
      ValueHistoryDataAccessInterface priceHistory,
      LoggedInViewModel session) {
    DashboardViewModel viewModel = new DashboardViewModel();
    DashboardPresenter presenter = new DashboardPresenter(viewModel);
    AddTransactionController addController =
        new AddTransactionController(
            new AddTransactionInteractor(portfolios, stockData, presenter));
    LoadDashboardController loadController =
        new LoadDashboardController(new LoadDashboardInteractor(portfolios, stockData, presenter));
    DeleteTransactionController deleteController =
        new DeleteTransactionController(
            new DeleteTransactionInteractor(portfolios, stockData, presenter));
    ValueHistoryViewModel historyViewModel = new ValueHistoryViewModel();
    ValueHistoryController historyController =
        new ValueHistoryController(
            new ValueHistoryInteractor(
                portfolios, priceHistory, new ValueHistoryPresenter(historyViewModel)));
    TradeImportViewModel importViewModel = new TradeImportViewModel();
    TradeImportController importController =
        new TradeImportController(
            new TradeImportInteractor(
                portfolios,
                stockData,
                new CsvTradeFileReader(),
                new TradeImportPresenter(importViewModel),
                Clock.systemDefaultZone()));
    return new DashboardView(
        addController,
        loadController,
        deleteController,
        historyController,
        importController,
        viewModel,
        historyViewModel,
        importViewModel,
        session);
  }
}
