package view.dashboard;

import interface_adapter.dashboard.TransactionTableRow;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import javax.swing.JPanel;
import view.common.AppStyle;

/** The latest trades at a glance. The History table has all of them, with every detail. */
class TradeLog extends JPanel {
  private static final int ROW_HEIGHT = 28;
  private static final int MOST_ROWS = 6;
  private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

  private List<TransactionTableRow> trades = List.of();

  TradeLog() {
    setOpaque(false);
    setPreferredSize(new Dimension(190, 5 * ROW_HEIGHT));
    setMinimumSize(new Dimension(120, 2 * ROW_HEIGHT));
    setTrades(List.of());
  }

  /**
   * Shows new trades.
   *
   * @param newTrades every trade, newest first
   */
  void setTrades(List<TransactionTableRow> newTrades) {
    trades = List.copyOf(newTrades.subList(0, Math.min(MOST_ROWS, newTrades.size())));
    getAccessibleContext()
        .setAccessibleDescription(
            trades.stream()
                .map(
                    trade ->
                        String.format(
                            "%s %s %s %s.",
                            day(trade),
                            trade.getType().toLowerCase(Locale.ROOT),
                            trade.getTicker(),
                            trade.getTotal()))
                .collect(Collectors.joining(" ")));
    repaint();
  }

  private static String day(TransactionTableRow trade) {
    return LocalDate.parse(trade.getDate()).format(DAY);
  }

  /** Returns a word short enough for the narrow column. */
  private static String word(String type) {
    switch (type) {
      case "BUY":
        return "Buy";
      case "SELL":
        return "Sell";
      case "DEPOSIT":
        return "In";
      default:
        return "Out";
    }
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    if (trades.isEmpty()) {
      g2.setFont(AppStyle.SMALL);
      g2.setColor(AppStyle.MUTED);
      g2.drawString("No trades yet.", 0, g2.getFontMetrics().getAscent() + 6);
      g2.dispose();
      return;
    }
    FontMetrics metrics = g2.getFontMetrics(AppStyle.NUMBER);
    int rows = Math.min(trades.size(), getHeight() / ROW_HEIGHT);
    for (int i = 0; i < rows; i++) {
      TransactionTableRow trade = trades.get(i);
      final int baseline =
          i * ROW_HEIGHT + (ROW_HEIGHT + metrics.getAscent() - metrics.getDescent()) / 2;
      final boolean in = "BUY".equals(trade.getType()) || "DEPOSIT".equals(trade.getType());
      g2.setFont(AppStyle.SMALL);
      g2.setColor(AppStyle.MUTED);
      g2.drawString(day(trade), 0, baseline);
      g2.setColor(in ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT);
      g2.drawString(word(trade.getType()), 45, baseline);
      String total = trade.getTotal();
      g2.setFont(AppStyle.NUMBER.deriveFont(12f));
      g2.setColor(AppStyle.TEXT);
      int totalX = getWidth() - g2.getFontMetrics().stringWidth(total) - 2;
      g2.drawString(total, totalX, baseline);
      // A long ticker is cut off rather than drawn over the amount.
      Graphics2D cell = (Graphics2D) g2.create();
      cell.clipRect(0, 0, totalX - 5, getHeight());
      cell.setFont(AppStyle.SMALL);
      cell.drawString(trade.getTicker(), 72, baseline);
      cell.dispose();
    }
    g2.dispose();
  }
}
