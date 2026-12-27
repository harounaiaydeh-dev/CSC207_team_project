package interface_adapter.dashboard;

import java.util.List;

/** Everything the portfolio value chart displays. */
public class ValueHistoryState {
  private List<String> dates = List.of();
  private List<Double> values = List.of();
  private List<Double> costs = List.of();
  private List<TradeMark> trades = List.of();
  private String message = "";
  private String note = "";

  /** Returns the date of each point, oldest first. */
  public List<String> getDates() {
    return dates;
  }

  public void setDates(List<String> dates) {
    this.dates = dates;
  }

  /** Returns the portfolio's market value at each date. */
  public List<Double> getValues() {
    return values;
  }

  public void setValues(List<Double> values) {
    this.values = values;
  }

  /** Returns what was paid for the holdings at each date. */
  public List<Double> getCosts() {
    return costs;
  }

  public void setCosts(List<Double> costs) {
    this.costs = costs;
  }

  /** Returns the trades to mark on the chart, oldest first. */
  public List<TradeMark> getTrades() {
    return trades;
  }

  public void setTrades(List<TradeMark> trades) {
    this.trades = trades;
  }

  /** Returns why there is no chart, or "" if there is one. */
  public String getMessage() {
    return message;
  }

  public void setMessage(String message) {
    this.message = message;
  }

  /** Returns a caution about the prices used, or "" if none. */
  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note;
  }

  /** One trade, placed at one of the chart's dates. */
  public static class TradeMark {
    private final int index;
    private final boolean buy;
    private final String letter;
    private final String description;

    /**
     * Creates a mark.
     *
     * @param index the position of the trade's date in the list of dates
     * @param buy true for a buy or deposit, false for a sell or withdrawal
     * @param letter one letter for the kind of trade, e.g. "B" for a buy
     * @param description what happened, e.g. "Bought 10 AAPL"
     */
    public TradeMark(int index, boolean buy, String letter, String description) {
      this.index = index;
      this.buy = buy;
      this.letter = letter;
      this.description = description;
    }

    public int getIndex() {
      return index;
    }

    public boolean isBuy() {
      return buy;
    }

    public String getLetter() {
      return letter;
    }

    public String getDescription() {
      return description;
    }
  }
}
