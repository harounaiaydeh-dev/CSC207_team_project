package data_access;

import entity.AssetClass;
import entity.Benchmark;
import entity.PricePoint;
import entity.Security;
import entity.StockMetrics;
import entity.StockSnapshot;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import use_case.dashboard.DashboardStockDataAccessInterface;
import use_case.dashboard.PriceUnavailableException;
import use_case.performance.PerformanceStockDataAccessInterface;
import use_case.rebalance.RebalanceStockDataAccessInterface;
import use_case.stock_lookup.StockDataException;
import use_case.stock_lookup.StockLookupDataAccessInterface;

/**
 * A fixed set of securities with made-up prices and made-up price history, for running the app
 * during development and demos without using any Alpha Vantage requests. None of this is real
 * market data.
 *
 * <p>Each security follows a yearly trend with realistic daily ups and downs. The ups and downs
 * come from fixed random seeds, so a date always has the same price, whichever day the app runs.
 * Stocks share the moves of one made-up market and bonds share the moves of one made-up interest
 * rate, so they rise and fall together the way real ones do.
 *
 * <p>Because the use cases depend on interfaces, this class can be swapped with a real data source
 * in the app's wiring without changing any interactor.
 */
public class DemoStockDataAccess
    implements StockLookupDataAccessInterface,
        DashboardStockDataAccessInterface,
        RebalanceStockDataAccessInterface,
        PerformanceStockDataAccessInterface {
  /** The daily moves start here. Prices before this date follow the trend alone. */
  private static final LocalDate FIRST_MOVE = LocalDate.of(2000, 1, 3);

  /** The date on which each security has the price listed in the constructor. */
  private static final LocalDate LISTED_ON = LocalDate.of(2026, 11, 20);

  private static final int TRADING_DAYS_PER_YEAR = 252;
  private static final long MARKET_SEED = 207;
  private static final long RATE_SEED = 2070;

  /** How much of its distance from the trend a price keeps each day, so it never drifts far. */
  private static final double PERSISTENCE = 0.988;

  private final Map<String, Security> securities = new HashMap<>();
  private final Map<String, Double> listedPrices = new HashMap<>();
  private final Map<String, Double> yearlyGrowth = new HashMap<>();

  /** How far each ticker is above or below its trend on each weekday, as a logarithm. */
  private final Map<String, double[]> distances = new HashMap<>();

  private final Map<String, Double> peRatios = new HashMap<>();
  private final Map<String, String> benchmarkNames = new HashMap<>();
  private final LocalDate today;

  /** Creates the demo data source, with today's date as the last day of history. */
  public DemoStockDataAccess() {
    this(LocalDate.now());
  }

  /**
   * Creates the demo data source with a fixed "today", so tests get the same history every time
   * they run.
   *
   * @param today the last day of history, whose price is the current price
   */
  public DemoStockDataAccess(LocalDate today) {
    this.today = today;
    final double[] market = dailyMoves(MARKET_SEED);
    final double[] rates = dailyMoves(RATE_SEED);
    // ticker, name, asset class, listed price, yearly growth
    add("AAPL", "Apple Inc.", AssetClass.STOCK, 190.00, 0.18);
    add("MSFT", "Microsoft Corp.", AssetClass.STOCK, 420.00, 0.15);
    add("GOOGL", "Alphabet Inc.", AssetClass.STOCK, 170.00, 0.12);
    add("SPY", "SPDR S&P 500 ETF", AssetClass.STOCK, 600.00, 0.11);
    add("BND", "Vanguard Total Bond Market ETF", AssetClass.BOND, 72.00, 0.03);
    add("TLT", "iShares 20+ Year Treasury Bond ETF", AssetClass.BOND, 92.00, -0.02);
    add("GLD", "SPDR Gold Shares", AssetClass.COMMODITY, 240.00, 0.20);
    add("CASH", "Cash Reserve", AssetClass.CASH, 1.00, 0.00);
    add("BIL", "SPDR Bloomberg 1-3 Month T-Bill ETF", AssetClass.CASH, 91.50, 0.04);
    // A Canadian index fund, used as a benchmark and lookup ticker.
    add("XIU", "iShares S&P/TSX 60 Index ETF", AssetClass.STOCK, 38.00, 0.08);

    // How much each one swings in a year because of the market, of interest rates, and by itself.
    addMoves("AAPL", market, 0.18, rates, 0.00, 0.18);
    addMoves("MSFT", market, 0.165, rates, 0.00, 0.14);
    addMoves("GOOGL", market, 0.17, rates, 0.00, 0.21);
    addMoves("SPY", market, 0.15, rates, 0.00, 0.00);
    addMoves("XIU", market, 0.11, rates, 0.00, 0.07);
    addMoves("BND", market, 0.005, rates, 0.05, 0.01);
    addMoves("TLT", market, 0.01, rates, 0.13, 0.03);
    addMoves("GLD", market, 0.02, rates, 0.05, 0.13);
    addMoves("BIL", market, 0.00, rates, 0.00, 0.002);

    peRatios.put("AAPL", 28.5);
    peRatios.put("MSFT", 34.2);
    peRatios.put("GOOGL", 23.8);
    peRatios.put("SPY", 25.4);
    peRatios.put("XIU", 17.6);

    benchmarkNames.put("SPY", "S&P 500");
    benchmarkNames.put("XIU", "S&P/TSX 60");
  }

  private void add(String ticker, String name, AssetClass assetClass, double price, double growth) {
    securities.put(ticker, new Security(ticker, name, assetClass));
    listedPrices.put(ticker, price);
    yearlyGrowth.put(ticker, growth);
  }

  /** Combines the shared moves with the ticker's own, and adds them up day by day. */
  private void addMoves(
      String ticker,
      double[] market,
      double marketSwing,
      double[] rates,
      double rateSwing,
      double ownSwing) {
    // A string's hash code is defined by Java, so it is the same on every computer.
    double[] own = dailyMoves(ticker.hashCode());
    double[] distance = new double[market.length];
    double oneDay = 1 / Math.sqrt(TRADING_DAYS_PER_YEAR);
    for (int day = 1; day < distance.length; day++) {
      double move = marketSwing * market[day] + rateSwing * rates[day] + ownSwing * own[day];
      distance[day] = distance[day - 1] * PERSISTENCE + move * oneDay;
    }
    distances.put(ticker, distance);
  }

  /** Returns one random move for every weekday needed, always the same for the same seed. */
  private double[] dailyMoves(long seed) {
    Random random = new Random(seed);
    LocalDate last = today.isAfter(LISTED_ON) ? today : LISTED_ON;
    double[] moves = new double[weekdayIndex(last) + 1];
    for (int day = 0; day < moves.length; day++) {
      moves[day] = random.nextGaussian();
    }
    return moves;
  }

  @Override
  public Result lookup(String ticker) throws StockDataException {
    String normalized = normalizeTicker(ticker);
    Security security = securities.get(normalized);
    if (security == null) {
      throw new StockDataException("Ticker not found: " + normalized + ".");
    }
    final double currentPrice = priceOn(normalized, today);
    PricePoint quote = new PricePoint(security, today, currentPrice);
    List<PricePoint> history = getPriceHistory(normalized, today.minusDays(140), today);
    List<PricePoint> yearHistory = getPriceHistory(normalized, today.minusYears(1), today);
    double low = currentPrice;
    double high = currentPrice;
    for (PricePoint point : yearHistory) {
      low = Math.min(low, point.getClose());
      high = Math.max(high, point.getClose());
    }
    String fundamentalsWarning =
        peRatios.containsKey(normalized) ? "" : "Fundamentals are unavailable.";
    StockMetrics metrics = new StockMetrics(peRatios.get(normalized), low, high);
    return new Result(new StockSnapshot(quote, history, metrics), "", fundamentalsWarning, true);
  }

  @Override
  public Security findSecurity(String ticker) {
    return securities.get(normalizeTicker(ticker));
  }

  @Override
  public double getCurrentPrice(String ticker) throws PriceUnavailableException {
    String normalized = normalizeTicker(ticker);
    if (!securities.containsKey(normalized)) {
      throw new PriceUnavailableException("No demo price for " + ticker + ".");
    }
    return priceOn(normalized, today);
  }

  @Override
  public List<PricePoint> getPriceHistory(String ticker, LocalDate startDate, LocalDate endDate) {
    List<PricePoint> history = new ArrayList<>();
    String normalized = normalizeTicker(ticker);
    Security security = securities.get(normalized);
    if (security == null || startDate == null || endDate == null || startDate.isAfter(endDate)) {
      return history;
    }
    for (LocalDate date : pointDates(startDate, endDate)) {
      history.add(new PricePoint(security, date, priceOn(normalized, date)));
    }
    return history;
  }

  @Override
  public Benchmark getBenchmarkSeries(
      String benchmarkSymbol, LocalDate startDate, LocalDate endDate) {
    if (startDate == null || endDate == null || startDate.isAfter(endDate)) {
      return null;
    }
    String normalized = normalizeBenchmark(benchmarkSymbol);
    String name = benchmarkNames.get(normalized);
    if (name == null) {
      return null;
    }
    List<PricePoint> series = new ArrayList<>();
    for (LocalDate date : pointDates(startDate, endDate)) {
      series.add(new PricePoint(date, priceOn(normalized, date)));
    }
    return new Benchmark(name, normalized, series);
  }

  /**
   * Returns the made-up price of a ticker on a date.
   *
   * @param ticker a demo ticker or benchmark symbol
   * @param date any date; a date after today gives today's price
   * @return the demo price on that date
   */
  public double priceOn(String ticker, LocalDate date) {
    String normalized = normalizeTicker(ticker);
    if (!securities.containsKey(normalized)) {
      throw new IllegalArgumentException("No demo data for " + ticker + ".");
    }
    LocalDate traded = lastWeekday(date.isAfter(today) ? today : date);
    double years = ChronoUnit.DAYS.between(LISTED_ON, traded) / 365.0;
    double distance = distanceOn(normalized, traded) - distanceOn(normalized, LISTED_ON);
    double price =
        listedPrices.get(normalized)
            * Math.pow(1 + yearlyGrowth.get(normalized), years)
            * Math.exp(distance);
    return Math.round(price * 100) / 100.0;
  }

  private double distanceOn(String ticker, LocalDate weekday) {
    double[] distance = distances.get(ticker);
    int day = weekdayIndex(weekday);
    return distance == null || day < 0 ? 0 : distance[day];
  }

  /** Returns how many weekdays a weekday is after the first move, or less than 0 if before it. */
  private static int weekdayIndex(LocalDate date) {
    LocalDate weekday = lastWeekday(date);
    int days = (int) ChronoUnit.DAYS.between(FIRST_MOVE, weekday);
    // The first move is on a Monday, so whole weeks have 5 weekdays each.
    return days < 0 ? -1 : days / 7 * 5 + days % 7;
  }

  /** Markets are closed at weekends, so Friday's close still applies. */
  private static LocalDate lastWeekday(LocalDate date) {
    return date.minusDays(Math.max(0, date.getDayOfWeek().getValue() - 5));
  }

  private static String normalizeTicker(String ticker) {
    String symbol = ticker == null ? "" : ticker.strip().toUpperCase(Locale.ROOT);
    if ("XIU.TO".equals(symbol) || "XIU.TRT".equals(symbol)) {
      return "XIU";
    }
    return symbol;
  }

  private static String normalizeBenchmark(String benchmarkSymbol) {
    String symbol = normalizeTicker(benchmarkSymbol);
    if ("S&P 500".equals(symbol)) {
      return "SPY";
    }
    if ("TSX".equals(symbol)) {
      return "XIU";
    }
    return symbol;
  }

  /** Every weekday from start to end, always including both ends. */
  private static List<LocalDate> pointDates(LocalDate startDate, LocalDate endDate) {
    List<LocalDate> dates = new ArrayList<>();
    for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
      boolean weekday = date.getDayOfWeek().getValue() <= 5;
      if (weekday || date.equals(startDate) || date.equals(endDate)) {
        dates.add(date);
      }
    }
    return dates;
  }
}
