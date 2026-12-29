package use_case.risk;

import java.util.List;
import java.util.OptionalDouble;

/** How closely each pair of holdings moved together, from -1 (opposite) to 1 (the same). */
public final class CorrelationMatrix {
  private final List<String> tickers;
  private final OptionalDouble[][] values;

  /**
   * Creates a matrix.
   *
   * @param tickers the holdings, in the order of the rows and columns
   * @param values the correlation of each pair, or nothing for a pair without enough prices
   */
  CorrelationMatrix(List<String> tickers, OptionalDouble[][] values) {
    this.tickers = List.copyOf(tickers);
    this.values = values;
  }

  public List<String> getTickers() {
    return tickers;
  }

  /** Returns the correlation of two holdings by their positions in the ticker list. */
  public OptionalDouble get(int row, int column) {
    return values[row][column];
  }
}
