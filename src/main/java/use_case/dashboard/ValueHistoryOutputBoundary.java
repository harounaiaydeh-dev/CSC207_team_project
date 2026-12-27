package use_case.dashboard;

/** Output boundary for the portfolio value chart, implemented by the presenter. */
public interface ValueHistoryOutputBoundary {
  /** Shows the portfolio's value over time. */
  void prepareSuccessView(ValueHistoryOutputData outputData);

  /** Explains why there is no chart. */
  void prepareFailView(String errorMessage);
}
