package app;

import data_access.AlphaVantageStockDataAccess;
import data_access.DatabaseConnection;
import data_access.DatabaseInflationDataGateway;
import data_access.DatabaseMarketDataCache;
import data_access.DatabasePortfolioRepository;
import data_access.DatabaseUserRepository;
import data_access.DemoInflationDataGateway;
import data_access.DemoStockDataAccess;
import data_access.FallbackStockDataAccess;
import data_access.InMemoryPortfolioRepository;
import data_access.account.Pbkdf2PasswordHasher;
import interface_adapter.account.LoggedInState;
import interface_adapter.account.LoggedInViewModel;
import interface_adapter.account.LoginController;
import interface_adapter.account.LoginPresenter;
import interface_adapter.account.LoginViewModel;
import interface_adapter.account.LogoutController;
import interface_adapter.account.LogoutPresenter;
import interface_adapter.account.SignupController;
import interface_adapter.account.SignupPresenter;
import interface_adapter.account.SignupViewModel;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import use_case.InflationDataGateway;
import use_case.PortfolioRepository;
import use_case.UserRepository;
import use_case.account.LoginInteractor;
import use_case.account.LogoutInteractor;
import use_case.account.PasswordHasher;
import use_case.account.PasswordPolicy;
import use_case.account.SignupInteractor;
import use_case.dashboard.DashboardStockDataAccessInterface;
import use_case.performance.PerformanceStockDataAccessInterface;
import use_case.rebalance.RebalanceStockDataAccessInterface;
import use_case.stock_lookup.StockLookupDataAccessInterface;
import view.StockLookupView;
import view.account.AccountViewManager;
import view.account.LoggedInView;
import view.account.LoginView;
import view.account.SignupView;
import view.common.AppTheme;
import view.common.NavIcon;
import view.dashboard.DashboardView;
import view.performance.PerformanceView;
import view.rebalance.RebalanceView;
import view.risk.RiskView;

/**
 * Starts the integrated Portfolio Tracker &amp; Rebalancer application, wiring UC1 (Account &amp;
 * Session), UC2 (Portfolio Dashboard), UC3 (Stock Lookup &amp; Evaluator), UC4 (Performance vs.
 * Benchmark &amp; Inflation), and UC5 (Rebalancing Planner) to shared SQLite persistence and market
 * data.
 */
public final class AccountApp {
  /** Where accounts, portfolios, and CPI observations are stored locally. */
  private static final Path DATABASE_FILE = DatabaseConnection.DEFAULT_DATABASE_FILE;

  private AccountApp() {}

  /**
   * Loads the market data and SQLite configuration and opens the application window on Swing's
   * event thread.
   */
  public static void main(String[] args) throws IOException {
    AppTheme.install();
    boolean demo = java.util.Arrays.asList(args).contains("--demo");
    DatabaseConnection database =
        new DatabaseConnection(demo ? Path.of("portfolio_tracker_demo.db") : DATABASE_FILE);
    UserRepository users = new DatabaseUserRepository(database);
    PortfolioRepository portfolios = new DatabasePortfolioRepository(database);
    InflationDataGateway cpiDatabase = new DatabaseInflationDataGateway(database);
    AlphaVantageStockDataAccess alphaVantage =
        demo
            ? new AlphaVantageStockDataAccess("")
            : new AlphaVantageStockDataAccess(
                StockLookupApp.readApiKey(), new DatabaseMarketDataCache(database));
    FallbackStockDataAccess marketData =
        new FallbackStockDataAccess(
            alphaVantage,
            demo ? new DemoStockDataAccess() : null,
            cpiDatabase,
            demo ? new DemoInflationDataGateway() : null);

    SwingUtilities.invokeLater(
        () -> {
          AccountViewManager screens =
              createScreens(
                  users,
                  new Pbkdf2PasswordHasher(),
                  portfolios,
                  marketData,
                  marketData,
                  marketData,
                  marketData,
                  marketData,
                  true);
          JFrame window =
              new JFrame(
                  demo
                      ? "Portfolio Tracker & Rebalancer - Simulated Demo"
                      : "Portfolio Tracker & Rebalancer");
          window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
          window.setContentPane(screens);
          window.pack();
          window.setMinimumSize(new Dimension(1080, 680));
          // Fits smaller laptop screens too.
          Rectangle screen =
              GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
          window.setSize(Math.min(1360, screen.width), Math.min(880, screen.height));
          window.setLocationRelativeTo(null);
          window.setVisible(true);
        });
  }

  /**
   * Wires the sign-up, log-in and log-out flows and all the feature tabs with in-memory portfolios
   * and offline demo fallback data.
   *
   * @param users where accounts are loaded and saved
   * @param hasher hashes and checks passwords
   * @return the account and feature screens, ready to place in a window
   */
  public static AccountViewManager createScreens(UserRepository users, PasswordHasher hasher) {
    FallbackStockDataAccess offlineData =
        new FallbackStockDataAccess(
            new AlphaVantageStockDataAccess(""), new DemoInflationDataGateway());
    return createScreens(
        users,
        hasher,
        new InMemoryPortfolioRepository(),
        offlineData,
        offlineData,
        offlineData,
        offlineData,
        offlineData);
  }

