package use_case.dashboard;

/** Input boundary for the portfolio value chart, called by the controller. */
public interface ValueHistoryInputBoundary {
  /**
   * Works out what the portfolio was worth on each day of a range.
   *
   * @param inputData who is asking, and for which dates
   */
  void execute(ValueHistoryInputData inputData);
}
