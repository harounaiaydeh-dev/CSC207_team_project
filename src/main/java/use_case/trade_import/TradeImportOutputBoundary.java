package use_case.trade_import;

import java.util.List;

/** Output boundary for importing trades from a file. Implemented by the presenter. */
public interface TradeImportOutputBoundary {

  /**
   * Called with every trade in the file and whether it can be imported.
   *
   * @param fileName the name of the file, without its folder
   * @param trades the trades in the order they are written
   */
  void preparePreview(String fileName, List<CheckedTrade> trades);

  /**
   * Called when the approved trades were saved.
   *
   * @param count how many trades were added
   */
  void prepareImported(int count);

  /**
   * Called when the file could not be read or the trades could not be saved.
   *
   * @param errorMessage a message explaining what went wrong
   */
  void prepareFailView(String errorMessage);
}
