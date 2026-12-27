package use_case.dashboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data_access.InMemoryPortfolioRepository;
import entity.AssetClass;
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
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import use_case.PortfolioDataAccessException;
import use_case.PortfolioRepository;

class ValueHistoryInteractorTest {
  private static final Security AAPL = new Security("AAPL", "Apple Inc.", AssetClass.STOCK);
  private static final Security SHOP = new Security("SHOP.TRT", "Shopify Inc.", AssetClass.STOCK);
  private static final LocalDate END = LocalDate.of(2026, 3, 31);

  private final InMemoryPortfolioRepository portfolios = new InMemoryPortfolioRepository();
  private final Portfolio portfolio = new Portfolio("p1", "haroun", "My Portfolio");
  private final Map<String, List<PricePoint>> prices = new HashMap<>();
  private final List<String> requests = new ArrayList<>();
  private final RecordingPresenter presenter = new RecordingPresenter();

  @Test
  void valuesHoldingsAtTheLastCloseOnOrBeforeEachDay() {
    trade(AAPL, TransactionType.BUY, 10, 100, day(2));
    prices.put("AAPL", List.of(new PricePoint(day(2), 101), new PricePoint(day(5), 120)));

    run("haroun", null, day(9));

    assertEquals(List.of(day(2), day(5), day(9)), dates());
    assertEquals(List.of(1010.0, 1200.0, 1200.0), values());
    assertEquals(List.of(1000.0, 1000.0, 1000.0), costs());
  }

  @Test
  void buyingMoreRaisesValueAndCostOnItsOwnDate() {
    trade(AAPL, TransactionType.BUY, 10, 100, day(2));
    trade(AAPL, TransactionType.BUY, 10, 110, day(9));
    prices.put("AAPL", List.of(new PricePoint(day(2), 100), new PricePoint(day(9), 110)));

    run("haroun", null, day(9));

    assertEquals(List.of(day(2), day(8), day(9)), dates());
    assertEquals(List.of(1000.0, 1000.0, 2200.0), values());
    assertEquals(List.of(1000.0, 1000.0, 2100.0), costs());
  }

  @Test
  void rangeStartingAfterTheFirstTradeIncludesWhatWasAlreadyHeld() {
    trade(AAPL, TransactionType.BUY, 10, 100, day(2));
    trade(Security.cash(), TransactionType.BUY, 50, 1, day(12));
    prices.put("AAPL", List.of(new PricePoint(day(8), 105), new PricePoint(day(15), 90)));

    run("haroun", day(10), day(20));

    assertEquals(List.of(day(10), day(11), day(12), day(15), day(20)), dates());
    assertEquals(List.of(1050.0, 1050.0, 1100.0, 950.0, 950.0), values());
    assertEquals(1, presenter.output.getTrades().size(), "only trades inside the range are marked");
  }

  @Test
  void securityWithoutPastPricesUsesItsTradePriceAndIsReported() {
    trade(AAPL, TransactionType.BUY, 4, 25, day(2));

    run("haroun", null, day(5));

    assertEquals(List.of(100.0, 100.0), values());
    assertEquals(List.of("AAPL"), presenter.output.getTickersWithoutHistory());
  }

  @Test
  void cashNeedsNoPriceRequest() {
    trade(Security.cash(), TransactionType.BUY, 500, 1, day(2));

    run("haroun", null, day(5));

    assertEquals(List.of(500.0, 500.0), values());
    assertTrue(requests.isEmpty());
    assertTrue(presenter.output.getTickersWithoutHistory().isEmpty());
  }

  @Test
  void securitySoldBeforeTheRangeIsNotRequested() {
    trade(AAPL, TransactionType.BUY, 10, 100, day(2));
    trade(AAPL, TransactionType.SELL, 10, 110, day(4));
    trade(Security.cash(), TransactionType.BUY, 500, 1, day(4));

    run("haroun", day(10), day(20));

    assertTrue(requests.isEmpty());
    assertEquals(List.of(500.0, 500.0), values());
  }

  @Test
  void sellingEverythingBringsTheValueToZero() {
    trade(AAPL, TransactionType.BUY, 10, 100, day(2));
    trade(AAPL, TransactionType.BUY, 5, 100, day(4));
    trade(AAPL, TransactionType.SELL, 15, 100, day(4));

    run("haroun", null, day(5));

    assertEquals(0.0, values().get(values().size() - 1));
    assertNull(presenter.error);
  }

  @Test
  void portfolioWithNoTradesHasNoPoints() {
    run("nobody", null, END);

    assertTrue(presenter.output.getPoints().isEmpty());
  }

  @Test
  void mixedMarketsAreNotAddedTogether() {
    trade(AAPL, TransactionType.BUY, 1, 100, day(2));
    trade(SHOP, TransactionType.BUY, 1, 100, day(2));

    run("haroun", null, day(5));

    assertNull(presenter.output);
    assertTrue(!presenter.error.isEmpty());
  }

  @Test
  void loggedOutUserIsAskedToLogIn() {
    run(" ", null, END);

    assertEquals("Please log in to see your portfolio's value over time.", presenter.error);
  }

  @Test
  void unreadableStorageIsReported() {
    PortfolioRepository broken =
        new InMemoryPortfolioRepository() {
          @Override
          public Portfolio findByOwner(String username) {
            throw new PortfolioDataAccessException("broken", null);
          }
        };
    new ValueHistoryInteractor(broken, (ticker, start, end) -> List.of(), presenter)
        .execute(new ValueHistoryInputData("haroun", null, END));

    assertEquals("Could not load your portfolio's value over time.", presenter.error);
  }

  private void run(String username, LocalDate start, LocalDate end) {
    portfolios.save(portfolio);
    new ValueHistoryInteractor(
            portfolios,
            (ticker, from, to) -> {
              requests.add(ticker);
              return prices.getOrDefault(ticker, List.of());
            },
            presenter)
        .execute(new ValueHistoryInputData(username, start, end));
  }

  private void trade(
      Security security, TransactionType type, double quantity, double price, LocalDate date) {
    String id = "t" + portfolio.getTransactions().size();
    portfolio.addTransaction(new Transaction(id, security, type, quantity, price, date));
  }

  private static LocalDate day(int dayOfMarch) {
    return LocalDate.of(2026, 3, dayOfMarch);
  }

  private List<LocalDate> dates() {
    return presenter.output.getPoints().stream()
        .map(ValueHistoryOutputData.Point::getDate)
        .collect(Collectors.toList());
  }

  private List<Double> values() {
    return presenter.output.getPoints().stream()
        .map(ValueHistoryOutputData.Point::getValue)
        .collect(Collectors.toList());
  }

  private List<Double> costs() {
    return presenter.output.getPoints().stream()
        .map(ValueHistoryOutputData.Point::getCost)
        .collect(Collectors.toList());
  }

  private static final class RecordingPresenter implements ValueHistoryOutputBoundary {
    private ValueHistoryOutputData output;
    private String error;

    @Override
    public void prepareSuccessView(ValueHistoryOutputData outputData) {
      output = outputData;
    }

    @Override
    public void prepareFailView(String errorMessage) {
      error = errorMessage;
    }
  }
}
