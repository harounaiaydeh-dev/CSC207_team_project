package use_case.trade_import;

import java.nio.file.Path;
import java.util.List;

/** Reads trades from a file the user chose. */
public interface TradeFileDataAccessInterface {

  /**
   * Returns the trades in a file, in the order they are written, without checking their values.
   *
   * @param file the file to read
   * @return one row per trade
   * @throws TradeFileException if the file cannot be read or is not a table of trades
   */
  List<TradeFileRow> readTrades(Path file) throws TradeFileException;
}
