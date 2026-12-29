package data_access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.Benchmark;
import entity.PricePoint;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import use_case.stock_lookup.StockDataException;
import use_case.stock_lookup.StockLookupDataAccessInterface;

class DemoStockDataAccessTest {
  private static final double DELTA = 1e-9;
  private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);
  private static final List<String> TICKERS =
      List.of("AAPL", "MSFT", "GOOGL", "SPY", "BND", "TLT", "GLD", "CASH", "BIL", "XIU");
  private final DemoStockDataAccess data = new DemoStockDataAccess(TODAY);

  @Test
  void historyEndsAtTodaysDemoPrice() throws Exception {
    assertEquals(data.getCurrentPrice("AAPL"), data.priceOn("AAPL", TODAY), DELTA);
  }

  @Test
  void everyTickerEndsAtItsCurrentPrice() throws Exception {
    for (LocalDate day = TODAY; day.isBefore(TODAY.plusDays(7)); day = day.plusDays(1)) {
      DemoStockDataAccess onDay = new DemoStockDataAccess(day);
      for (String ticker : TICKERS) {
        assertEquals(onDay.getCurrentPrice(ticker), onDay.priceOn(ticker, day), DELTA);
        assertEquals(onDay.getCurrentPrice(ticker), onDay.priceOn(ticker, day.plusDays(3)), DELTA);
      }
    }
  }

  @Test
  void historyHasEveryWeekdayAndBothEnds() {
    LocalDate sunday = LocalDate.of(2026, 11, 8);

    List<PricePoint> history = data.getPriceHistory("AAPL", sunday, TODAY);

    assertEquals(11, history.size(), "the Sunday it starts on and 10 weekdays");
    assertEquals(sunday, history.get(0).getDate());
    assertEquals(sunday.plusDays(1), history.get(1).getDate());
    assertEquals(TODAY, history.get(history.size() - 1).getDate());
    assertEquals("AAPL", history.get(0).getSecurity().getTicker());
  }

  @Test
  void weekendsKeepFridaysPrice() {
    LocalDate friday = LocalDate.of(2026, 11, 13);

    assertEquals(data.priceOn("AAPL", friday), data.priceOn("AAPL", friday.plusDays(2)), DELTA);
  }

  @Test
  void swingsAreRealisticForEachKindOfInvestment() {
    assertBetween(0.10, 0.20, volatility("SPY"));
    assertBetween(0.18, 0.35, volatility("AAPL"));
    assertBetween(0.03, 0.08, volatility("BND"));
    assertBetween(0.10, 0.20, volatility("GLD"));
    assertBetween(0.00, 0.01, volatility("BIL"));
    assertEquals(0, volatility("CASH"), DELTA);
  }

  @Test
  void relatedInvestmentsMoveTogether() {
    assertBetween(0.5, 0.9, correlation("AAPL", "SPY"));
    assertBetween(0.8, 1.0, correlation("BND", "TLT"));
    assertBetween(-0.3, 0.3, correlation("SPY", "TLT"));
  }

  @Test
  void pricesStayNearTheirTrendForDecades() {
    for (String ticker : TICKERS) {
      for (int year = 0; year < 40; year++) {
        double price = data.priceOn(ticker, TODAY.minusYears(year));
        assertTrue(Double.isFinite(price) && price > 0, ticker + " was " + price);
      }
    }
    assertBetween(190 / 1.6, 190 / 0.95, data.priceOn("AAPL", TODAY.minusYears(1)));
  }

  @Test
  void sameDateAlwaysGivesSamePrice() {
    LocalDate date = LocalDate.of(2025, 3, 14);

    assertEquals(
        data.priceOn("GLD", date), new DemoStockDataAccess(TODAY).priceOn("GLD", date), DELTA);
  }

  @Test
  void pastPricesStayTheSameOnLaterDays() {
    DemoStockDataAccess monthsLater = new DemoStockDataAccess(TODAY.plusMonths(4));

    for (String ticker : TICKERS) {
      for (int week = 0; week < 60; week++) {
        LocalDate date = TODAY.minusWeeks(week);
        assertEquals(data.priceOn(ticker, date), monthsLater.priceOn(ticker, date), DELTA, ticker);
      }
    }
  }

  @Test
  void benchmarksHaveReadableNames() {
    Benchmark sp500 = data.getBenchmarkSeries("SPY", TODAY.minusYears(1), TODAY);
    Benchmark tsx = data.getBenchmarkSeries("XIU", TODAY.minusYears(1), TODAY);

    assertEquals("S&P 500", sp500.getName());
    assertEquals("S&P/TSX 60", tsx.getName());
    assertTrue(sp500.hasDataInRange(TODAY.minusYears(1), TODAY));
  }

  @Test
  void unknownSymbolsGiveNoData() {
    assertNull(data.getBenchmarkSeries("NOPE", TODAY.minusYears(1), TODAY));
    assertTrue(data.getPriceHistory("NOPE", TODAY.minusYears(1), TODAY).isEmpty());
  }

  @Test
  void demoInflationRisesAboutTwoAndAHalfPercentAYear() {
    Benchmark cpi = new DemoInflationDataGateway(TODAY).getCpiSeries(TODAY.minusYears(1), TODAY);

    double yearly = cpi.getTotalReturn(TODAY.minusYears(1), TODAY);

    assertTrue(yearly > 0.02 && yearly < 0.03, "Inflation was " + yearly);
  }

  @Test
  void lookupReturnsSnapshotForKnownSecuritiesAndThrowsForUnknown() throws Exception {
    StockLookupDataAccessInterface.Result apple = data.lookup(" aapl ");
    assertEquals("Apple Inc.", apple.getSnapshot().getQuote().getSecurity().getName());
    assertEquals(190.0, apple.getSnapshot().getQuote().getClose(), DELTA);
    assertTrue(apple.getSnapshot().getMetrics().getPriceToEarnings().isPresent());
    assertFalse(apple.getSnapshot().getHistory().isEmpty());

    StockLookupDataAccessInterface.Result bond = data.lookup("BND");
    assertFalse(bond.getSnapshot().getMetrics().getPriceToEarnings().isPresent());
    assertEquals("Fundamentals are unavailable.", bond.getFundamentalsWarning());

    assertThrows(StockDataException.class, () -> data.lookup("UNKNOWN"));
  }

  private static void assertBetween(double low, double high, double value) {
    assertTrue(value >= low && value <= high, value + " is not from " + low + " to " + high);
  }

  /** Returns the yearly swing of a ticker's daily changes over the last three years. */
  private double volatility(String ticker) {
    return Math.sqrt(covariance(ticker, ticker) * 252);
  }

  private double correlation(String first, String second) {
    return covariance(first, second)
        / Math.sqrt(covariance(first, first) * covariance(second, second));
  }

  private double covariance(String first, String second) {
    double[] a = changes(first);
    double[] b = changes(second);
    double meanA = Arrays.stream(a).average().orElseThrow();
    double meanB = Arrays.stream(b).average().orElseThrow();
    double sum = 0;
    for (int i = 0; i < a.length; i++) {
      sum += (a[i] - meanA) * (b[i] - meanB);
    }
    return sum / (a.length - 1);
  }

  private double[] changes(String ticker) {
    List<PricePoint> history = data.getPriceHistory(ticker, TODAY.minusYears(3), TODAY);
    double[] changes = new double[history.size() - 1];
    for (int i = 0; i < changes.length; i++) {
      changes[i] = history.get(i + 1).getClose() / history.get(i).getClose() - 1;
    }
    return changes;
  }
}
