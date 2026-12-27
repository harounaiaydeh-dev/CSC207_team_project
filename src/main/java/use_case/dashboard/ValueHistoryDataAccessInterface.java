package use_case.dashboard;

import entity.PricePoint;
import java.time.LocalDate;
import java.util.List;

/**
 * The market data the portfolio value chart needs: past closing prices. Kept small on purpose
 * (Interface Segregation); the shared stock data gateway implements it.
 */
public interface ValueHistoryDataAccessInterface {
  /**
   * Returns the closing prices of a security over the given date range.
   *
   * @param ticker the security ticker symbol in upper case
   * @param startDate the start of the date range (inclusive)
   * @param endDate the end of the date range (inclusive)
   * @return the price points in the range, or null / empty list if unavailable
   */
  List<PricePoint> getPriceHistory(String ticker, LocalDate startDate, LocalDate endDate);
}
