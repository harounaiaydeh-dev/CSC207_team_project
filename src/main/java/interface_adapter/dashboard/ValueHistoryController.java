package interface_adapter.dashboard;

import java.time.LocalDate;
import use_case.dashboard.ValueHistoryInputBoundary;
import use_case.dashboard.ValueHistoryInputData;

/** Asks for the portfolio value chart when the user opens the dashboard or picks a range. */
public class ValueHistoryController {
  private final ValueHistoryInputBoundary valueHistoryInteractor;

  /** Creates a new {@code ValueHistoryController}. */
  public ValueHistoryController(ValueHistoryInputBoundary valueHistoryInteractor) {
    this.valueHistoryInteractor = valueHistoryInteractor;
  }

  /**
   * Loads the portfolio's value over time.
   *
   * @param username the logged-in user's username
   * @param startDate the first date to show, or null to start at the first trade
   * @param endDate the last date to show
   */
  public void execute(String username, LocalDate startDate, LocalDate endDate) {
    valueHistoryInteractor.execute(new ValueHistoryInputData(username, startDate, endDate));
  }
}
