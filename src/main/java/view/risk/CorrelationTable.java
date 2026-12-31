package view.risk;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import view.common.AppStyle;

/**
 * A heatmap of how closely each pair of holdings moved together. It is a real table with the number
 * in every cell, so it can be read without seeing the colours.
 */
class CorrelationTable extends JTable {
  /** Moved in opposite directions. */
  static final Color OPPOSITE = new Color(0x1C76A8);

  /** Moved independently. */
  static final Color UNRELATED = AppStyle.RAISED;

  /** Moved together. */
  static final Color TOGETHER = AppStyle.ACCENT;

  private static final int ROW_HEIGHT = 30;

  CorrelationTable() {
    super(
        new DefaultTableModel() {
          @Override
          public boolean isCellEditable(int row, int column) {
            return false;
          }
        });
    setOpaque(false);
    setShowGrid(false);
    setIntercellSpacing(new Dimension(0, 0));
    setRowHeight(ROW_HEIGHT);
    setCellSelectionEnabled(false);
    setFocusable(false);
    setTableHeader(null);
    setDefaultRenderer(Object.class, new HeatCell());
    getAccessibleContext().setAccessibleName("Correlation between holdings");
  }

  /**
   * Shows new data.
   *
   * @param tickers the holdings
   * @param correlations one row per holding, with null where a correlation is unknown
   */
  void setData(List<String> tickers, List<List<Double>> correlations) {
    DefaultTableModel model = (DefaultTableModel) getModel();
    model.setRowCount(0);
    model.setColumnCount(tickers.size() + 1);
    // The tickers head the columns as an ordinary first row, so the whole table scrolls as one.
    Object[] heading = new Object[tickers.size() + 1];
    heading[0] = "";
    for (int i = 0; i < tickers.size(); i++) {
      heading[i + 1] = tickers.get(i);
    }
    model.addRow(heading);
    for (int i = 0; i < tickers.size(); i++) {
      Object[] row = new Object[tickers.size() + 1];
      row[0] = tickers.get(i);
      for (int j = 0; j < tickers.size(); j++) {
        row[j + 1] = correlations.get(i).get(j);
      }
      model.addRow(row);
    }
    // The tickers down the side need a little more room than the numbers.
    getColumnModel().getColumn(0).setPreferredWidth(80);
  }

  /** Returns the colour of a correlation, from blue at -1 through dark at 0 to the accent at 1. */
  static Color colourOf(double correlation) {
    Color end = correlation < 0 ? OPPOSITE : TOGETHER;
    double share = Math.min(1, Math.abs(correlation));
    return new Color(
        mix(UNRELATED.getRed(), end.getRed(), share),
        mix(UNRELATED.getGreen(), end.getGreen(), share),
        mix(UNRELATED.getBlue(), end.getBlue(), share));
  }

  /** Returns black or white, whichever is easier to read on a colour. */
  private static Color textOn(Color tile) {
    double brightness =
        (0.299 * tile.getRed() + 0.587 * tile.getGreen() + 0.114 * tile.getBlue()) / 255;
    return brightness > 0.45 ? AppStyle.ON_ACCENT : AppStyle.TEXT;
  }

  private static int mix(int from, int to, double share) {
    return (int) Math.round(from + (to - from) * share);
  }

  /** The colour scale, to go beside the heading. */
  static JComponent scale() {
    JComponent bar =
        new JComponent() {
          @Override
          protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            int middle = getWidth() / 2;
            g2.setPaint(new GradientPaint(0, 0, OPPOSITE, middle, 0, UNRELATED));
            g2.fillRect(0, 0, middle, getHeight());
            g2.setPaint(new GradientPaint(middle, 0, UNRELATED, getWidth(), 0, TOGETHER));
            g2.fillRect(middle, 0, getWidth() - middle, getHeight());
            g2.dispose();
          }
        };
    bar.setPreferredSize(new Dimension(64, 8));
    return bar;
  }

  /** A coloured tile with the correlation written on it. */
  private static final class HeatCell extends DefaultTableCellRenderer {
    private Color tile;

    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, false, false, row, column);
      setOpaque(false);
      setBorder(null);
      setHorizontalAlignment(column == 0 ? SwingConstants.LEADING : SwingConstants.CENTER);
      setToolTipText(null);
      tile = null;
      if (row == 0 || column == 0) {
        setFont(AppStyle.SMALL_BOLD.deriveFont(11.5f));
        setForeground(AppStyle.TEXT);
        return this;
      }
      setFont(AppStyle.NUMBER.deriveFont(12f));
      if (row == column) {
        // Everything moves exactly like itself, so this diagonal should not draw attention.
        setText("1.00");
        setForeground(AppStyle.DISABLED_TEXT);
        return this;
      }
      setForeground(AppStyle.TEXT);
      String pair = table.getValueAt(row, 0) + " and " + table.getValueAt(0, column);
      if (value == null) {
        tile = AppStyle.RAISED;
        setText("-");
        setToolTipText("Not enough prices to compare " + pair);
      } else {
        double correlation = (Double) value;
        tile = colourOf(correlation);
        setForeground(textOn(tile));
        setText(String.format(Locale.CANADA, "%.2f", correlation).replace("-0.00", "0.00"));
        setToolTipText(pair + " " + describe(correlation));
      }
      return this;
    }

    private static String describe(double correlation) {
      if (correlation >= 0.7) {
        return "moved closely together";
      }
      if (correlation >= 0.3) {
        return "often moved together";
      }
      if (correlation > -0.3) {
        return "moved mostly independently";
      }
      return "often moved in opposite directions";
    }

    @Override
    protected void paintComponent(Graphics g) {
      if (tile != null) {
        Graphics2D g2 = (Graphics2D) g.create();
        AppStyle.smooth(g2);
        g2.setColor(tile);
        g2.fillRoundRect(1, 1, getWidth() - 2, getHeight() - 2, 8, 8);
        g2.dispose();
      }
      super.paintComponent(g);
    }
  }
}
