package use_case.dashboard;

import java.time.LocalDate;

/** Who is asking for the portfolio value chart, and for which dates. */
public class ValueHistoryInputData {
  private final String username;
  private final LocalDate startDate;
  private final LocalDate endDate;

  /**
   * Creates the input.
   *
   * @param username the logged-in user's username
   * @param startDate the first date to show, or null to start at the first trade
   * @param endDate the last date to show
   */
  public ValueHistoryInputData(String username, LocalDate startDate, LocalDate endDate) {
    this.username = username;
    this.startDate = startDate;
    this.endDate = endDate;
  }

  public String getUsername() {
    return username;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }
}
