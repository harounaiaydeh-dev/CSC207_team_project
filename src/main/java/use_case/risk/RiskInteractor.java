package use_case.risk;

import entity.Benchmark;
import entity.Portfolio;
import entity.PricePoint;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.IntStream;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioQuoteCurrency;
import use_case.PortfolioRepository;
import use_case.performance.PerformanceStockDataAccessInterface;

/**
 * Measures how risky a portfolio has been: how much it swings, its worst drop, its return for the
 * risk taken, how it moves with the market, and which holdings move together.
 *
 * <p>Returns are time-weighted: the portfolio is valued on every date with prices, and money added
 * or taken out between two dates is not counted as a gain or a loss. Without that, a large deposit
 * would look like a very good day.
 *
 * <p>Prices may be daily for one security and weekly for another. Comparing a day's change with a
 * week's change would be meaningless, so if any series is weekly, all of them are read weekly.
 */
public class RiskInteractor implements RiskInputBoundary {
  static final int MAX_CORRELATED = 8;
  private static final int MIN_RETURNS = 10;
  private static final int FEW_RETURNS = 20;
  private static final double MAX_RISK_FREE_RATE = 0.25;
  private static final double DAYS_PER_YEAR = 365.25;

  /** Long enough for weekly prices around a holiday. */
  private static final int LONGEST_NORMAL_GAP_DAYS = 12;

  private final PortfolioRepository portfolioRepository;
  private final PerformanceStockDataAccessInterface stockDataAccess;
  private final RiskOutputBoundary presenter;

