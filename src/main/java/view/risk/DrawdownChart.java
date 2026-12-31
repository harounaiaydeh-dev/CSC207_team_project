package view.risk;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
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

/**
 * Shows how far below its best value so far the portfolio was over time, next to a market index. A
 * line at 0% means a new high; the lowest point of the portfolio is labelled with its value.
 */
class DrawdownChart extends JPanel {
  static final Color PORTFOLIO_COLOUR = AppStyle.SERIES_MAIN;
  static final Color BENCHMARK_COLOUR = AppStyle.SERIES_COMPARE;

  private static final int LEFT = 56;
  private static final int RIGHT = 16;
  private static final int TOP = 16;
  private static final int BOTTOM = 30;
  private static final double[] STEPS = {0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 25};

  private List<LocalDate> dates = List.of();
  private List<Double> portfolio = List.of();
  private List<Double> benchmark = List.of();
  private String benchmarkName = "";
  private int hovered = -1;

  DrawdownChart() {
    setOpaque(false);
    setPreferredSize(new Dimension(640, 230));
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
    g2.setFont(AppStyle.SMALL);
    final FontMetrics metrics = g2.getFontMetrics();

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
      g2.setColor(i == 0 ? AppStyle.FIELD_BORDER : AppStyle.CARD_BORDER);
      g2.drawLine(LEFT, y, right, y);
      String label = String.format(Locale.CANADA, step < 1 ? "%.1f%%" : "%.0f%%", -i * step + 0.0);
      g2.setColor(AppStyle.MUTED);
      g2.drawString(label, LEFT - 8 - metrics.stringWidth(label), y + metrics.getAscent() / 2 - 1);
    }
    int labelY = getHeight() - BOTTOM + metrics.getAscent() + 8;
    String lastDate = AppStyle.dateLabel(dates.get(dates.size() - 1));
    g2.drawString(AppStyle.dateLabel(dates.get(0)), LEFT, labelY);
    g2.drawString(lastDate, right - metrics.stringWidth(lastDate), labelY);

    Path2D area = path(portfolio, bottom);
    area.lineTo(right, toY(0, bottom));
    area.lineTo(LEFT, toY(0, bottom));
    area.closePath();
    g2.setColor(AppStyle.withAlpha(PORTFOLIO_COLOUR, 46));
    g2.fill(area);
    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    if (!benchmark.isEmpty()) {
      g2.setColor(BENCHMARK_COLOUR);
      g2.draw(path(benchmark, bottom));
    }
    g2.setColor(PORTFOLIO_COLOUR);
    g2.draw(path(portfolio, bottom));

    if (hovered >= 0) {
      paintHover(g2, bottom);
    } else {
      paintLowest(g2, bottom);
    }
    g2.dispose();
  }

  private Path2D path(List<Double> series, double bottom) {
    Path2D path = new Path2D.Double();
    path.moveTo(toX(0), toY(series.get(0), bottom));
    for (int i = 1; i < series.size(); i++) {
      path.lineTo(toX(i), toY(series.get(i), bottom));
    }
    return path;
  }

  /** Marks the worst drop, which is the number on the card above. */
  private void paintLowest(Graphics2D g2, double bottom) {
    int index = lowest();
    if (portfolio.get(index) > -0.05) {
      return;
    }
    int x = toX(index);
    int y = toY(portfolio.get(index), bottom);
    paintDot(g2, x, y, PORTFOLIO_COLOUR);
    String label = String.format(Locale.CANADA, "Worst drop %.1f%%", portfolio.get(index));
    g2.setFont(AppStyle.SMALL_BOLD);
    int width = g2.getFontMetrics().stringWidth(label);
    // Under the point, because the line only ever goes up from here.
    int labelX = Math.max(LEFT, Math.min(x - width / 2, getWidth() - RIGHT - 7 - width));
    // The index's line can pass behind the label, so it is drawn as a tag in front of it.
    g2.setColor(AppStyle.RAISED);
    g2.fillRoundRect(labelX - 7, y + 10, width + 14, 20, 8, 8);
    g2.setStroke(new BasicStroke(1f));
    g2.setColor(AppStyle.FIELD_BORDER);
    g2.drawRoundRect(labelX - 7, y + 10, width + 14, 20, 8, 8);
    g2.setColor(AppStyle.TEXT);
    g2.drawString(label, labelX, y + 24);
  }

  private void paintHover(Graphics2D g2, double bottom) {
    int x = toX(hovered);
    g2.setStroke(new BasicStroke(1f));
    g2.setColor(AppStyle.MUTED);
    g2.drawLine(x, TOP, x, getHeight() - BOTTOM);
    List<String> lines = new ArrayList<>();
    lines.add(AppStyle.dateLabel(dates.get(hovered)));
    lines.add(String.format(Locale.CANADA, "Your portfolio %.1f%%", portfolio.get(hovered)));
    if (!benchmark.isEmpty()) {
      paintDot(g2, x, toY(benchmark.get(hovered), bottom), BENCHMARK_COLOUR);
      lines.add(String.format(Locale.CANADA, "%s %.1f%%", benchmarkName, benchmark.get(hovered)));
    }
    paintDot(g2, x, toY(portfolio.get(hovered), bottom), PORTFOLIO_COLOUR);

    FontMetrics metrics = g2.getFontMetrics();
    int width = lines.stream().mapToInt(metrics::stringWidth).max().orElse(0) + 24;
    int height = lines.size() * 18 + 14;
    int boxX = x + 12 + width > getWidth() - RIGHT ? x - 12 - width : x + 12;
    int boxY = getHeight() - BOTTOM - height - 6;
    g2.setColor(AppStyle.RAISED);
    g2.fillRoundRect(boxX, boxY, width, height, 14, 14);
    g2.setColor(AppStyle.FIELD_BORDER);
    g2.drawRoundRect(boxX, boxY, width, height, 14, 14);
    for (int i = 0; i < lines.size(); i++) {
      g2.setColor(i == 0 ? AppStyle.MUTED : AppStyle.TEXT);
      g2.drawString(lines.get(i), boxX + 12, boxY + 8 + metrics.getAscent() + i * 18);
    }
  }

  private static void paintDot(Graphics2D g2, int x, int y, Color colour) {
    g2.setColor(AppStyle.CARD);
    g2.fillOval(x - 6, y - 6, 12, 12);
    g2.setColor(colour);
    g2.fillOval(x - 4, y - 4, 8, 8);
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
