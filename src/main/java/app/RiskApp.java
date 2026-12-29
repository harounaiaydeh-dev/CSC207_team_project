package app;

import interface_adapter.account.LoggedInViewModel;
import interface_adapter.risk.RiskController;
import interface_adapter.risk.RiskPresenter;
import interface_adapter.risk.RiskViewModel;
import use_case.PortfolioRepository;
import use_case.performance.PerformanceStockDataAccessInterface;
import use_case.risk.RiskInteractor;
import view.risk.RiskView;

/** Wires up the risk screen. */
public final class RiskApp {
  private RiskApp() {}

  /**
   * Builds the risk screen and connects it to its use case.
   *
   * @param portfolios the shared portfolio repository
   * @param stockData where past prices and market indexes come from
   * @param session the shared logged-in state
   * @return the ready-to-show risk screen
   */
  public static RiskView createView(
      PortfolioRepository portfolios,
      PerformanceStockDataAccessInterface stockData,
      LoggedInViewModel session) {
    RiskViewModel viewModel = new RiskViewModel();
    RiskController controller =
        new RiskController(new RiskInteractor(portfolios, stockData, new RiskPresenter(viewModel)));
    return new RiskView(controller, viewModel, session);
  }
}