  /**
   * Creates a new {@code RiskInteractor}.
   *
   * @param portfolioRepository where portfolios are loaded from
   * @param stockDataAccess where past prices come from
   * @param presenter receives the result
   */
  public RiskInteractor(
      PortfolioRepository portfolioRepository,
      PerformanceStockDataAccessInterface stockDataAccess,
      RiskOutputBoundary presenter) {
    this.portfolioRepository = portfolioRepository;
    this.stockDataAccess = stockDataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(RiskInputData inputData) {
    try {
      presenter.prepareSuccessView(measure(inputData));
    } catch (CannotMeasureException e) {
      presenter.prepareFailView(e.getMessage());
    } catch (PortfolioDataAccessException e) {
      presenter.prepareFailView("Could not load your portfolio. Please try again.");
    }
  }

  private RiskOutputData measure(RiskInputData inputData) throws CannotMeasureException {
    double riskFreeRate = inputData.getRiskFreeRate();
    if (!(riskFreeRate >= 0 && riskFreeRate <= MAX_RISK_FREE_RATE)) {
      throw new CannotMeasureException("The risk-free rate must be between 0% and 25%.");
    }
    String username = inputData.getUsername() == null ? "" : inputData.getUsername().trim();
    if (username.isEmpty()) {
      throw new CannotMeasureException("Please log in to measure your risk.");
    }
    Portfolio portfolio = portfolioRepository.findByOwner(username);
    if (portfolio == null || portfolio.getTransactions().isEmpty()) {
      throw new CannotMeasureException("Add a trade on the Dashboard first.");
    }

    final LocalDate end = inputData.getEndDate();
    TradeLedger ledger = new TradeLedger(portfolio, end);
    LocalDate start = ledger.firstInvestment();
    if (start == null) {
      throw new CannotMeasureException("Cash alone has no market risk to measure.");
    }
    if (inputData.getStartDate() != null && inputData.getStartDate().isAfter(start)) {
      start = inputData.getStartDate();
    }
    List<String> tickers = ledger.investedBetween(start, end);
    if (tickers.isEmpty()) {
      throw new CannotMeasureException("You held no investments in this range.");
    }
    if (PortfolioQuoteCurrency.mixesMarkets(tickers.stream())) {
      throw new CannotMeasureException(PortfolioQuoteCurrency.MIXED_MARKETS);
    }

    // Load each series once, and leave out holdings that have no prices at all.
    List<String> warnings = new ArrayList<>();
    Map<String, TreeMap<LocalDate, Double>> closes = new LinkedHashMap<>();
    Set<String> withoutPrices = new HashSet<>();
    for (String ticker : tickers) {
      TreeMap<LocalDate, Double> series =
          byDate(stockDataAccess.getPriceHistory(ticker, start, end), start, end);
      if (series.isEmpty()) {
        withoutPrices.add(ticker);
      } else {
        closes.put(ticker, series);
      }
    }
    if (closes.isEmpty()) {
      throw new CannotMeasureException(
          "No price history is available for " + list(tickers) + " right now.");
    }
    if (!withoutPrices.isEmpty()) {
      warnings.add(
          "Left out "
              + list(new TreeSet<>(withoutPrices))
              + ", which had no price history available.");
    }
    Benchmark benchmark =
        stockDataAccess.getBenchmarkSeries(inputData.getBenchmarkSymbol(), start, end);
    TreeMap<LocalDate, Double> market =
        byDate(benchmark == null ? null : benchmark.getSeries(), start, end);
    if (market.size() < 2) {
      benchmark = null;
      warnings.add("Market index prices are unavailable, so there is nothing to compare with.");
    }

    boolean weekly =
        closes.values().stream().anyMatch(RiskInteractor::isWeekly)
            || benchmark != null && isWeekly(market);
    List<LocalDate> dates = valuationDates(ledger, closes, benchmark == null ? null : market);
    if (weekly) {
      dates = lastOfEachWeek(dates);
    }
    if (dates.size() - 1 < MIN_RETURNS) {
      throw new CannotMeasureException(
          String.format(
              Locale.CANADA,
              "Only %d price changes are available and at least %d are needed. Try a longer range,"
                  + " or come back when you have held your investments for longer.",
              Math.max(0, dates.size() - 1),
              MIN_RETURNS));
    }
    warnAboutCoverage(dates, start, end, warnings);
    warnAboutSplits(closes, warnings);

    double[] returns = new double[dates.size() - 1];
    double[] marketReturns = new double[returns.length];
    for (int i = 0; i < returns.length; i++) {
      LocalDate from = dates.get(i);
      LocalDate to = dates.get(i + 1);
      returns[i] = ledger.returnBetween(from, to, closes, withoutPrices);
      marketReturns[i] = benchmark == null ? 0 : market.get(to) / market.get(from) - 1;
    }
    int[] invested =
        IntStream.range(0, returns.length).filter(i -> !Double.isNaN(returns[i])).toArray();
    if (invested.length < MIN_RETURNS) {
      throw new CannotMeasureException(
          "You were not invested for long enough in this range. Try a longer one.");
    }

    double years = ChronoUnit.DAYS.between(dates.get(0), last(dates)) / DAYS_PER_YEAR;
    double periodsPerYear = returns.length / years;
    OptionalDouble beta =
        ReturnStatistics.beta(pick(returns, invested), pick(marketReturns, invested));
    return new RiskOutputData(
        dates,
        weekly,
        new RiskMetrics(dates, returns, riskFreeRate, periodsPerYear),
        benchmark == null ? "" : benchmark.getName(),
        benchmark == null
            ? null
            : new RiskMetrics(dates, marketReturns, riskFreeRate, periodsPerYear),
        beta,
        correlate(ledger, closes, end, weekly),
        warnings);
  }

  /**
   * Returns the dates on which every holding, and the market index if there is one, has a price.
   */
  private static List<LocalDate> valuationDates(
      TradeLedger ledger,
      Map<String, TreeMap<LocalDate, Double>> closes,
      TreeMap<LocalDate, Double> market) {
    TreeSet<LocalDate> candidates = new TreeSet<>();
    if (market == null) {
      closes.values().forEach(series -> candidates.addAll(series.keySet()));
    } else {
      candidates.addAll(market.keySet());
    }
    candidates.removeIf(
        date ->
            closes.entrySet().stream()
                .anyMatch(
                    entry ->
                        ledger.holds(entry.getKey(), date) && !entry.getValue().containsKey(date)));
    return new ArrayList<>(candidates);
  }

  /** Compares the largest current holdings with each other, using only their prices. */
  private static CorrelationMatrix correlate(
      TradeLedger ledger,
      Map<String, TreeMap<LocalDate, Double>> closes,
      LocalDate end,
      boolean weekly) {
    List<String> held = new ArrayList<>();
    for (String ticker : closes.keySet()) {
      if (ledger.holds(ticker, end)) {
        held.add(ticker);
      }
    }
    held.sort(
        Comparator.comparingDouble(
            (String ticker) ->
                -ledger.quantityOn(ticker, end) * closes.get(ticker).lastEntry().getValue()));
    List<String> largest = held.subList(0, Math.min(MAX_CORRELATED, held.size()));

    int size = largest.size();
    OptionalDouble[][] values = new OptionalDouble[size][size];
    for (int row = 0; row < size; row++) {
      values[row][row] = OptionalDouble.of(1);
      for (int column = 0; column < row; column++) {
        OptionalDouble value =
            correlation(closes.get(largest.get(row)), closes.get(largest.get(column)), weekly);
        values[row][column] = value;
        values[column][row] = value;
      }
    }
    return new CorrelationMatrix(largest, values);
  }

  private static OptionalDouble correlation(
      TreeMap<LocalDate, Double> first, TreeMap<LocalDate, Double> second, boolean weekly) {
    List<LocalDate> dates = new ArrayList<>(first.keySet());
    dates.retainAll(second.keySet());
    if (weekly) {
      dates = lastOfEachWeek(dates);
    }
    return dates.size() - 1 < MIN_RETURNS
        ? OptionalDouble.empty()
        : ReturnStatistics.correlation(changes(first, dates), changes(second, dates));
  }

  private static double[] changes(TreeMap<LocalDate, Double> series, List<LocalDate> dates) {
    double[] changes = new double[dates.size() - 1];
    for (int i = 0; i < changes.length; i++) {
      changes[i] = series.get(dates.get(i + 1)) / series.get(dates.get(i)) - 1;
    }
    return changes;
  }

  private static TreeMap<LocalDate, Double> byDate(
      List<PricePoint> points, LocalDate start, LocalDate end) {
    TreeMap<LocalDate, Double> series = new TreeMap<>();
    if (points != null) {
      for (PricePoint point : points) {
        if (!point.getDate().isBefore(start) && !point.getDate().isAfter(end)) {
          series.put(point.getDate(), point.getClose());
        }
      }
    }
    return series;
  }

  /** Whether the usual gap between prices is most of a week, rather than a day or a weekend. */
  private static boolean isWeekly(TreeMap<LocalDate, Double> series) {
    List<LocalDate> dates = new ArrayList<>(series.keySet());
    List<Long> gaps = new ArrayList<>();
    for (int i = 1; i < dates.size(); i++) {
      gaps.add(ChronoUnit.DAYS.between(dates.get(i - 1), dates.get(i)));
    }
    gaps.sort(null);
    return !gaps.isEmpty() && gaps.get(gaps.size() / 2) >= 5;
  }

  private static List<LocalDate> lastOfEachWeek(List<LocalDate> dates) {
    TreeMap<Integer, LocalDate> weeks = new TreeMap<>();
    for (LocalDate date : dates) {
      int week =
          date.get(IsoFields.WEEK_BASED_YEAR) * 100 + date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
      weeks.put(week, date);
    }
    return new ArrayList<>(weeks.values());
  }

  private static void warnAboutCoverage(
      List<LocalDate> dates, LocalDate start, LocalDate end, List<String> warnings) {
    boolean gap =
        ChronoUnit.DAYS.between(start, dates.get(0)) > LONGEST_NORMAL_GAP_DAYS
            || ChronoUnit.DAYS.between(last(dates), end) > LONGEST_NORMAL_GAP_DAYS;
    for (int i = 1; i < dates.size(); i++) {
      gap |= ChronoUnit.DAYS.between(dates.get(i - 1), dates.get(i)) > LONGEST_NORMAL_GAP_DAYS;
    }
    if (gap) {
      warnings.add("Some prices in this range are missing, so parts of it were not measured.");
    }
    if (dates.size() - 1 < FEW_RETURNS) {
      warnings.add(
          "Based on only "
              + (dates.size() - 1)
              + " price changes, so treat this as a rough guide.");
    }
  }

  /** Prices are not adjusted for splits, so a split looks like a crash or a jump. */
  private static void warnAboutSplits(
      Map<String, TreeMap<LocalDate, Double>> closes, List<String> warnings) {
    closes.forEach(
        (ticker, series) -> {
          double previous = series.firstEntry().getValue();
          for (Map.Entry<LocalDate, Double> close : series.entrySet()) {
            double change = close.getValue() / previous - 1;
            if (change < -0.4 || change > 0.8) {
              warnings.add(
                  String.format(
                      Locale.CANADA,
                      "%s changed by %+.0f%% by %s. If that was a stock split, these numbers are"
                          + " wrong, because prices are not adjusted for splits.",
                      ticker,
                      change * 100,
                      close.getKey()));
              return;
            }
            previous = close.getValue();
          }
        });
  }

  private static double[] pick(double[] values, int[] positions) {
    return Arrays.stream(positions).mapToDouble(i -> values[i]).toArray();
  }

  private static LocalDate last(List<LocalDate> dates) {
    return dates.get(dates.size() - 1);
  }

  private static String list(Collection<String> tickers) {
    return String.join(", ", tickers);
  }

  /** Stops the measurement with a message for the user. */
  private static final class CannotMeasureException extends Exception {
    CannotMeasureException(String message) {
      super(message);
    }
  }
}
