package use_case.trade_import;

import java.nio.file.Path;

/** Input for previewing a trade file. */
public class TradeImportPreviewInputData {
  private final String username;
  private final Path file;

  /** Creates a new {@code TradeImportPreviewInputData}. */
  public TradeImportPreviewInputData(String username, Path file) {
    this.username = username;
    this.file = file;
  }

  public String getUsername() {
    return username;
  }

  public Path getFile() {
    return file;
  }
}