  /**
   * Builds the login flow and wires all the feature screens (Dashboard, Stock Lookup, Performance,
   * Rebalance, Risk) to the shared session and repositories.
   *
   * @param users where user accounts are stored
   * @param hasher hashes and verifies passwords
   * @param portfolios where portfolios and transactions are stored
   * @param lookupData market quote, history and metrics source for UC3
   * @param dashboardData security lookup and current price source for UC2
   * @param performanceData price history and benchmark source for UC4
   * @param rebalanceData current price source for UC5
   * @param inflationData CPI inflation series source for UC4
   * @return the root screen manager
   */
  public static AccountViewManager createScreens(
      UserRepository users,
      PasswordHasher hasher,
      PortfolioRepository portfolios,
      StockLookupDataAccessInterface lookupData,
      DashboardStockDataAccessInterface dashboardData,
      PerformanceStockDataAccessInterface performanceData,
      RebalanceStockDataAccessInterface rebalanceData,
      InflationDataGateway inflationData) {
    return createScreens(
        users,
        hasher,
        portfolios,
        lookupData,
        dashboardData,
        performanceData,
        rebalanceData,
        inflationData,
        false);
  }

  static AccountViewManager createScreens(
      UserRepository users,
      PasswordHasher hasher,
      PortfolioRepository portfolios,
      StockLookupDataAccessInterface lookupData,
      DashboardStockDataAccessInterface dashboardData,
      PerformanceStockDataAccessInterface performanceData,
      RebalanceStockDataAccessInterface rebalanceData,
      InflationDataGateway inflationData,
      boolean backgroundMarketData) {
    SignupViewModel signupViewModel = new SignupViewModel();
    LoginViewModel loginViewModel = new LoginViewModel();
    LoggedInViewModel loggedInViewModel = new LoggedInViewModel();

    SignupController signupController =
        new SignupController(
            new SignupInteractor(
                users,
                hasher,
                new PasswordPolicy(),
                new SignupPresenter(signupViewModel, loggedInViewModel)));
    LoginController loginController =
        new LoginController(
            new LoginInteractor(
                users, hasher, new LoginPresenter(loginViewModel, loggedInViewModel)));
    LogoutController logoutController =
        new LogoutController(
            new LogoutInteractor(new LogoutPresenter(loggedInViewModel, loginViewModel)),
            loggedInViewModel);

    AccountViewManager screens =
        new AccountViewManager(
            signupViewModel.getViewName(),
            loginViewModel.getViewName(),
            loggedInViewModel.getViewName(),
            loggedInViewModel);
    final SignupView signupView =
        new SignupView(signupController, signupViewModel, screens::showLogin);
    final LoginView loginView = new LoginView(loginController, loginViewModel, screens::showSignup);
    final LoggedInView loggedInView = new LoggedInView(logoutController, loggedInViewModel);

    // One shared portfolio store for every feature: purchases in Dashboard or Stock Lookup
    // are immediately visible in Dashboard, Performance, and Rebalance.
    DashboardView dashboardView =
        DashboardApp.createView(
            portfolios, dashboardData, performanceData::getPriceHistory, loggedInViewModel);
    final StockLookupView stockLookupView =
        StockLookupApp.createView(
            lookupData, dashboardData, portfolios, loggedInViewModel, dashboardView::refresh);
    PerformanceView performanceView =
        PerformanceApp.createView(portfolios, performanceData, inflationData, loggedInViewModel);
    RebalanceView rebalanceView =
        RebalanceApp.createView(portfolios, rebalanceData, loggedInViewModel);
    RiskView riskView = RiskApp.createView(portfolios, performanceData, loggedInViewModel);
    if (backgroundMarketData) {
      dashboardView.enableBackgroundMarketData();
      performanceView.enableBackgroundMarketData();
      rebalanceView.enableBackgroundMarketData();
      riskView.enableBackgroundMarketData();
    }

    JTabbedPane features = new JTabbedPane();
    features.setName("featureTabs");
    features.addTab("Dashboard", null, dashboardView, "View holdings, total value, and add trades");
    features.addTab(
        "Stock Lookup", null, stockLookupView, "Look up quotes, price history, and record buys");
    features.addTab(
        "Performance",
        null,
        performanceView,
        "Compare portfolio returns against a benchmark and inflation");
    features.addTab(
        "Rebalance", null, rebalanceView, "Plan trades to match your target asset allocation");
    features.addTab("Risk", null, riskView, "See how much your portfolio swings, and why");
    features.setMnemonicAt(0, KeyEvent.VK_1);
    features.setMnemonicAt(1, KeyEvent.VK_2);
    features.setMnemonicAt(2, KeyEvent.VK_3);
    features.setMnemonicAt(3, KeyEvent.VK_4);
    features.setMnemonicAt(4, KeyEvent.VK_5);
    features.addChangeListener(
        e -> {
          if (features.getSelectedComponent() == dashboardView) {
            dashboardView.refresh();
          }
        });
    loggedInViewModel.addPropertyChangeListener(
        e ->
            SwingUtilities.invokeLater(
                () -> {
                  LoggedInState state = (LoggedInState) e.getNewValue();
                  if (state != null && state.isLoggedIn()) {
                    features.setSelectedIndex(0);
                  }
                }));
    loggedInView.showFeatures(
        features,
        NavIcon.DASHBOARD,
        NavIcon.LOOKUP,
        NavIcon.PERFORMANCE,
        NavIcon.REBALANCE,
        NavIcon.RISK);

    screens.addScreen(signupView.getViewName(), signupView);
    screens.addScreen(loginView.getViewName(), loginView);
    screens.addScreen(loggedInView.getViewName(), loggedInView);
    screens.showLogin();
    return screens;
  }
}
