package use_case.trade_import;

import entity.Portfolio;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioQuoteCurrency;
import use_case.PortfolioRepository;
import use_case.dashboard.DashboardStockDataAccessInterface;
import use_case.dashboard.PriceUnavailableException;

/**
 * UC2 Portfolio Dashboard: imports many trades at once from a file, following the same rules as
 * adding them one at a time.
 *
 * <p>It happens in two steps. The preview reads the file and says which trades can be imported,
 * which are already in the portfolio, and what is wrong with the rest. Confirming then checks the
 * approved trades against the portfolio as it is now and saves them together, so a failure never
 * leaves half of them behind.
 *
 * <p>Trades are applied oldest first, whatever their order in the file, because a sell is only
 * allowed once the shares have been bought.
 */
public class TradeImportInteractor implements TradeImportInputBoundary {
  private static final double QUANTITY_EPSILON = 1e-9;
  private static final String LOAD_FAILED = "Could not load your portfolio. Please try again.";

  private final PortfolioRepository portfolioRepository;
  private final DashboardStockDataAccessInterface stockDataAccess;
  private final TradeFileDataAccessInterface tradeFiles;
  private final TradeImportOutputBoundary presenter;
  private final Clock clock;

  /**
   * Creates a new {@code TradeImportInteractor}.
   *
   * @param portfolioRepository where portfolios are loaded and saved
   * @param stockDataAccess where securities are looked up
   * @param tradeFiles reads the user's file
   * @param presenter receives the result
   * @param clock decides today's date
   */
  public TradeImportInteractor(
      PortfolioRepository portfolioRepository,
      DashboardStockDataAccessInterface stockDataAccess,
      TradeFileDataAccessInterface tradeFiles,
      TradeImportOutputBoundary presenter,
      Clock clock) {
    this.portfolioRepository = portfolioRepository;
    this.stockDataAccess = stockDataAccess;
    this.tradeFiles = tradeFiles;
    this.presenter = presenter;
    this.clock = clock;
  }

  @Override
  public void preview(TradeImportPreviewInputData inputData) {
    String username = clean(inputData.getUsername());
    if (username.isEmpty()) {
      presenter.prepareFailView("Please log in to import trades.");
      return;
    }
    List<TradeFileRow> rows;
    Portfolio portfolio;
    try {
      rows = tradeFiles.readTrades(inputData.getFile());
      portfolio = copyOf(portfolioRepository.findByOwner(username), username);
    } catch (TradeFileException e) {
      presenter.prepareFailView(e.getMessage());
      return;
    } catch (PortfolioDataAccessException e) {
      presenter.prepareFailView(LOAD_FAILED);
      return;
    }
    List<CheckedTrade> trades = apply(rows, portfolio, findSecurities(rows, portfolio));
    presenter.preparePreview(String.valueOf(inputData.getFile().getFileName()), trades);
  }

  @Override
  public void confirm(TradeImportConfirmInputData inputData) {
    String username = clean(inputData.getUsername());
    if (username.isEmpty()) {
      presenter.prepareFailView("Please log in to import trades.");
      return;
    }
    // Trades already in the portfolio are checked again too: they decide whether an identical one
    // in the same file is a repeat or a second real trade.
    List<CheckedTrade> preview = new ArrayList<>(inputData.getPreview());
    preview.removeIf(trade -> trade.getStatus() == CheckedTrade.Status.PROBLEM);
    int count =
        (int) preview.stream().filter(t -> t.getStatus() == CheckedTrade.Status.READY).count();
    if (count == 0) {
      presenter.prepareFailView("There are no trades to import.");
      return;
    }
    List<TradeFileRow> rows =
        preview.stream().map(CheckedTrade::getRow).collect(Collectors.toList());
    try {
      // Look tickers up first, so network calls do not hold the repository lock.
      final Map<String, Lookup> securities =
          findSecurities(rows, copyOf(portfolioRepository.findByOwner(username), username));
      // Every way of adding a trade shares this repository, so load, check and save as one step.
      synchronized (portfolioRepository) {
        Portfolio portfolio = copyOf(portfolioRepository.findByOwner(username), username);
        List<CheckedTrade> now = apply(rows, portfolio, securities);
        for (int i = 0; i < now.size(); i++) {
          if (now.get(i).getStatus() != preview.get(i).getStatus()) {
            presenter.prepareFailView(changed(now.get(i)));
            return;
          }
        }
        portfolioRepository.save(portfolio);
      }
    } catch (PortfolioDataAccessException e) {
      presenter.prepareFailView("Could not save these trades. Nothing was imported.");
      return;
    }
    presenter.prepareImported(count);
  }

  /** Explains that a trade can no longer be handled the way the preview said. */
  private static String changed(CheckedTrade trade) {
    String reason = trade.getReason().isEmpty() ? "" : " " + trade.getReason();
    return "Nothing was imported, because line "
        + trade.getRow().getLine()
        + " has changed since the preview."
        + reason
        + " Choose the file again.";
  }

  /** Adds every trade that fits to the portfolio, and reports on each in file order. */
  private List<CheckedTrade> apply(
      List<TradeFileRow> rows, Portfolio portfolio, Map<String, Lookup> securities) {
    final LocalDate today = LocalDate.now(clock);
    CheckedTrade[] results = new CheckedTrade[rows.size()];
    ParsedTrade[] parsed = new ParsedTrade[rows.size()];
    List<Integer> order = new ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      try {
        parsed[i] = ParsedTrade.parse(rows.get(i), today);
        order.add(i);
      } catch (IllegalArgumentException e) {
        results[i] = problem(rows.get(i), e.getMessage());
      }
    }
    order.sort(
        Comparator.comparing((Integer i) -> parsed[i].date)
            .thenComparingInt(i -> parsed[i].type == TransactionType.BUY ? 0 : 1));

