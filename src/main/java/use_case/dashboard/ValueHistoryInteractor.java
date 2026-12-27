package use_case.dashboard;

import entity.Holding;
import entity.Portfolio;
import entity.PricePoint;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioQuoteCurrency;
import use_case.PortfolioRepository;

/**
 * UC2 Portfolio Dashboard: works out what the user's portfolio was worth on each day of a date
 * range, next to what they had paid for it.
 *
 * <p>The holdings on each day come from replaying the trades up to that day, and are priced at the
 * last close on or before it. A security with no close yet is priced at its last trade, the same
 * fallback the rest of the dashboard uses.
 */
public class ValueHistoryInteractor implements ValueHistoryInputBoundary {
  /** Looks back a little before the range, so a range starting on a weekend still has a price. */
  private static final int LOOKBACK_DAYS = 7;

  private final PortfolioRepository portfolioRepository;
  private final ValueHistoryDataAccessInterface stockDataAccess;
  private final ValueHistoryOutputBoundary presenter;

  /** Creates a new {@code ValueHistoryInteractor}. */
  public ValueHistoryInteractor(
      PortfolioRepository portfolioRepository,
      ValueHistoryDataAccessInterface stockDataAccess,
      ValueHistoryOutputBoundary presenter) {
    this.portfolioRepository = portfolioRepository;
    this.stockDataAccess = stockDataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(ValueHistoryInputData inputData) {
    String username = inputData.getUsername() == null ? "" : inputData.getUsername().trim();
    if (username.isEmpty()) {
      presenter.prepareFailView("Please log in to see your portfolio's value over time.");
      return;
    }
    Portfolio portfolio;
    try {
      portfolio = portfolioRepository.findByOwner(username);
    } catch (PortfolioDataAccessException e) {
      presenter.prepareFailView("Could not load your portfolio's value over time.");
      return;
    }

    // The chart starts at the first trade: before that there is nothing to value.
    final LocalDate end = inputData.getEndDate();
    List<Transaction> trades = tradesUpTo(portfolio, end);
    if (trades.isEmpty()) {
      presenter.prepareSuccessView(new ValueHistoryOutputData(List.of(), List.of(), List.of()));
      return;
    }
    LocalDate start = inputData.getStartDate();
    LocalDate firstTrade = trades.get(0).getDate();
    if (start == null || start.isBefore(firstTrade)) {
      start = firstTrade;
    }

    Set<String> tickers = tickersHeldDuring(portfolio, trades, start);
    if (PortfolioQuoteCurrency.mixesMarkets(tickers.stream())) {
      presenter.prepareFailView(PortfolioQuoteCurrency.MIXED_MARKETS);
      return;
    }

    Map<String, TreeMap<LocalDate, Double>> closes = new HashMap<>();
    List<String> withoutHistory = new ArrayList<>();
    for (String ticker : tickers) {
      if (Security.isCashTicker(ticker)) {
        continue;
      }
      TreeMap<LocalDate, Double> history = loadCloses(ticker, start, end);
      closes.put(ticker, history);
      if (history.isEmpty()) {
        withoutHistory.add(ticker);
      }
    }
    presenter.prepareSuccessView(
        new ValueHistoryOutputData(
            valueEachDay(trades, closes, start, end), summarize(trades, start), withoutHistory));
  }

  /** Returns the trades up to a date, oldest first, with buys before sells on the same day. */
  private static List<Transaction> tradesUpTo(Portfolio portfolio, LocalDate end) {
    List<Transaction> trades = new ArrayList<>();
    if (portfolio != null) {
      for (Transaction trade : portfolio.getTransactions()) {
        if (!trade.getDate().isAfter(end)) {
          trades.add(trade);
        }
      }
    }
    trades.sort(
        Comparator.comparing(Transaction::getDate)
            .thenComparingInt(trade -> trade.getType() == TransactionType.BUY ? 0 : 1));
    return trades;
  }

  /** Returns everything already held at the start of the range or traded during it. */
  private static Set<String> tickersHeldDuring(
      Portfolio portfolio, List<Transaction> trades, LocalDate start) {
    Set<String> tickers = new LinkedHashSet<>();
    for (Transaction trade : trades) {
      String ticker = trade.getSecurity().getTicker();
      if (!trade.getDate().isBefore(start) || portfolio.getQuantityOwnedOn(ticker, start) > 0) {
        tickers.add(ticker);
      }
    }
    return tickers;
  }

  private TreeMap<LocalDate, Double> loadCloses(String ticker, LocalDate start, LocalDate end) {
    TreeMap<LocalDate, Double> closes = new TreeMap<>();
    List<PricePoint> history =
        stockDataAccess.getPriceHistory(ticker, start.minusDays(LOOKBACK_DAYS), end);
    if (history != null) {
      for (PricePoint point : history) {
        closes.put(point.getDate(), point.getClose());
      }
    }
    return closes;
  }

  /** Values the portfolio on every day in the range that has a price or a trade. */
  private static List<ValueHistoryOutputData.Point> valueEachDay(
      List<Transaction> trades,
      Map<String, TreeMap<LocalDate, Double>> closes,
      LocalDate start,
      LocalDate end) {
    TreeSet<LocalDate> days = new TreeSet<>(List.of(start, end));
    for (TreeMap<LocalDate, Double> history : closes.values()) {
      days.addAll(history.subMap(start, true, end, true).keySet());
    }
    for (Transaction trade : trades) {
      if (!trade.getDate().isBefore(start)) {
        days.add(trade.getDate());
        // Valuing the day before too shows a trade as a jump on its date, not as a slow climb.
        LocalDate dayBefore = trade.getDate().minusDays(1);
        if (!dayBefore.isBefore(start)) {
          days.add(dayBefore);
        }
      }
    }

    List<ValueHistoryOutputData.Point> points = new ArrayList<>();
    Portfolio replayed = new Portfolio("value-history", "", "");
    Map<String, Double> lastTradePrices = new HashMap<>();
    int next = 0;
    for (LocalDate day : days) {
      while (next < trades.size() && !trades.get(next).getDate().isAfter(day)) {
        Transaction trade = trades.get(next++);
        replayed.addTransaction(trade);
        lastTradePrices.put(trade.getSecurity().getTicker(), trade.getPrice());
      }
      double value = 0;
      double cost = 0;
      for (Holding holding : replayed.getHoldings()) {
        String ticker = holding.getSecurity().getTicker();
        TreeMap<LocalDate, Double> history = closes.get(ticker);
        Map.Entry<LocalDate, Double> close = history == null ? null : history.floorEntry(day);
        double price = close == null ? lastTradePrices.get(ticker) : close.getValue();
        value += holding.getMarketValue(price);
        cost += holding.getQuantity() * holding.getAverageCost();
      }
      points.add(new ValueHistoryOutputData.Point(day, value, cost));
    }
    return points;
  }

  private static List<TransactionSummary> summarize(List<Transaction> trades, LocalDate start) {
    List<TransactionSummary> summaries = new ArrayList<>();
    for (Transaction trade : trades) {
      if (!trade.getDate().isBefore(start)) {
        summaries.add(
            new TransactionSummary(
                trade.getId(),
                trade.getDate(),
                trade.getType().name(),
                trade.getSecurity().getTicker(),
                trade.getQuantity(),
                trade.getPrice()));
      }
    }
    return summaries;
  }
}
