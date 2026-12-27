package use_case.dashboard;

import java.time.LocalDate;
import java.util.List;

/** What a portfolio was worth on each day of a range, and the trades made in it. */
public class ValueHistoryOutputData {
  private final List<Point> points;
  private final List<TransactionSummary> trades;
  private final List<String> tickersWithoutHistory;

  /**
   * Creates the output.
   *
   * @param points the portfolio on each date, oldest first; empty if there is nothing to show
   * @param trades the trades dated within the range, oldest first
   * @param tickersWithoutHistory securities valued at their trade price because no past prices were
   *     available
   */
  public ValueHistoryOutputData(
      List<Point> points, List<TransactionSummary> trades, List<String> tickersWithoutHistory) {
    this.points = List.copyOf(points);
    this.trades = List.copyOf(trades);
    this.tickersWithoutHistory = List.copyOf(tickersWithoutHistory);
  }

  public List<Point> getPoints() {
    return points;
  }

  public List<TransactionSummary> getTrades() {
    return trades;
  }

  public List<String> getTickersWithoutHistory() {
    return tickersWithoutHistory;
  }

  /** The portfolio at the end of one day. */
  public static class Point {
    private final LocalDate date;
    private final double value;
    private final double cost;

    /**
     * Creates a point.
     *
     * @param date the day
     * @param value the market value of everything held
     * @param cost what was paid for everything held
     */
    public Point(LocalDate date, double value, double cost) {
      this.date = date;
      this.value = value;
      this.cost = cost;
    }

    public LocalDate getDate() {
      return date;
    }

    public double getValue() {
      return value;
    }

    public double getCost() {
      return cost;
    }
  }
}
