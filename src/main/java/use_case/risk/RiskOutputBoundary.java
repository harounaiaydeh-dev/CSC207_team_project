package use_case.risk;

/** Output boundary for measuring risk. Implemented by the presenter. */
public interface RiskOutputBoundary {

  /**
   * Called with the measured risk.
   *
   * @param outputData the measurements
   */
  void prepareSuccessView(RiskOutputData outputData);

  /**
   * Called when the risk could not be measured.
   *
   * @param errorMessage a message explaining why
   */
  void prepareFailView(String errorMessage);
}
