package interface_adapter.risk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data_access.InMemoryPortfolioRepository;
import entity.AssetClass;
import entity.Benchmark;
import entity.Portfolio;
import entity.PricePoint;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import use_case.performance.PerformanceStockDataAccessInterface;
import use_case.risk.RiskInteractor;

/** Checks the wording for prices whose risk is known, through the real use case. */
class RiskPresenterTest {
  private static final LocalDate START = LocalDate.of(2026, 1, 5);
  private static final double[] UP_AND_DOWN = {100, 104, 98, 103, 97, 105, 99, 106, 100, 104, 95};

  private final RiskViewModel viewModel = new RiskViewModel();
  private final Map<String, double[]> prices = new HashMap<>();

  @Test
  void describesAPortfolioThatMovesLikeTheMarket() {
    prices.put("AAPL", UP_AND_DOWN);
    prices.put("MSFT", UP_AND_DOWN);
    prices.put("SPY", UP_AND_DOWN);
    measure("AAPL", "MSFT");

    RiskState state = viewModel.getState();
    assertEquals("1.00", state.getBeta());
    assertEquals("-10.4%", state.getMaxDrawdown());
    assertEquals("-10.4%", state.getMaxDrawdownNote());
    assertEquals("You swing about as much as the market.", state.getHeadline());
    assertTrue(state.getSummary().contains("returned -5.0%"), state.getSummary());
    assertTrue(state.getSummary().contains("swung about as much as the S&P 500"));
    assertTrue(state.getSummary().contains("has not fully recovered yet"));
    assertTrue(state.getSummary().contains("tended to move 1.00% in the same direction"));
    assertTrue(state.getSummary().contains("AAPL and MSFT moved closely together"));
    assertEquals("2026-01-05 to 2026-01-15, 10 daily price changes", state.getBasis());
    assertEquals(11, state.getPortfolioDrawdowns().size());
  }

  @Test
  void leavesOutTheComparisonWithoutAMarketIndex() {
    prices.put("AAPL", UP_AND_DOWN);
    measure("AAPL");

    RiskState state = viewModel.getState();
    assertEquals("-", state.getBeta());
    assertEquals("", state.getBenchmarkName());
    assertTrue(state.getBenchmarkDrawdowns().isEmpty());
    assertFalse(state.getSummary().contains("swung"));
    assertEquals("Your worst drop was 10.4%.", state.getHeadline());
    assertEquals("-", state.getMaxDrawdownNote());
    assertFalse(state.getWarning().isEmpty());
  }

  @Test
  void aSteadyClimbHasNoDrop() {
    prices.put("AAPL", new double[] {100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110});
    prices.put("SPY", UP_AND_DOWN);
    measure("AAPL");

    RiskState state = viewModel.getState();
    assertEquals("0.0%", state.getMaxDrawdown());
    assertTrue(state.getSummary().contains("It never fell below an earlier high."));
    assertTrue(state.getSummary().contains("swung less than"));
    assertEquals("You swing less than the market.", state.getHeadline());
  }

  @Test
  void aBumpyPortfolioIsSaidToSwingMore() {
    prices.put("AAPL", new double[] {100, 120, 90, 125, 85, 130, 80, 120, 90, 125, 85});
    prices.put("SPY", UP_AND_DOWN);
    measure("AAPL");

    assertEquals("You swing more than the market.", viewModel.getState().getHeadline());
  }

  @Test
  void aFailureReplacesOldResults() {
    prices.put("AAPL", UP_AND_DOWN);
    measure("AAPL");
    new RiskPresenter(viewModel).prepareFailView("Nope.");

    assertEquals("Nope.", viewModel.getState().getError());
    assertEquals("-", viewModel.getState().getVolatility());
  }

  private void measure(String... tickers) {
    Portfolio portfolio = new Portfolio("p", "haroun", "My Portfolio");
    for (String ticker : tickers) {
      Security security = new Security(ticker, ticker, AssetClass.STOCK);
      portfolio.addTransaction(
          new Transaction(ticker, security, TransactionType.BUY, 1, 100, START));
    }
    InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
    portfolios.save(portfolio);
    new RiskController(new RiskInteractor(portfolios, new Prices(), new RiskPresenter(viewModel)))
        .execute("haroun", START, START.plusDays(10), "SPY", 3);
  }

  private final class Prices implements PerformanceStockDataAccessInterface {
    @Override
    public List<PricePoint> getPriceHistory(String ticker, LocalDate start, LocalDate end) {
      List<PricePoint> points = new ArrayList<>();
      double[] closes = prices.getOrDefault(ticker, new double[0]);
      for (int day = 0; day < closes.length; day++) {
        points.add(new PricePoint(START.plusDays(day), closes[day]));
      }
      return points;
    }

    @Override
    public Benchmark getBenchmarkSeries(String symbol, LocalDate start, LocalDate end) {
      List<PricePoint> points = getPriceHistory(symbol, start, end);
      return points.isEmpty() ? null : new Benchmark("S&P 500", symbol, points);
    }
  }
}
