package view.performance;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import view.common.AppStyle;
import view.common.ChartStyle;

/**
 * A line chart of cumulative return (in percent) over time for the portfolio, the benchmark and
 * inflation. The lines differ by colour and by style (inflation is dashed), and the final values
 * are also shown as text by the screen, so colour is never the only way to read it.
 */
class ReturnChart extends JPanel {
  static final Color PORTFOLIO_COLOUR = AppStyle.SERIES_MAIN;
  static final Color BENCHMARK_COLOUR = AppStyle.SERIES_COMPARE;
  static final Color INFLATION_COLOUR = AppStyle.SERIES_CONTEXT;

  private static final int LEFT = 70;
  private static final int RIGHT = 14;
  private static final int TOP = 16;
  private static final int BOTTOM = 40;
  private static final int TICKS = 5;

  private List<String> dates = new ArrayList<>();
  private List<Double> portfolio = new ArrayList<>();
  private List<Double> benchmark = new ArrayList<>();
  private List<Double> inflation = new ArrayList<>();
  private int hoveredIndex = -1;

  ReturnChart() {
    setOpaque(false);
    setPreferredSize(new Dimension(640, 260));
    setMinimumSize(new Dimension(320, 180));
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

  private void updateHover(int mouseX) {
    int plotWidth = getWidth() - LEFT - RIGHT;
    if (dates.size() < 2 || plotWidth <= 0 || mouseX < LEFT || mouseX > LEFT + plotWidth) {
      if (hoveredIndex != -1) {
        hoveredIndex = -1;
        repaint();
      }
      return;
    }
    double fraction = (double) (mouseX - LEFT) / plotWidth;
    int nearest =
        Math.max(0, Math.min(dates.size() - 1, (int) Math.round(fraction * (dates.size() - 1))));
    if (nearest != hoveredIndex) {
      hoveredIndex = nearest;
      repaint();
    }
  }

  /**
   * Shows new data. All lists must be the same length.
   *
   * @param newDates the date of each point
   * @param newPortfolio the portfolio's cumulative return at each point, in percent
   * @param newBenchmark the benchmark's cumulative return at each point, in percent
   * @param newInflation cumulative inflation at each point, in percent
   */
  void setData(
      List<String> newDates,
      List<Double> newPortfolio,
      List<Double> newBenchmark,
      List<Double> newInflation) {
    dates = new ArrayList<>(newDates);
    portfolio = new ArrayList<>(newPortfolio);
    benchmark = new ArrayList<>(newBenchmark);
    inflation = new ArrayList<>(newInflation);
    hoveredIndex = -1;
    String description =
        dates.isEmpty()
            ? "No chart data."
            : String.format(
                Locale.CANADA,
                "Cumulative return from %s to %s: portfolio %.2f%%, benchmark %.2f%%, inflation"
                    + " %.2f%%.",
                dates.get(0),
                dates.get(dates.size() - 1),
                last(portfolio),
                last(benchmark),
                last(inflation));
    getAccessibleContext().setAccessibleDescription(description);
    setToolTipText(description);
    repaint();
  }

  /** Removes all data. */
  void clear() {
    setData(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);

    int plotWidth = getWidth() - LEFT - RIGHT;
    int plotHeight = getHeight() - TOP - BOTTOM;
    if (dates.size() < 2 || plotWidth <= 0 || plotHeight <= 0) {
      String text = "No chart data yet.";
      int width = ChartStyle.tagWidth(g2, text);
      ChartStyle.tag(g2, text, (getWidth() - width) / 2.0, getHeight() / 2.0);
      g2.dispose();
      return;
    }

    // The y-axis always includes 0 so gains and losses are easy to compare.
    double min = 0;
    double max = 0;
    for (List<Double> series : List.of(portfolio, benchmark, inflation)) {
      for (double value : series) {
        if (Double.isFinite(value)) {
          min = Math.min(min, value);
          max = Math.max(max, value);
        }
      }
    }
    double step = niceStep((max - min) / TICKS);
    min = Math.floor(min / step) * step;
    max = Math.ceil(max / step) * step;
    if (max - min < step) {
      max = min + step;
    }

    // Horizontal grid lines with percent labels.
    for (double value = min; value <= max + step / 2; value += step) {
      int y = toY(value, min, max, plotHeight);
      double displayValue = Math.abs(value) < 1e-9 ? 0.0 : value;
      boolean zero = Math.abs(value) < step / 2;
      g2.setColor(zero ? AppStyle.withAlpha(AppStyle.TEXT, 120) : ChartStyle.GRID);
      g2.drawLine(LEFT, y, LEFT + plotWidth, y);
      String label;
      if (step < 0.1) {
        label = String.format(Locale.CANADA, "%.2f%%", displayValue);
      } else if (step < 1) {
        label = String.format(Locale.CANADA, "%.1f%%", displayValue);
      } else {
        label = String.format(Locale.CANADA, "%.0f%%", displayValue);
      }
      ChartStyle.axisLabel(g2, label, LEFT - 8, y);
    }

    // Date labels: first and last point (plus middle when there are at least 3 points).
    int[] labelled =
        dates.size() == 2 ? new int[] {0, 1} : new int[] {0, dates.size() / 2, dates.size() - 1};
    for (int index : labelled) {
      String label = AppStyle.withDateLabels(dates.get(index));
      int x = toX(index, plotWidth);
      int width = ChartStyle.tagWidth(g2, label);
      int textX = Math.max(LEFT, Math.min(x - width / 2, LEFT + plotWidth - width));
      ChartStyle.tag(g2, label, textX, TOP + plotHeight + 13);
    }

    ChartStyle.dashedLine(
        g2, path(inflation, min, max, plotWidth, plotHeight), INFLATION_COLOUR, 2f);
    ChartStyle.line(g2, path(benchmark, min, max, plotWidth, plotHeight), BENCHMARK_COLOUR, 3f);
    ChartStyle.line(g2, path(portfolio, min, max, plotWidth, plotHeight), PORTFOLIO_COLOUR, 4f);
    if (hoveredIndex >= 0 && hoveredIndex < dates.size()) {
      drawHoverCallout(g2, min, max, plotWidth, plotHeight);
    }
    g2.dispose();
  }

  private void drawHoverCallout(
      Graphics2D g2, double min, double max, int plotWidth, int plotHeight) {
    int x = toX(hoveredIndex, plotWidth);
    ChartStyle.crosshair(g2, x, TOP, TOP + plotHeight);

    drawHoverDot(g2, x, inflation, INFLATION_COLOUR, min, max, plotHeight);
    drawHoverDot(g2, x, benchmark, BENCHMARK_COLOUR, min, max, plotHeight);
    drawHoverDot(g2, x, portfolio, PORTFOLIO_COLOUR, min, max, plotHeight);

    ChartStyle.details(
        g2,
        this,
        x,
        TOP,
        List.of(
            AppStyle.withDateLabels(dates.get(hoveredIndex)),
            "You  " + formatHoverValue(portfolio, hoveredIndex),
            "Market  " + formatHoverValue(benchmark, hoveredIndex),
            "Inflation  " + formatHoverValue(inflation, hoveredIndex)));
  }

  private void drawHoverDot(
      Graphics2D g2,
      int x,
      List<Double> series,
      Color colour,
      double min,
      double max,
      int plotHeight) {
    if (hoveredIndex >= series.size()) {
      return;
    }
    double value = series.get(hoveredIndex);
    if (!Double.isFinite(value)) {
      return;
    }
    ChartStyle.dot(g2, x, toY(value, min, max, plotHeight), colour);
  }

  private static String formatHoverValue(List<Double> series, int index) {
    if (index >= series.size() || !Double.isFinite(series.get(index))) {
      return "-";
    }
    return String.format(Locale.CANADA, "%+.2f%%", series.get(index));
  }

  private Path2D path(List<Double> series, double min, double max, int plotWidth, int plotHeight) {
    Path2D path = new Path2D.Double();
    for (int i = 0; i < series.size(); i++) {
      double x = toX(i, plotWidth);
      double y = toY(series.get(i), min, max, plotHeight);
      if (i == 0) {
        path.moveTo(x, y);
      } else {
        path.lineTo(x, y);
      }
    }
    return path;
  }

  private int toX(int index, int plotWidth) {
    return LEFT + (int) Math.round((double) index / (dates.size() - 1) * plotWidth);
  }

  private static int toY(double value, double min, double max, int plotHeight) {
    return TOP + (int) Math.round((max - value) / (max - min) * plotHeight);
  }

  /** Rounds a raw step up to 1, 2 or 5 times a power of ten, so axis labels are tidy. */
  private static double niceStep(double raw) {
    if (raw <= 0) {
      return 1;
    }
    double power = Math.pow(10, Math.floor(Math.log10(raw)));
    double fraction = raw / power;
    if (fraction <= 1) {
      return power;
    }
    if (fraction <= 2) {
      return 2 * power;
    }
    if (fraction <= 5) {
      return 5 * power;
    }
    return 10 * power;
  }

  private static double last(List<Double> values) {
    return values.isEmpty() ? 0 : values.get(values.size() - 1);
  }
}
