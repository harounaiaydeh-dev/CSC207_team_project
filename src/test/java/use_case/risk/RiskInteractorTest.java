package use_case.risk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data_access.InMemoryPortfolioRepository;
import entity.AssetClass;
import entity.Benchmark;
import entity.Portfolio;
import entity.PricePoint;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioRepository;
import use_case.performance.PerformanceStockDataAccessInterface;

/** The expected numbers were worked out separately in Python from the same prices. */
class RiskInteractorTest {
  private static final double EXACT = 1e-9;
  private static final LocalDate START = LocalDate.of(2026, 1, 5);
  private static final LocalDate END = LocalDate.of(2026, 1, 21);
  private static final double[] STOCK = {
    100, 102, 101, 105, 103, 99, 97, 100, 104, 108, 107, 111, 110
  };
  private static final double[] MARKET = {
    50, 50.5, 50.2, 51.5, 51, 50, 49.5, 50.4, 51.6, 52.5, 52.4, 53.5, 53
  };

  private PortfolioRepository portfolios = new InMemoryPortfolioRepository();
  private final Portfolio portfolio = new Portfolio("p", "haroun", "My Portfolio");
  private final Prices prices = new Prices();
  private final Recorder result = new Recorder();

  @Test
  void measuresKnownPrices() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);

    measure(START, END);

    RiskMetrics measured = result.output.getPortfolio();
    assertEquals(0.4762276545603144, measured.getVolatility(), EXACT);
    assertEquals(4.741069788075314, measured.getSharpeRatio().getAsDouble(), EXACT);
    assertEquals(1.7748721749513097, result.output.getBeta().getAsDouble(), EXACT);
    assertEquals(-0.07619047619047614, measured.getMaxDrawdown(), EXACT);
    assertEquals(LocalDate.of(2026, 1, 8), measured.getPeakDate());
    assertEquals(LocalDate.of(2026, 1, 13), measured.getTroughDate());
    assertEquals(LocalDate.of(2026, 1, 16), measured.getRecoveryDate());
    assertEquals(0.10, measured.getTotalReturn(), EXACT);
    assertEquals(0.26499734356597276, result.output.getBenchmark().getVolatility(), EXACT);
    assertFalse(result.output.isWeekly());
    assertEquals(13, result.output.getDates().size());
  }

  @Test
  void addingOrTakingOutMoneyDoesNotChangeTheReturns() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    // Traded at the closing price, so the only thing that changes is how much is invested.
    buy("AAPL", 500, 105, LocalDate.of(2026, 1, 8));
    sell("AAPL", 300, 97, LocalDate.of(2026, 1, 13));

    measure(START, END);

    assertEquals(0.10, result.output.getPortfolio().getTotalReturn(), EXACT);
    assertEquals(0.4762276545603144, result.output.getPortfolio().getVolatility(), EXACT);
    assertEquals(-0.07619047619047614, result.output.getPortfolio().getMaxDrawdown(), EXACT);
  }

  @Test
  void newSharesOnlyCountFromThePricePaid() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    // 10 old shares gain 2%, then 20 shares worth 2,040 at the close join after costing 1,980.
    buy("AAPL", 20, 99, LocalDate.of(2026, 1, 6));

    measure(START, END);

    double firstDay = 1.02 * (1020 + 2040) / (1020 + 1980);
    assertEquals(firstDay * 110 / 102 - 1, result.output.getPortfolio().getTotalReturn(), EXACT);
  }

  @Test
  void sharesBoughtAndSoldBetweenTwoPricesStillCount() {
    prices.daily("AAPL", STOCK);
    prices.daily("MSFT", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    // Worth 1,020 at the close. The day trade makes 10% on 1,000.
    buy("MSFT", 10, 100, LocalDate.of(2026, 1, 6));
    sell("MSFT", 10, 110, LocalDate.of(2026, 1, 6));

    measure(START, END);

    double firstDay = 1.02 * (1020 + 1100) / (1020 + 1000);
    assertEquals(firstDay * 110 / 102 - 1, result.output.getPortfolio().getTotalReturn(), EXACT);
  }

  @Test
  void swappingOneStockForAnotherIsNotCountedAsNewMoney() {
    prices.daily("AAPL", STOCK);
    prices.daily("MSFT", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    sell("AAPL", 10, 105, LocalDate.of(2026, 1, 8));
    buy("MSFT", 10, 105, LocalDate.of(2026, 1, 8));

    measure(START, END);

    assertEquals(0.4762276545603144, result.output.getPortfolio().getVolatility(), EXACT);
  }

  @Test
  void cashHalvesTheSwings() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    buy("CASH", 1000, 1, START);

    measure(START, END);

    assertEquals(0.05, result.output.getPortfolio().getTotalReturn(), EXACT);
    assertTrue(result.output.getPortfolio().getVolatility() < 0.25);
    assertEquals(List.of("AAPL"), result.output.getCorrelations().getTickers());
  }

  @Test
  void measuringStartsWhenTheFirstInvestmentIsMade() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("CASH", 1000, 1, START.minusYears(2));
    buy("AAPL", 10, 102, LocalDate.of(2026, 1, 6));

    measure(null, END);

    assertEquals(LocalDate.of(2026, 1, 6), result.output.getDates().get(0));
  }

  @Test
  void dailyPricesAreReadWeeklyIfAnotherHoldingOnlyHasWeeklyOnes() {
    LocalDate start = LocalDate.of(2026, 1, 2);
    prices.wave("AAPL", start, 120, 1);
    prices.wave("MSFT", start, 120, 7);
    prices.wave("SPY", start, 120, 1);
    buy("AAPL", 10, 100, start);
    buy("MSFT", 10, 100, start);

    measure(start, start.plusDays(119));

    assertTrue(result.output.isWeekly());
    assertEquals(18, result.output.getDates().size());
    for (LocalDate date : result.output.getDates()) {
      assertEquals(DayOfWeek.FRIDAY, date.getDayOfWeek());
    }
    // The same wave read on the same days is the same series.
    assertEquals(1, result.output.getCorrelations().get(0, 1).getAsDouble(), EXACT);
    assertEquals(1, result.output.getBeta().getAsDouble(), EXACT);
  }

  @Test
  void correlationIsMinusOneForOppositesAndUnknownForFlatPrices() {
    double[] opposite = new double[STOCK.length];
    double[] flat = new double[STOCK.length];
    opposite[0] = 100;
    flat[0] = 100;
    for (int i = 1; i < STOCK.length; i++) {
      opposite[i] = opposite[i - 1] * (1 - (STOCK[i] / STOCK[i - 1] - 1));
      flat[i] = 100;
    }
    prices.daily("AAPL", STOCK);
    prices.daily("INVERSE", opposite);
    prices.daily("FLAT", flat);
    prices.daily("SPY", MARKET);
    buy("AAPL", 30, 100, START);
    buy("INVERSE", 20, 100, START);
    buy("FLAT", 10, 100, START);

    measure(START, END);

    CorrelationMatrix matrix = result.output.getCorrelations();
    assertEquals(List.of("AAPL", "INVERSE", "FLAT"), matrix.getTickers(), "largest first");
    assertEquals(-1, matrix.get(0, 1).getAsDouble(), EXACT);
    assertEquals(matrix.get(0, 1), matrix.get(1, 0));
    assertTrue(matrix.get(0, 2).isEmpty());
    assertEquals(1, matrix.get(2, 2).getAsDouble());
  }

  @Test
  void onlyTheLargestCurrentHoldingsAreCompared() {
    prices.daily("SPY", MARKET);
    for (int i = 0; i < 10; i++) {
      prices.daily("S" + i, STOCK);
      buy("S" + i, 10 + i, 100, START);
    }
    prices.daily("SOLD", STOCK);
    buy("SOLD", 900, 100, START);
    sell("SOLD", 900, 105, LocalDate.of(2026, 1, 8));

    measure(START, END);

    List<String> tickers = result.output.getCorrelations().getTickers();
    assertEquals(RiskInteractor.MAX_CORRELATED, tickers.size());
    assertEquals("S9", tickers.get(0));
    assertFalse(tickers.contains("SOLD"));
  }

  @Test
  void flatPortfolioHasNoSharpeRatioOrDrop() {
    double[] flat = new double[STOCK.length];
    Arrays.fill(flat, 20);
    prices.daily("FLAT", flat);
    prices.daily("SPY", MARKET);
    buy("FLAT", 1, 20, START);

    measure(START, END);

    assertEquals(0, result.output.getPortfolio().getVolatility(), EXACT);
    assertTrue(result.output.getPortfolio().getSharpeRatio().isEmpty());
    assertNull(result.output.getPortfolio().getTroughDate());
  }

  @Test
  void aDropThatHasNotBeenMadeBackHasNoRecoveryDate() {
    prices.daily("AAPL", 100, 101, 102, 103, 104, 105, 104, 103, 102, 101, 100, 99, 100);
    prices.daily("SPY", MARKET);
    buy("AAPL", 1, 100, START);

    measure(START, END);

    assertEquals(99.0 / 105 - 1, result.output.getPortfolio().getMaxDrawdown(), EXACT);
    assertNull(result.output.getPortfolio().getRecoveryDate());
  }

  @Test
  void worksWithoutMarketPrices() {
    prices.daily("AAPL", STOCK);
    buy("AAPL", 10, 100, START);

    measure(START, END);

    assertNull(result.output.getBenchmark());
    assertTrue(result.output.getBeta().isEmpty());
    assertEquals(0.4762276545603144, result.output.getPortfolio().getVolatility(), EXACT);
    assertTrue(warnings().contains("Market index prices are unavailable"));
  }

  @Test
  void holdingsWithoutPricesAreLeftOutAndNamed() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);
    buy("MYSTERY", 1000, 100, LocalDate.of(2026, 1, 8));

    measure(START, END);

    assertEquals(0.4762276545603144, result.output.getPortfolio().getVolatility(), EXACT);
    assertTrue(warnings().contains("Left out MYSTERY"));
  }

  @Test
  void likelyStockSplitIsPointedOut() {
    prices.daily("AAPL", 100, 101, 102, 103, 104, 105, 26, 26.2, 26.1, 26.3, 26.5, 26.4, 26.6);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);

    measure(START, END);

    assertTrue(warnings().contains("AAPL changed by -75% by 2026-01-13"), warnings());
  }

  @Test
  void missingPricesAndShortHistoryArePointedOut() {
    prices.daily("AAPL", STOCK);
    prices.daily("SPY", MARKET);
    buy("AAPL", 10, 100, START);

    measure(START, END.plusDays(30));

    assertTrue(warnings().contains("Some prices in this range are missing"));
    assertTrue(warnings().contains("Based on only 12 price changes"));
  }

  @Test
  void explainsWhyRiskCannotBeMeasured() {
    measure(START, END);
    assertEquals("Add a trade on the Dashboard first.", result.error);

    buy("CASH", 100, 1, START);
    measure(START, END);
    assertEquals("Cash alone has no market risk to measure.", result.error);

    buy("AAPL", 10, 100, START);
    measure(START, END);
    assertEquals("No price history is available for AAPL right now.", result.error);

    prices.daily("AAPL", 100, 101, 102);
    prices.daily("SPY", 50, 51, 52);
    measure(START, END);
    assertTrue(result.error.startsWith("Only 2 price changes are available"), result.error);

    buy("SHOP.TRT", 10, 100, START);
    measure(START, END);
    assertTrue(result.error.contains("different quote markets"));
  }

  @Test
  void rangeAfterEverythingWasSoldIsExplained() {
    prices.daily("AAPL", STOCK);
    buy("AAPL", 10, 100, START.minusYears(1));
    sell("AAPL", 10, 100, START.minusMonths(6));

    measure(START, END);

    assertEquals("You held no investments in this range.", result.error);
  }

  @Test
  void invalidInputIsExplained() {
    buy("AAPL", 10, 100, START);
    for (double rate : new double[] {-0.01, 0.26, Double.NaN}) {
      interactor().execute(new RiskInputData("haroun", START, END, "SPY", rate));
      assertEquals("The risk-free rate must be between 0% and 25%.", result.error);
    }
    interactor().execute(new RiskInputData(" ", START, END, "SPY", 0.03));
    assertEquals("Please log in to measure your risk.", result.error);

    portfolios =
        new InMemoryPortfolioRepository() {
          @Override
          public Portfolio findByOwner(String username) {
            throw new PortfolioDataAccessException("broken");
          }
        };
    interactor().execute(new RiskInputData("haroun", START, END, "SPY", 0.03));
    assertEquals("Could not load your portfolio. Please try again.", result.error);
  }

  private String warnings() {
    return String.join(" ", result.output.getWarnings());
  }

  private void measure(LocalDate start, LocalDate end) {
    interactor().execute(new RiskInputData("haroun", start, end, "SPY", 0.03));
  }

  private RiskInteractor interactor() {
    return new RiskInteractor(portfolios, prices, result);
  }

  private void buy(String ticker, double quantity, double price, LocalDate date) {
    trade(ticker, TransactionType.BUY, quantity, price, date);
  }

  private void sell(String ticker, double quantity, double price, LocalDate date) {
    trade(ticker, TransactionType.SELL, quantity, price, date);
  }

  private void trade(
      String ticker, TransactionType type, double quantity, double price, LocalDate date) {
    Security security =
        Security.isCashTicker(ticker)
            ? Security.cash()
            : new Security(ticker, ticker, AssetClass.STOCK);
    String id = "t" + portfolio.getTransactions().size();
    portfolio.addTransaction(new Transaction(id, security, type, quantity, price, date));
    portfolios.save(portfolio);
  }

  /** Made-up prices held in memory. */
  private static final class Prices implements PerformanceStockDataAccessInterface {
    private final Map<String, TreeMap<LocalDate, Double>> series = new HashMap<>();

    /** One close per weekday from the start of the tests' range. */
    void daily(String ticker, double... closes) {
      TreeMap<LocalDate, Double> prices = new TreeMap<>();
      LocalDate date = START;
      for (double close : closes) {
        while (date.getDayOfWeek().getValue() > 5) {
          date = date.plusDays(1);
        }
        prices.put(date, close);
        date = date.plusDays(1);
      }
      series.put(ticker, prices);
    }

    /** The same wave for every ticker, on every weekday or only every 7 days. */
    void wave(String ticker, LocalDate start, int days, int step) {
      TreeMap<LocalDate, Double> prices = new TreeMap<>();
      for (int day = 0; day < days; day += step) {
        LocalDate date = start.plusDays(day);
        if (date.getDayOfWeek().getValue() <= 5) {
          prices.put(date, 100 + 5 * Math.sin(day / 9.0));
        }
      }
      series.put(ticker, prices);
    }

    @Override
    public List<PricePoint> getPriceHistory(String ticker, LocalDate start, LocalDate end) {
      List<PricePoint> points = new ArrayList<>();
      series
          .getOrDefault(ticker, new TreeMap<>())
          .forEach((date, close) -> points.add(new PricePoint(date, close)));
      return points;
    }

    @Override
    public Benchmark getBenchmarkSeries(String symbol, LocalDate start, LocalDate end) {
      return series.containsKey(symbol)
          ? new Benchmark("S&P 500", symbol, getPriceHistory(symbol, start, end))
          : null;
    }
  }

  private static final class Recorder implements RiskOutputBoundary {
    private RiskOutputData output;
    private String error;

    @Override
    public void prepareSuccessView(RiskOutputData outputData) {
      output = outputData;
    }

    @Override
    public void prepareFailView(String errorMessage) {
      error = errorMessage;
    }
  }
}
