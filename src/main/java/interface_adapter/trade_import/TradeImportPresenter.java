package interface_adapter.trade_import;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import use_case.trade_import.CheckedTrade;
import use_case.trade_import.TradeFileRow;
import use_case.trade_import.TradeImportOutputBoundary;

/** Turns the result of reading or importing a file into what the import window displays. */
public class TradeImportPresenter implements TradeImportOutputBoundary {
  private final TradeImportViewModel viewModel;

  /** Creates a new {@code TradeImportPresenter}. */
  public TradeImportPresenter(TradeImportViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void preparePreview(String fileName, List<CheckedTrade> trades) {
    List<TradeImportTableRow> rows = new ArrayList<>();
    int ready = 0;
    int duplicates = 0;
    for (CheckedTrade trade : trades) {
      String status;
      if (trade.getStatus() == CheckedTrade.Status.READY) {
        status = TradeImportTableRow.READY;
        ready++;
      } else if (trade.getStatus() == CheckedTrade.Status.DUPLICATE) {
        status = TradeImportTableRow.DUPLICATE;
        duplicates++;
      } else {
        status = TradeImportTableRow.PROBLEM;
      }
      TradeFileRow row = trade.getRow();
      rows.add(
          new TradeImportTableRow(
              status,
              trade.getReason(),
              String.valueOf(row.getLine()),
              row.getDate(),
              row.getType().toUpperCase(Locale.ROOT),
              row.getTicker().toUpperCase(Locale.ROOT),
              row.getQuantity(),
              row.getPrice()));
    }
    TradeImportState state = new TradeImportState();
    state.setFileName(fileName);
    state.setRows(rows);
    state.setPreview(trades);
    state.setReadyCount(ready);
    state.setSummary(summarize(ready, duplicates, trades.size() - ready - duplicates));
    publish(state);
  }

  @Override
  public void prepareImported(int count) {
    TradeImportState state = new TradeImportState();
    state.setImported("Imported " + (count == 1 ? "1 trade." : count + " trades."));
    publish(state);
  }

  @Override
  public void prepareFailView(String errorMessage) {
    TradeImportState state = new TradeImportState();
    state.setError(errorMessage);
    publish(state);
  }

  private static String summarize(int ready, int duplicates, int problems) {
    List<String> parts = new ArrayList<>();
    parts.add(ready + " ready to import");
    if (duplicates > 0) {
      parts.add(duplicates + " already in your portfolio");
    }
    if (problems > 0) {
      parts.add(problems + (problems == 1 ? " needs fixing" : " need fixing"));
    }
    return String.join(", ", parts);
  }

  private void publish(TradeImportState state) {
    viewModel.setState(state);
    viewModel.firePropertyChanged();
  }
}
