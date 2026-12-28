package interface_adapter.trade_import;

import java.util.List;
import use_case.trade_import.CheckedTrade;

/** What the import window displays. */
public class TradeImportState {
  private String fileName = "";
  private List<TradeImportTableRow> rows = List.of();
  private List<CheckedTrade> preview = List.of();
  private int readyCount;
  private String summary = "";
  private String error = "";
  private String imported = "";

  /** Returns the name of the file being previewed, or "" if there is none. */
  public String getFileName() {
    return fileName;
  }

  public void setFileName(String fileName) {
    this.fileName = fileName;
  }

  /** Returns one row per trade in the file. */
  public List<TradeImportTableRow> getRows() {
    return rows;
  }

  public void setRows(List<TradeImportTableRow> rows) {
    this.rows = rows;
  }

  /** Returns the preview itself, which the controller sends back when the user approves it. */
  public List<CheckedTrade> getPreview() {
    return preview;
  }

  public void setPreview(List<CheckedTrade> preview) {
    this.preview = preview;
  }

  /** Returns how many trades can be imported. */
  public int getReadyCount() {
    return readyCount;
  }

  public void setReadyCount(int readyCount) {
    this.readyCount = readyCount;
  }

  /** Returns a one-line count of each kind of trade, e.g. "8 ready, 1 needs fixing". */
  public String getSummary() {
    return summary;
  }

  public void setSummary(String summary) {
    this.summary = summary;
  }

  /** Returns what went wrong, or "" if nothing did. */
  public String getError() {
    return error;
  }

  public void setError(String error) {
    this.error = error;
  }

  /** Returns the confirmation once trades are saved, e.g. "Imported 8 trades.", or "". */
  public String getImported() {
    return imported;
  }

  public void setImported(String imported) {
    this.imported = imported;
  }
}
