package use_case.trade_import;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static use_case.trade_import.CheckedTrade.Status.DUPLICATE;
import static use_case.trade_import.CheckedTrade.Status.PROBLEM;
import static use_case.trade_import.CheckedTrade.Status.READY;

import data_access.InMemoryPortfolioRepository;
import entity.AssetClass;
import entity.Portfolio;
import entity.Security;
import entity.Transaction;
import entity.TransactionType;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioRepository;
import use_case.dashboard.DashboardStockDataAccessInterface;
import use_case.dashboard.PriceUnavailableException;

class TradeImportInteractorTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-06-30T12:00:00Z"), ZoneOffset.UTC);
  private static final Security AAPL = new Security("AAPL", "Apple Inc.", AssetClass.STOCK);

  private PortfolioRepository portfolios = new InMemoryPortfolioRepository();
  private final Stocks stocks = new Stocks();
  private final Recorder result = new Recorder();
  private final List<TradeFileRow> rows = new ArrayList<>();

  @Test
  void previewSavesNothing() {
    row("2026-01-20", "BUY", "AAPL", "10", "150");

    preview();

    assertEquals(List.of(READY), statuses());
    assertEquals("trades.csv", result.fileName);
    assertNull(portfolios.findByOwner("haroun"));
  }

  @Test
  void previewLeavesAnExistingPortfolioUnchanged() {
    own("2026-01-05", TransactionType.BUY, 5, 100);
    row("2026-01-20", "BUY", "AAPL", "10", "150");

    preview();

    assertEquals(5, portfolios.findByOwner("haroun").getQuantityOwned("AAPL"));
  }

  @Test
  void confirmingSavesEveryReadyTrade() {
    row("2026-01-10", "DEPOSIT", "", "$5,000", "");
    row("2026-01-20", "Buy", "aapl", "10", "$150.25");
    row("2026/2/3", "Sold", "AAPL", "4", "160");
    row("2026-02-04", "WITHDRAWAL", "CASH", "1000", "1.00");

    preview();
    assertEquals(List.of(READY, READY, READY, READY), statuses());
    confirm();

    assertEquals(4, result.imported);
    Portfolio saved = portfolios.findByOwner("haroun");
    assertEquals(6, saved.getQuantityOwned("AAPL"));
    assertEquals(4000, saved.getQuantityOwned("CASH"));
    assertEquals(150.25, saved.getTransactions().get(1).getPrice());
    assertEquals(LocalDate.of(2026, 2, 3), saved.getTransactions().get(2).getDate());
  }

  @Test
  void newestFirstFilesWork() {
    row("2026-02-03", "SELL", "AAPL", "10", "160");
    row("2026-02-03", "BUY", "AAPL", "4", "155");
    row("2026-01-20", "BUY", "AAPL", "6", "150");

    preview();

    assertEquals(List.of(READY, READY, READY), statuses());
    assertEquals(List.of(1, 2, 3), lines(), "still listed in the order of the file");
  }

  @Test
  void importingTheSameFileTwiceAddsNothing() {
    row("2026-01-20", "BUY", "AAPL", "10", "150");
    row("2026-02-03", "SELL", "AAPL", "4", "160");
    preview();
    confirm();

    preview();
    assertEquals(List.of(DUPLICATE, DUPLICATE), statuses());
    confirm();

    assertEquals("There are no trades to import.", result.error);
    assertEquals(2, portfolios.findByOwner("haroun").getTransactions().size());
  }

  @Test
  void twoIdenticalTradesInOneFileAreBothReal() {
    own("2026-01-20", TransactionType.BUY, 10, 150);
    row("2026-01-20", "BUY", "AAPL", "10", "150");
    row("2026-01-20", "BUY", "AAPL", "10.0", "150.00");

    preview();
    assertEquals(List.of(DUPLICATE, READY), statuses());
    confirm();

    assertEquals(1, result.imported);
    assertEquals(20, portfolios.findByOwner("haroun").getQuantityOwned("AAPL"));
  }

  @Test
  void unreadableValuesAreExplained() {
    assertProblem("The date is missing.", "", "BUY", "AAPL", "1", "2");
    assertProblem("Date must look like", "03/04/2026", "BUY", "AAPL", "1", "2");
    assertProblem("Date must look like", "2026-02-30", "BUY", "AAPL", "1", "2");
    assertProblem("can't be in the future", "2026-07-01", "BUY", "AAPL", "1", "2");
    assertProblem("The type is missing.", "2026-01-20", "", "AAPL", "1", "2");
    assertProblem("not \"Dividend\"", "2026-01-20", "Dividend", "AAPL", "1", "2");
    assertProblem("The ticker is missing.", "2026-01-20", "BUY", "", "1", "2");
    assertProblem("Quantity is missing.", "2026-01-20", "BUY", "AAPL", "", "2");
    assertProblem("Quantity must be a number", "2026-01-20", "BUY", "AAPL", "1e3", "2");
    assertProblem("Quantity must be a number", "2026-01-20", "BUY", "AAPL", "1,2", "2");
    assertProblem("Quantity must be greater", "2026-01-20", "SELL", "AAPL", "-5", "2");
    assertProblem("Price must be greater", "2026-01-20", "BUY", "AAPL", "1", "0");
    assertProblem("Leave the ticker blank", "2026-01-20", "DEPOSIT", "AAPL", "1", "");
    assertProblem("leave Price blank", "2026-01-20", "DEPOSIT", "", "1", "500");
    assertProblem("Unknown ticker: ZZZZ.", "2026-01-20", "BUY", "ZZZZ", "1", "2");
  }

  @Test
  void aBadRowDoesNotStopTheOthers() {
    row("2026-01-20", "BUY", "AAPL", "10", "150");
    row("2026-01-21", "DIVIDEND", "AAPL", "3", "1");
    row("2026-01-22", "SELL", "AAPL", "2", "160");

    preview();
    assertEquals(List.of(READY, PROBLEM, READY), statuses());
    confirm();

    assertEquals(2, result.imported);
    assertEquals(8, portfolios.findByOwner("haroun").getQuantityOwned("AAPL"));
  }

  @Test
  void sellingMoreThanWasOwnedThenIsRefused() {
    row("2026-01-20", "SELL", "AAPL", "4", "160");
    row("2026-02-20", "BUY", "AAPL", "10", "150");
    row("2026-03-20", "WITHDRAW", "", "50", "");

    preview();

    assertEquals(List.of(PROBLEM, READY, PROBLEM), statuses());
    assertEquals("You only had 0 AAPL to sell on that date.", result.trades.get(0).getReason());
    assertTrue(result.trades.get(2).getReason().contains("$0 in cash"));
  }

  @Test
  void anOldSellMayNotTakeSharesALaterOneUsed() {
    own("2026-01-05", TransactionType.BUY, 10, 100);
    own("2026-03-05", TransactionType.SELL, 8, 120);
    row("2026-02-01", "SELL", "AAPL", "5", "110");

    preview();

    assertEquals("You only had 2 AAPL to sell on that date.", result.trades.get(0).getReason());
  }

  @Test
  void assetClassInTheFileIsUsed() {
    rows.add(new TradeFileRow(1, "2026-01-20", "BUY", "GLD", "1", "2", "Commodity"));
    rows.add(new TradeFileRow(2, "2026-01-20", "BUY", "GLD", "1", "2", "gold"));

    preview();
    assertEquals(List.of(READY, PROBLEM), statuses());
    confirm();

    assertEquals(
        AssetClass.COMMODITY,
        portfolios.findByOwner("haroun").getHoldings().get(0).getSecurity().getAssetClass());
  }

  @Test
  void eachNewTickerIsLookedUpOnceAndOwnedOnesNever() {
    own("2026-01-05", TransactionType.BUY, 10, 100);
    row("2026-01-20", "BUY", "AAPL", "1", "150");
    row("2026-01-20", "BUY", "MSFT", "1", "300");
    row("2026-01-21", "BUY", "MSFT", "1", "300");
    row("2026-01-21", "BUY", "BADROW", "x", "300");

    preview();

    assertEquals(List.of("MSFT"), stocks.requests);
  }

  @Test
  void tickersThatCannotBeCheckedAreExplained() {
    stocks.failure = "The daily limit was reached.";
    row("2026-01-20", "BUY", "MSFT", "1", "300");
    row("2026-01-20", "DEPOSIT", "", "100", "");

    preview();

    assertEquals(List.of(PROBLEM, READY), statuses());
    assertEquals(
        "Could not check MSFT right now. The daily limit was reached.",
        result.trades.get(0).getReason());
  }

  @Test
  void canadianAndAmericanStocksAreNotMixed() {
    row("2026-01-20", "BUY", "AAPL", "1", "150");
    row("2026-01-21", "BUY", "SHOP.TRT", "1", "100");

    preview();

    assertEquals(List.of(READY, PROBLEM), statuses());
  }

  @Test
  void nothingIsImportedIfThePortfolioChangedSinceThePreview() {
    own("2026-01-05", TransactionType.BUY, 10, 100);
    row("2026-01-20", "BUY", "MSFT", "1", "300");
    row("2026-02-01", "SELL", "AAPL", "10", "110");
    preview();
    assertEquals(List.of(READY, READY), statuses());

    own("2026-01-25", TransactionType.SELL, 5, 105);
    confirm();

    assertTrue(result.error.startsWith("Nothing was imported, because line 2"), result.error);
    assertEquals(2, portfolios.findByOwner("haroun").getTransactions().size());
  }

  @Test
  void storageAndFileFailuresAreReported() {
    row("2026-01-20", "BUY", "AAPL", "1", "150");
    preview();
    portfolios =
        new InMemoryPortfolioRepository() {
          @Override
          public void save(Portfolio portfolio) {
            throw new PortfolioDataAccessException("full");
          }
        };
    confirm();
    assertEquals("Could not save these trades. Nothing was imported.", result.error);

    portfolios =
        new InMemoryPortfolioRepository() {
          @Override
          public Portfolio findByOwner(String username) {
            throw new PortfolioDataAccessException("broken");
          }
        };
    preview();
    assertEquals("Could not load your portfolio. Please try again.", result.error);

    interactor(
            file -> {
              throw new TradeFileException("Not a table.");
            })
        .preview(new TradeImportPreviewInputData("haroun", Path.of("trades.csv")));
    assertEquals("Not a table.", result.error);
  }

  @Test
  void loggedOutUserIsAskedToLogIn() {
    interactor(file -> rows).preview(new TradeImportPreviewInputData(" ", Path.of("trades.csv")));
    assertEquals("Please log in to import trades.", result.error);
    interactor(file -> rows).confirm(new TradeImportConfirmInputData(null, List.of()));
    assertEquals("Please log in to import trades.", result.error);
  }

  private void assertProblem(String reason, String... values) {
    rows.clear();
    row(values[0], values[1], values[2], values[3], values[4]);
    preview();
    assertEquals(List.of(PROBLEM), statuses());
    String shown = result.trades.get(0).getReason();
    assertTrue(shown.contains(reason), shown);
  }

  private void row(String date, String type, String ticker, String quantity, String price) {
    rows.add(new TradeFileRow(rows.size() + 1, date, type, ticker, quantity, price, ""));
  }

  private void own(String date, TransactionType type, double quantity, double price) {
    Portfolio portfolio = portfolios.findByOwner("haroun");
    if (portfolio == null) {
      portfolio = new Portfolio("p1", "haroun", "My Portfolio");
    }
    String id = "t" + portfolio.getTransactions().size();
    portfolio.addTransaction(
        new Transaction(id, AAPL, type, quantity, price, LocalDate.parse(date)));
    portfolios.save(portfolio);
  }

  private void preview() {
    interactor(file -> List.copyOf(rows))
        .preview(new TradeImportPreviewInputData("haroun", Path.of("folder", "trades.csv")));
  }

  private void confirm() {
    interactor(file -> List.of()).confirm(new TradeImportConfirmInputData("haroun", result.trades));
  }

  private TradeImportInteractor interactor(TradeFileDataAccessInterface files) {
    return new TradeImportInteractor(portfolios, stocks, files, result, CLOCK);
  }

  private List<CheckedTrade.Status> statuses() {
    return result.trades.stream().map(CheckedTrade::getStatus).collect(Collectors.toList());
  }

  private List<Integer> lines() {
    return result.trades.stream().map(t -> t.getRow().getLine()).collect(Collectors.toList());
  }

  private static final class Stocks implements DashboardStockDataAccessInterface {
    private final List<String> requests = new ArrayList<>();
    private String failure;

    @Override
    public Security findSecurity(String ticker) throws PriceUnavailableException {
      requests.add(ticker);
      if (failure != null) {
        throw new PriceUnavailableException(failure);
      }
      return ticker.equals("ZZZZ") ? null : new Security(ticker, ticker, AssetClass.STOCK);
    }

    @Override
    public double getCurrentPrice(String ticker) {
      return 1;
    }
  }

  private static final class Recorder implements TradeImportOutputBoundary {
    private String fileName;
    private List<CheckedTrade> trades = List.of();
    private int imported;
    private String error;

    @Override
    public void preparePreview(String fileName, List<CheckedTrade> trades) {
      this.fileName = fileName;
      this.trades = trades;
    }

    @Override
    public void prepareImported(int count) {
      imported = count;
    }

    @Override
    public void prepareFailView(String errorMessage) {
      error = errorMessage;
    }
  }
}
