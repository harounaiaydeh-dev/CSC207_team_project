package interface_adapter.trade_import;

import java.nio.file.Path;
import use_case.trade_import.TradeImportConfirmInputData;
import use_case.trade_import.TradeImportInputBoundary;
import use_case.trade_import.TradeImportPreviewInputData;

/** Starts the two steps of importing trades from a file. */
public class TradeImportController {
  private final TradeImportInputBoundary interactor;

  /** Creates a new {@code TradeImportController}. */
  public TradeImportController(TradeImportInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Reads a file and shows which of its trades can be imported.
   *
   * @param username the logged-in user's username
   * @param file the file the user chose
   */
  public void preview(String username, Path file) {
    interactor.preview(new TradeImportPreviewInputData(username, file));
  }

  /**
   * Imports the ready trades of the preview on screen.
   *
   * @param username the logged-in user's username
   * @param state the state holding the preview the user approved
   */
  public void confirm(String username, TradeImportState state) {
    interactor.confirm(new TradeImportConfirmInputData(username, state.getPreview()));
  }
}
