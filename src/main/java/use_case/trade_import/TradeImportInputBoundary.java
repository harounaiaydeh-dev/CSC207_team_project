package use_case.trade_import;

/** Input boundary for importing trades from a file. Nothing is saved until they are confirmed. */
public interface TradeImportInputBoundary {

  /**
   * Reads a file and reports which of its trades can be imported.
   *
   * @param inputData who is importing, and which file
   */
  void preview(TradeImportPreviewInputData inputData);

  /**
   * Imports the ready trades of a preview: either all of them, or none if the portfolio has changed
   * since in a way that affects them.
   *
   * @param inputData who is importing, and the preview they approved
   */
  void confirm(TradeImportConfirmInputData inputData);
}