    // Two identical trades in one file can both be real, so only as many as the portfolio already
    // has are treated as repeats.
    Map<String, Integer> alreadyThere = new HashMap<>();
    for (Transaction trade : portfolio.getTransactions()) {
      alreadyThere.merge(
          key(
              trade.getDate(),
              trade.getType(),
              trade.getSecurity().getTicker(),
              trade.getQuantity(),
              trade.getPrice()),
          1,
          Integer::sum);
    }
    for (int i : order) {
      TradeFileRow row = rows.get(i);
      ParsedTrade trade = parsed[i];
      Lookup lookup = securities.get(trade.ticker);
      String ticker = lookup.security == null ? trade.ticker : lookup.security.getTicker();
      String key = key(trade.date, trade.type, ticker, trade.quantity, trade.price);
      if (alreadyThere.merge(key, 0, Integer::sum) > 0) {
        alreadyThere.merge(key, -1, Integer::sum);
        results[i] =
            new CheckedTrade(
                row, CheckedTrade.Status.DUPLICATE, "This trade is already in your portfolio.");
        continue;
      }
      String failure =
          lookup.security == null ? lookup.failure : whyNot(trade, lookup.security, portfolio);
      if (failure != null) {
        results[i] = problem(row, failure);
        continue;
      }
      portfolio.addTransaction(
          new Transaction(
              UUID.randomUUID().toString(),
              classified(lookup.security, trade),
              trade.type,
              trade.quantity,
              trade.price,
              trade.date));
      results[i] = new CheckedTrade(row, CheckedTrade.Status.READY, "");
    }
    return List.of(results);
  }

  /** Returns why a trade cannot be added to the portfolio, or null if it can. */
  private static String whyNot(ParsedTrade trade, Security security, Portfolio portfolio) {
    String ticker = security.getTicker();
    if (trade.type == TransactionType.SELL) {
      double sellable = portfolio.getQuantitySellableOn(ticker, trade.date);
      if (trade.quantity <= sellable + QUANTITY_EPSILON) {
        return null;
      }
      String most = plain(sellable);
      return security.isCash()
          ? "You only had $" + most + " in cash to withdraw on that date."
          : "You only had " + most + " " + ticker + " to sell on that date.";
    }
    boolean mixed =
        PortfolioQuoteCurrency.mixesMarkets(
            Stream.concat(
                portfolio.getHoldings().stream().map(holding -> holding.getSecurity().getTicker()),
                Stream.of(ticker)));
    return mixed ? PortfolioQuoteCurrency.MIXED_MARKETS : null;
  }

  /** The file may say what a security is, e.g. a commodity fund the app would call a stock. */
  private static Security classified(Security security, ParsedTrade trade) {
    return trade.assetClass == null || trade.assetClass == security.getAssetClass()
        ? security
        : new Security(security.getTicker(), security.getName(), trade.assetClass);
  }

  /** Looks up each ticker once. Tickers already in the portfolio need no request at all. */
  private Map<String, Lookup> findSecurities(List<TradeFileRow> rows, Portfolio portfolio) {
    Map<String, Lookup> found = new HashMap<>();
    found.put(Security.CASH_TICKER, new Lookup(Security.cash(), null));
    for (Transaction trade : portfolio.getTransactions()) {
      found.put(trade.getSecurity().getTicker(), new Lookup(trade.getSecurity(), null));
    }
    LocalDate today = LocalDate.now(clock);
    for (TradeFileRow row : rows) {
      String ticker;
      try {
        ticker = ParsedTrade.parse(row, today).ticker;
      } catch (IllegalArgumentException e) {
        // The row is refused anyway, so its ticker is not worth a request.
        continue;
      }
      if (!found.containsKey(ticker)) {
        found.put(ticker, look(ticker));
      }
    }
    return found;
  }

  private Lookup look(String ticker) {
    try {
      Security security = stockDataAccess.findSecurity(ticker);
      return new Lookup(security, security == null ? "Unknown ticker: " + ticker + "." : null);
    } catch (PriceUnavailableException e) {
      return new Lookup(null, "Could not check " + ticker + " right now. " + e.getMessage());
    }
  }

  /** Copies a portfolio, so checking trades never changes one that other screens are using. */
  private static Portfolio copyOf(Portfolio original, String username) {
    if (original == null) {
      return new Portfolio(UUID.randomUUID().toString(), username, "My Portfolio");
    }
    Portfolio copy =
        new Portfolio(original.getId(), original.getOwnerUsername(), original.getName());
    original.getTransactions().forEach(copy::addTransaction);
    return copy;
  }

  private static CheckedTrade problem(TradeFileRow row, String reason) {
    return new CheckedTrade(row, CheckedTrade.Status.PROBLEM, reason);
  }

  private static String key(
      LocalDate date, TransactionType type, String ticker, double quantity, double price) {
    return date + "|" + type + "|" + ticker + "|" + quantity + "|" + price;
  }

  private static String plain(double quantity) {
    return BigDecimal.valueOf(quantity)
        .setScale(4, RoundingMode.DOWN)
        .stripTrailingZeros()
        .toPlainString();
  }

  private static String clean(String username) {
    return username == null ? "" : username.trim();
  }

  /** The security for a ticker, or why there is none. */
  private static final class Lookup {
    private final Security security;
    private final String failure;

    Lookup(Security security, String failure) {
      this.security = security;
      this.failure = failure;
    }
  }
}
