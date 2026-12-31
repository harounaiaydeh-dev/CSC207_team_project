package view.risk;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import view.common.AppStyle;
import view.common.ChartStyle;

/**
 * Shows how far below its best value so far the portfolio was over time, next to a market index. A
 * line at 0% means a new high; the lowest point of the portfolio is labelled with its value.
 */
class DrawdownChart extends JPanel {
  static final Color PORTFOLIO_COLOUR = AppStyle.SERIES_MAIN;
  static final Color BENCHMARK_COLOUR = AppStyle.SERIES_COMPARE;

  private static final int LEFT = 70;
  private static final int RIGHT = 14;
  private static final int TOP = 18;
  private static final int BOTTOM = 40;
  private static final double[] STEPS = {0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 25};

  private List<LocalDate> dates = List.of();
  private List<Double> portfolio = List.of();
  private List<Double> benchmark = List.of();
  private String benchmarkName = "";
  private int hovered = -1;

  DrawdownChart() {
    setOpaque(false);
    setPreferredSize(new Dimension(640, 300));
    setMinimumSize(new Dimension(320, 180));
    MouseAdapter hover =
        new MouseAdapter() {
          @Override
          public void mouseMoved(MouseEvent e) {
            hoverOver(nearest(e.getX()));
          }

          @Override
          public void mouseExited(MouseEvent e) {
            hoverOver(-1);
          }
        };
    addMouseListener(hover);
    addMouseMotionListener(hover);
  }

  /**
   * Shows new data.
   *
   * @param dates the date of each point
   * @param portfolio how far below its peak the portfolio was on each date, in percent
   * @param benchmark the same for the market index, or an empty list if it is unavailable
   * @param benchmarkName the index's name
   */
  void setData(
      List<LocalDate> dates, List<Double> portfolio, List<Double> benchmark, String benchmarkName) {
    this.dates = dates;
    this.portfolio = portfolio;
    this.benchmark = benchmark;
    this.benchmarkName = benchmarkName;
    hovered = -1;
    String description = "No chart data.";
    if (dates.size() > 1) {
      int lowest = lowest();
      description =
          String.format(
              Locale.CANADA,
              "Drops from the highest value so far. The lowest point was %.1f%% on %s.",
              portfolio.get(lowest),
              dates.get(lowest));
    }
    getAccessibleContext().setAccessibleDescription(description);
    repaint();
  }

  private void hoverOver(int index) {
    if (index != hovered) {
      hovered = index;
      repaint();
    }
  }

  private int nearest(int x) {
    if (dates.size() < 2 || x < LEFT || x > getWidth() - RIGHT) {
      return -1;
    }
    int best = 0;
    for (int i = 1; i < dates.size(); i++) {
      if (Math.abs(toX(i) - x) < Math.abs(toX(best) - x)) {
        best = i;
      }
    }
    return best;
  }

  private int lowest() {
    int lowest = 0;
    for (int i = 1; i < portfolio.size(); i++) {
      if (portfolio.get(i) < portfolio.get(lowest)) {
        lowest = i;
      }
    }
    return lowest;
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    if (dates.size() < 2) {
      return;
    }
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);

    double lowestValue = -0.1;
    for (List<Double> series : List.of(portfolio, benchmark)) {
      for (double value : series) {
        lowestValue = Math.min(lowestValue, value);
      }
    }
    double step = STEPS[STEPS.length - 1];
    for (int i = STEPS.length - 1; i >= 0 && STEPS[i] * 5 >= -lowestValue; i--) {
      step = STEPS[i];
    }
    // Leaves room under the lowest point for its label.
    final double bottom = Math.floor(lowestValue * 1.18 / step) * step;

    int right = getWidth() - RIGHT;
    for (int i = 0; i * step <= -bottom + step / 2; i++) {
      int y = toY(-i * step, bottom);
      g2.setColor(i == 0 ? AppStyle.withAlpha(AppStyle.TEXT, 120) : ChartStyle.GRID);
      g2.drawLine(LEFT, y, right, y);
      String label = String.format(Locale.CANADA, step < 1 ? "%.1f%%" : "%.0f%%", -i * step + 0.0);
      ChartStyle.axisLabel(g2, label, LEFT - 8, y);
    }
    int labelY = getHeight() - BOTTOM + 13;
    String lastDate = AppStyle.dateLabel(dates.get(dates.size() - 1));
    ChartStyle.tag(g2, AppStyle.dateLabel(dates.get(0)), LEFT, labelY);
    ChartStyle.tag(g2, lastDate, right - ChartStyle.tagWidth(g2, lastDate), labelY);

    if (!benchmark.isEmpty()) {
      ChartStyle.dashedLine(g2, path(benchmark, bottom), BENCHMARK_COLOUR, 2.5f);
    }
    ChartStyle.line(g2, path(portfolio, bottom), PORTFOLIO_COLOUR, 4f);

    if (hovered >= 0) {
      paintHover(g2, bottom);
    } else {
      paintLowest(g2, bottom);
    }
    g2.dispose();
  }

  private Path2D path(List<Double> series, double bottom) {
    double[] x = new double[series.size()];
    double[] y = new double[series.size()];
    for (int i = 0; i < x.length; i++) {
      x[i] = toX(i);
      y[i] = toY(series.get(i), bottom);
    }
    return ChartStyle.curve(x, y);
  }

  /** Marks the worst drop, which is also in the table beside the chart. */
  private void paintLowest(Graphics2D g2, double bottom) {
    int index = lowest();
    if (portfolio.get(index) > -0.05) {
      return;
    }
    int x = toX(index);
    int y = toY(portfolio.get(index), bottom);
    ChartStyle.dot(g2, x, y, PORTFOLIO_COLOUR);
    String label = String.format(Locale.CANADA, "Worst drop %.1f%%", portfolio.get(index));
    int width = ChartStyle.tagWidth(g2, label);
    // Under the point, because the line only ever goes up from here.
    int labelX = Math.max(LEFT, Math.min(x - width / 2, getWidth() - RIGHT - width));
    ChartStyle.tag(g2, label, labelX, y + 13);
  }

  private void paintHover(Graphics2D g2, double bottom) {
    int x = toX(hovered);
    ChartStyle.crosshair(g2, x, TOP, getHeight() - BOTTOM);
    List<String> lines = new ArrayList<>();
    lines.add(AppStyle.dateLabel(dates.get(hovered)));
    lines.add(String.format(Locale.CANADA, "You  %.1f%%", portfolio.get(hovered)));
    if (!benchmark.isEmpty()) {
      ChartStyle.dot(g2, x, toY(benchmark.get(hovered), bottom), BENCHMARK_COLOUR);
      lines.add(String.format(Locale.CANADA, "%s  %.1f%%", benchmarkName, benchmark.get(hovered)));
    }
    ChartStyle.dot(g2, x, toY(portfolio.get(hovered), bottom), PORTFOLIO_COLOUR);
    ChartStyle.details(g2, this, x, getHeight() / 2, lines);
  }

  private int toX(int index) {
    double total = ChronoUnit.DAYS.between(dates.get(0), dates.get(dates.size() - 1));
    double passed = ChronoUnit.DAYS.between(dates.get(0), dates.get(index));
    return LEFT + (int) Math.round(passed / total * (getWidth() - LEFT - RIGHT));
  }

  private int toY(double value, double bottom) {
    return TOP + (int) Math.round(value / bottom * (getHeight() - TOP - BOTTOM));
  }
}
