package use_case.risk;

import entity.Portfolio;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

/** What a portfolio held on any date, and what it earned between two dates. */
final class TradeLedger {
  private static final double NOTHING = 1e-9;

  private final List<Transaction> trades = new ArrayList<>();

  /** For each ticker, the quantity owned from each trade date until the next. */
  private final Map<String, TreeMap<LocalDate, Double>> quantities = new LinkedHashMap<>();

  /** Creates a ledger of a portfolio's trades up to a date. */
  TradeLedger(Portfolio portfolio, LocalDate end) {
    for (Transaction trade : portfolio.getTransactions()) {
      if (!trade.getDate().isAfter(end)) {
        trades.add(trade);
      }
    }
    trades.sort(Comparator.comparing(Transaction::getDate));
    for (Transaction trade : trades) {
      double change = trade.getQuantity() * (trade.getType() == TransactionType.BUY ? 1 : -1);
      String ticker = trade.getSecurity().getTicker();
      quantities
          .computeIfAbsent(ticker, key -> new TreeMap<>())
          .merge(trade.getDate(), quantityOn(ticker, trade.getDate()) + change, (old, now) -> now);
    }
  }

  /** Returns the date of the first trade that was not cash, or null if there is none. */
  LocalDate firstInvestment() {
    return trades.stream()
        .filter(trade -> !trade.getSecurity().isCash())
        .map(Transaction::getDate)
        .findFirst()
        .orElse(null);
  }

  /** Returns every ticker except cash that was held or traded between two dates. */
  List<String> investedBetween(LocalDate start, LocalDate end) {
    List<String> tickers = new ArrayList<>();
    quantities.forEach(
        (ticker, changes) -> {
          boolean traded = !changes.subMap(start, true, end, true).isEmpty();
          if (!Security.isCashTicker(ticker) && (traded || holds(ticker, start))) {
            tickers.add(ticker);
          }
        });
    return tickers;
  }

  boolean holds(String ticker, LocalDate date) {
    return quantityOn(ticker, date) > NOTHING;
  }

  double quantityOn(String ticker, LocalDate date) {
    TreeMap<LocalDate, Double> changes = quantities.get(ticker);
    Map.Entry<LocalDate, Double> latest = changes == null ? null : changes.floorEntry(date);
    return latest == null ? 0 : latest.getValue();
  }

  /**
   * Returns what the portfolio earned from one date to a later one, as a fraction.
   *
   * <p>Money added or taken out in between must not look like a gain or a loss. So this first takes
   * the return of what was already held, valuing shares sold on the way at their sale price. It
   * then takes the return of the whole portfolio including shares bought on the way, which only
   * count from the price paid for them.
   *
   * @param closes the prices to use, which must cover every holding on both dates
   * @param ignored tickers to leave out entirely
   * @return the return, or NaN if nothing was invested
   */
  double returnBetween(
      LocalDate from,
      LocalDate to,
      Map<String, ? extends NavigableMap<LocalDate, Double>> closes,
      Set<String> ignored) {
    double heldBefore = 0;
    double heldAfter = 0;
    double kept = 0;
    double paid = 0;
    double boughtAfter = 0;
    for (String ticker : quantities.keySet()) {
      if (ignored.contains(ticker)) {
        continue;
      }
      final Flow bought = flow(ticker, TransactionType.BUY, from, to);
      final Flow sold = flow(ticker, TransactionType.SELL, from, to);
      double before = holds(ticker, from) ? quantityOn(ticker, from) : 0;
      // Shares already held are sold first; only a sale larger than that is from new shares.
      double soldOld = Math.min(sold.quantity, before);
      double priceAfter = holds(ticker, to) ? price(ticker, to, closes) : 0;
      double salePrice = sold.quantity > 0 ? sold.amount / sold.quantity : 0;

      double keptValue = (before - soldOld) * priceAfter;
      kept += keptValue;
      heldBefore += before == 0 ? 0 : before * price(ticker, from, closes);
      heldAfter += keptValue + soldOld * salePrice;
      double soldNew = sold.quantity - soldOld;
      paid += bought.amount;
      boughtAfter += (bought.quantity - soldNew) * priceAfter + soldNew * salePrice;
    }
    if (heldBefore <= NOTHING && paid <= NOTHING) {
      return Double.NaN;
    }
    double growth = heldBefore <= NOTHING ? 1 : heldAfter / heldBefore;
    if (paid > NOTHING) {
      growth *= (kept + boughtAfter) / (kept + paid);
    }
    return growth - 1;
  }

  private static double price(
      String ticker,
      LocalDate date,
      Map<String, ? extends NavigableMap<LocalDate, Double>> closes) {
    return Security.isCashTicker(ticker) ? Security.CASH_PRICE : closes.get(ticker).get(date);
  }

  /** Adds up one ticker's buys or sells after one date, up to and including another. */
  private Flow flow(String ticker, TransactionType type, LocalDate after, LocalDate upTo) {
    Flow flow = new Flow();
    for (Transaction trade : trades) {
      if (trade.getType() == type
          && trade.getSecurity().getTicker().equals(ticker)
          && trade.getDate().isAfter(after)
          && !trade.getDate().isAfter(upTo)) {
        flow.quantity += trade.getQuantity();
        flow.amount += trade.getQuantity() * trade.getPrice();
      }
    }
    return flow;
  }

  /** Shares that changed hands, and the money paid for them. */
  private static final class Flow {
    private double quantity;
    private double amount;
  }
}
