package view;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import view.common.AppStyle;
import view.common.ChartStyle;

/** Draws daily closing prices in trading-session order with interactive hover inspection. */
final class StockPriceChart extends JPanel {
  private static final Color LINE_COLOUR = AppStyle.SERIES_MAIN;
  private static final int LEFT = 82;
  private static final int TOP = 46;
  private static final int RIGHT_PAD = 14;
  private static final int BOTTOM_PAD = 40;

  private List<Double> closes = List.of();
  private String firstDate = "";
  private String lastDate = "";
  private int hoveredIndex = -1;

  StockPriceChart() {
    setPreferredSize(new Dimension(660, 260));
    setOpaque(false);
    getAccessibleContext().setAccessibleName("Daily closing price chart");

    addMouseMotionListener(
        new MouseMotionAdapter() {
          @Override
          public void mouseMoved(MouseEvent e) {
            updateHover(e.getX());
          }
        });
    addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseExited(MouseEvent e) {
            if (hoveredIndex != -1) {
              hoveredIndex = -1;
              repaint();
            }
          }
        });
  }

  /** Replaces the plotted data and requests a repaint. */
  void setHistory(List<Double> closes, String firstDate, String lastDate) {
    this.closes = closes;
    this.firstDate = AppStyle.withDateLabels(firstDate);
    this.lastDate = AppStyle.withDateLabels(lastDate);
    this.hoveredIndex = -1;
    repaint();
  }

  private void updateHover(int mouseX) {
    int right = getWidth() - RIGHT_PAD;
    if (closes.isEmpty() || mouseX < LEFT || mouseX > right || right <= LEFT) {
      if (hoveredIndex != -1) {
        hoveredIndex = -1;
        repaint();
      }
      return;
    }
    int steps = Math.max(1, closes.size() - 1);
    double fraction = (double) (mouseX - LEFT) / (right - LEFT);
    int nearest = Math.max(0, Math.min(closes.size() - 1, (int) Math.round(fraction * steps)));
    if (nearest != hoveredIndex) {
      hoveredIndex = nearest;
      repaint();
    }
  }

  /**
   * Shows an empty state or scales the plot to the closing prices, with padding for flat series.
   */
  @Override
  protected void paintComponent(Graphics graphics) {
    super.paintComponent(graphics);
    if (getWidth() < 160 || getHeight() < 110) {
      return;
    }

    Graphics2D chart = (Graphics2D) graphics.create();
    try {
      AppStyle.smooth(chart);
      chart.setFont(AppStyle.SMALL);
      if (closes.isEmpty()) {
        String message = "No price history to display";
        int left = (getWidth() - ChartStyle.tagWidth(chart, message)) / 2;
        ChartStyle.tag(chart, message, left, getHeight() / 2.0);
        return;
      }
      double rawLow = Collections.min(closes);
      double rawHigh = Collections.max(closes);
      double low = rawLow;
      double high = rawHigh;
      if (high == low) {
        double padding = Math.max(0.01, high * 0.01);
        low -= padding;
        high += padding;
      }

      int right = getWidth() - RIGHT_PAD;
      int bottom = getHeight() - BOTTOM_PAD;
      drawAxes(chart, LEFT, TOP, right, bottom, low, high, rawLow, rawHigh);
      drawPrices(chart, LEFT, TOP, right, bottom, low, high);
      if (hoveredIndex >= 0 && hoveredIndex < closes.size()) {
        drawHoverCallout(chart, LEFT, TOP, right, bottom, low, high);
      }
    } finally {
      chart.dispose();
    }
  }

  /** Draws the date labels, range summary, and price gridlines. */
  private void drawAxes(
      Graphics2D chart,
      int left,
      int top,
      int right,
      int bottom,
      double low,
      double high,
      double rawLow,
      double rawHigh) {
    double start = closes.get(0);
    double end = closes.get(closes.size() - 1);
    String summary;
    if (start > 0 && closes.size() > 1) {
      double pct = (end - start) / start * 100.0;
      summary =
          String.format(
              Locale.ROOT, "Low: %,.2f  ·  High: %,.2f  ·  Change: %+.2f%%", rawLow, rawHigh, pct);
    } else {
      summary = String.format(Locale.ROOT, "Low: %,.2f  ·  High: %,.2f", rawLow, rawHigh);
    }
    ChartStyle.tag(chart, summary, right - ChartStyle.tagWidth(chart, summary), 4);
    ChartStyle.tag(chart, "Daily close", left, 4);

    ChartStyle.tag(chart, firstDate, left, bottom + 13);
    if (!lastDate.equals(firstDate)) {
      ChartStyle.tag(chart, lastDate, right - ChartStyle.tagWidth(chart, lastDate), bottom + 13);
    }
    for (int line = 0; line <= 4; line++) {
      int y = top + (bottom - top) * line / 4;
      double value = high - (high - low) * line / 4;
      chart.setColor(ChartStyle.GRID);
      chart.drawLine(left, y, right, y);
      // A short chart only has room for the highest and lowest price.
      if (line % 4 == 0 || (bottom - top) / 4 > ChartStyle.TAG_HEIGHT) {
        ChartStyle.axisLabel(chart, String.format(Locale.ROOT, "%,.2f", value), left - 8, y);
      }
    }
  }

  /** Maps trading sessions and closing prices to one line. */
  private void drawPrices(
      Graphics2D chart, int left, int top, int right, int bottom, double low, double high) {
    int steps = Math.max(1, closes.size() - 1);
    Path2D linePath = new Path2D.Double();
    double x = left;
    double y = bottom;
    for (int index = 0; index < closes.size(); index++) {
      x = left + (right - left) * ((double) index / steps);
      double fraction = (closes.get(index) - low) / (high - low);
      y = bottom - fraction * (bottom - top);
      if (index == 0) {
        linePath.moveTo(x, y);
      } else {
        linePath.lineTo(x, y);
      }
    }
    if (closes.size() > 1) {
      ChartStyle.line(chart, linePath, LINE_COLOUR, 3.5f);
    }
    ChartStyle.dot(chart, x, y, LINE_COLOUR);
  }

  /** Draws a vertical crosshair, a dot, and the price on the hovered session. */
  private void drawHoverCallout(
      Graphics2D chart, int left, int top, int right, int bottom, double low, double high) {
    int steps = Math.max(1, closes.size() - 1);
    double x = left + (right - left) * ((double) hoveredIndex / steps);
    double price = closes.get(hoveredIndex);
    double y = bottom - (price - low) / (high - low) * (bottom - top);
    ChartStyle.crosshair(chart, x, top, bottom);
    ChartStyle.dot(chart, x, y, LINE_COLOUR);

    List<String> lines = new ArrayList<>();
    lines.add(String.format("Day %d of %d", hoveredIndex + 1, closes.size()));
    lines.add(String.format(Locale.ROOT, "Close  %,.2f", price));
    double start = closes.get(0);
    if (start > 0 && closes.size() > 1) {
      double change = (price - start) / start * 100.0;
      lines.add(String.format(Locale.ROOT, "Since the start  %+.2f%%", change));
    }
    ChartStyle.details(chart, this, x, top, lines);
  }
}
