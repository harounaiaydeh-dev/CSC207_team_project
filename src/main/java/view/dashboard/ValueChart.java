package view.dashboard;

import interface_adapter.dashboard.ValueHistoryState;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import view.common.AppStyle;

/**
 * A chart of what the portfolio was worth over time (a glowing line) against what was paid for it
 * (a dashed line), with a pin for every trade. Pointing at it shows the numbers for that day.
 *
 * <p>Pins carry a letter (B, S, D or W) as well as being green or red, and pins that would overlap
 * are drawn as one with a count.
 */
class ValueChart extends JPanel {
  private static final int LEFT = 58;
  private static final int RIGHT = 14;
  private static final int TOP = 34;
  private static final int BOTTOM = 28;
  private static final int GRID_LINES = 4;
  private static final int PIN_SIZE = 18;

  private ValueHistoryState state = new ValueHistoryState();

  /** Each point as a day number, so uneven gaps between dates are drawn to scale. */
  private long[] days = {};

  private int hovered = -1;
  private double low;
  private double high;
  private double step = 1;

  ValueChart() {
    setOpaque(false);
    setPreferredSize(new Dimension(420, 230));
    setMinimumSize(new Dimension(240, 160));
    getAccessibleContext().setAccessibleName("Portfolio value over time");
    MouseAdapter pointer =
        new MouseAdapter() {
          @Override
          public void mouseMoved(MouseEvent e) {
            setHovered(indexAt(e.getX()));
          }

          @Override
          public void mouseExited(MouseEvent e) {
            setHovered(-1);
          }
        };
    addMouseListener(pointer);
    addMouseMotionListener(pointer);
  }

  /** Shows new data, or the state's message when there is none. */
  void setState(ValueHistoryState newState) {
    state = newState;
    hovered = -1;
    days = state.getDates().stream().mapToLong(d -> LocalDate.parse(d).toEpochDay()).toArray();
    List<Double> all = new ArrayList<>(state.getValues());
    all.addAll(state.getCosts());
    if (!all.isEmpty()) {
      double min = Collections.min(all);
      double max = Collections.max(all);
      step = niceStep((max - min) / GRID_LINES, max);
      low = Math.max(0, Math.floor(min / step) * step);
      high = Math.ceil(max / step) * step;
      if (high <= low) {
        high = low + step;
      }
    }
    getAccessibleContext().setAccessibleDescription(describe());
    repaint();
  }

  private String describe() {
    List<String> dates = state.getDates();
    if (dates.isEmpty()) {
      return state.getMessage();
    }
    int last = dates.size() - 1;
    return String.format(
        Locale.CANADA,
        "Portfolio value from %s to %s: $%,.2f at the start, $%,.2f at the end, with %d trades.",
        dates.get(0),
        dates.get(last),
        state.getValues().get(0),
        state.getValues().get(last),
        state.getTrades().size());
  }

  private void setHovered(int index) {
    if (index != hovered) {
      hovered = index;
      repaint();
    }
  }

  private int indexAt(int mouseX) {
    int last = state.getDates().size() - 1;
    int width = plotWidth();
    if (last < 1 || width <= 0 || mouseX < LEFT - 6 || mouseX > LEFT + width + 6) {
      return -1;
    }
    int nearest = 0;
    for (int i = 1; i <= last; i++) {
      if (Math.abs(positionOf(i) - mouseX) < Math.abs(positionOf(nearest) - mouseX)) {
        nearest = i;
      }
    }
    return nearest;
  }

  private int plotWidth() {
    return getWidth() - LEFT - RIGHT;
  }

  private int bottom() {
    return getHeight() - BOTTOM;
  }

  private double positionOf(int index) {
    long span = days[days.length - 1] - days[0];
    return LEFT + (double) (days[index] - days[0]) / span * plotWidth();
  }

  private double heightOf(double value) {
    return bottom() - (value - low) / (high - low) * (bottom() - TOP);
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setFont(AppStyle.SMALL);
    if (state.getDates().size() < 2 || plotWidth() <= 0 || bottom() <= TOP) {
      FontMetrics metrics = g2.getFontMetrics();
      String message = state.getMessage();
      g2.setColor(AppStyle.MUTED);
      g2.drawString(message, (getWidth() - metrics.stringWidth(message)) / 2, getHeight() / 2);
    } else {
      drawAxes(g2);
      drawLines(g2);
      drawPins(g2);
      if (hovered >= 0) {
        drawHover(g2);
      }
    }
    g2.dispose();
  }

  private void drawAxes(Graphics2D g2) {
    FontMetrics metrics = g2.getFontMetrics();
    for (double value = low; value <= high + step / 2; value += step) {
      int y = (int) Math.round(heightOf(value));
      g2.setColor(AppStyle.CARD_BORDER);
      g2.drawLine(LEFT, y, LEFT + plotWidth(), y);
      String label = axisLabel(value, step, high);
      g2.setColor(AppStyle.MUTED);
      g2.drawString(label, LEFT - 10 - metrics.stringWidth(label), y + 4);
    }
    long span = days[days.length - 1] - days[0];
    long[] labelled = span < 4 ? new long[] {0, span} : new long[] {0, span / 2, span};
    for (long day : labelled) {
      String label = AppStyle.dateLabel(LocalDate.ofEpochDay(days[0] + day));
      int width = metrics.stringWidth(label);
      double x = LEFT + (double) day / span * plotWidth() - width / 2.0;
      x = Math.max(LEFT, Math.min(x, LEFT + plotWidth() - width));
      g2.drawString(label, (float) x, getHeight() - 8);
    }
  }

  private void drawLines(Graphics2D g2) {
    Path2D line = pathOf(state.getValues());
    Path2D area = new Path2D.Double(line);
    area.lineTo(LEFT + plotWidth(), bottom());
    area.lineTo(LEFT, bottom());
    area.closePath();
    g2.setPaint(
        new GradientPaint(
            0,
            TOP,
            AppStyle.withAlpha(AppStyle.SERIES_MAIN, 135),
            0,
            bottom(),
            AppStyle.withAlpha(AppStyle.GLOW, 12)));
    g2.fill(area);

    g2.setColor(AppStyle.SERIES_CONTEXT);
    g2.setStroke(
        new BasicStroke(
            1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[] {6f, 4f}, 0f));
    g2.draw(pathOf(state.getCosts()));

    g2.setColor(AppStyle.SERIES_MAIN);
    g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g2.draw(line);
    int last = state.getValues().size() - 1;
    drawDot(g2, positionOf(last), heightOf(state.getValues().get(last)), AppStyle.SERIES_MAIN);
  }

  private Path2D pathOf(List<Double> series) {
    Path2D path = new Path2D.Double();
    for (int i = 0; i < series.size(); i++) {
      if (i == 0) {
        path.moveTo(positionOf(i), heightOf(series.get(i)));
      } else {
        path.lineTo(positionOf(i), heightOf(series.get(i)));
      }
    }
    return path;
  }

  private static void drawDot(Graphics2D g2, double x, double y, Color colour) {
    g2.setColor(AppStyle.CARD);
    g2.fill(new Ellipse2D.Double(x - 6, y - 6, 12, 12));
    g2.setColor(colour);
    g2.fill(new Ellipse2D.Double(x - 4, y - 4, 8, 8));
  }

  /** Splits the trades into groups whose pins would overlap. */
  private List<List<ValueHistoryState.TradeMark>> pinGroups() {
    List<List<ValueHistoryState.TradeMark>> groups = new ArrayList<>();
    double groupStart = Double.NEGATIVE_INFINITY;
    for (ValueHistoryState.TradeMark trade : state.getTrades()) {
      double x = positionOf(trade.getIndex());
      if (x - groupStart > PIN_SIZE) {
        groups.add(new ArrayList<>());
        groupStart = x;
      }
      groups.get(groups.size() - 1).add(trade);
    }
    return groups;
  }

  private void drawPins(Graphics2D g2) {
    g2.setFont(AppStyle.SMALL_BOLD.deriveFont(10f));
    FontMetrics metrics = g2.getFontMetrics();
    for (List<ValueHistoryState.TradeMark> group : pinGroups()) {
      final ValueHistoryState.TradeMark first = group.get(0);
      final boolean mixed = group.stream().anyMatch(trade -> trade.isBuy() != first.isBuy());
      Color colour = first.isBuy() ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT;
      if (mixed) {
        colour = AppStyle.TEXT;
      }
      final double x = positionOf(first.getIndex());
      final double lineY = heightOf(state.getValues().get(first.getIndex()));
      final double pinY = Math.max(PIN_SIZE / 2.0 + 1, lineY - 26);
      g2.setColor(AppStyle.withAlpha(colour, 150));
      g2.setStroke(new BasicStroke(1f));
      g2.draw(new Line2D.Double(x, pinY, x, lineY));
      g2.setColor(AppStyle.CARD);
      double ring = PIN_SIZE + 4;
      g2.fill(new Ellipse2D.Double(x - ring / 2, pinY - ring / 2, ring, ring));
      g2.setColor(colour);
      g2.fill(new Ellipse2D.Double(x - PIN_SIZE / 2.0, pinY - PIN_SIZE / 2.0, PIN_SIZE, PIN_SIZE));
      String text = group.size() == 1 ? first.getLetter() : String.valueOf(group.size());
      g2.setColor(AppStyle.PAGE);
      g2.drawString(text, (float) (x - metrics.stringWidth(text) / 2.0), (float) (pinY + 3.7));
    }
  }

  private void drawHover(Graphics2D g2) {
    final double x = positionOf(hovered);
    final double value = state.getValues().get(hovered);
    final double cost = state.getCosts().get(hovered);
    g2.setColor(AppStyle.MUTED);
    g2.setStroke(new BasicStroke(1f));
    g2.draw(new Line2D.Double(x, TOP, x, bottom()));
    drawDot(g2, x, heightOf(cost), AppStyle.SERIES_CONTEXT);
    drawDot(g2, x, heightOf(value), AppStyle.SERIES_MAIN);

    List<String> lines = new ArrayList<>();
    lines.add(AppStyle.withDateLabels(state.getDates().get(hovered)));
    lines.add(String.format(Locale.CANADA, "Value  $%,.2f", value));
    lines.add(String.format(Locale.CANADA, "Paid  $%,.2f", cost));
    for (List<ValueHistoryState.TradeMark> group : pinGroups()) {
      if (Math.abs(positionOf(group.get(0).getIndex()) - x) <= PIN_SIZE / 2.0) {
        for (ValueHistoryState.TradeMark trade : group) {
          lines.add(trade.getDescription());
        }
      }
    }

    g2.setFont(AppStyle.SMALL);
    FontMetrics metrics = g2.getFontMetrics();
    int width = 0;
    for (String line : lines) {
      width = Math.max(width, g2.getFontMetrics(AppStyle.SMALL_BOLD).stringWidth(line));
    }
    width += 24;
    int height = lines.size() * (metrics.getHeight() + 2) + 16;
    int boxX = (int) (x + 14 + width > getWidth() ? x - 14 - width : x + 14);
    int boxY = Math.max(0, Math.min(TOP, getHeight() - height));
    g2.setColor(AppStyle.RAISED);
    g2.fillRoundRect(boxX, boxY, width, height, 16, 16);
    g2.setColor(AppStyle.FIELD_BORDER);
    g2.drawRoundRect(boxX, boxY, width, height, 16, 16);
    int y = boxY + 9 + metrics.getAscent();
    for (int i = 0; i < lines.size(); i++) {
      g2.setFont(i == 1 ? AppStyle.SMALL_BOLD : AppStyle.SMALL);
      g2.setColor(i == 0 ? AppStyle.MUTED : AppStyle.TEXT);
      g2.drawString(lines.get(i), boxX + 12, y);
      y += metrics.getHeight() + 2;
    }
  }

  /** Rounds the gap between grid lines up to 1, 2, 2.5 or 5 times a power of ten. */
  private static double niceStep(double raw, double max) {
    // A flat line still needs a sensible scale around it.
    double gap = Math.max(raw, Math.max(max * 0.005, 0.01));
    double power = Math.pow(10, Math.floor(Math.log10(gap)));
    for (double factor : new double[] {1, 2, 2.5, 5}) {
      if (gap <= factor * power * 1.0001) {
        return factor * power;
      }
    }
    return 10 * power;
  }

  /** Formats an axis value in the units of the highest one, e.g. "$950", "$12.5K" or "$1.25M". */
  static String axisLabel(double value, double step, double highest) {
    double unit = 1;
    String suffix = "";
    if (highest >= 1_000_000) {
      unit = 1_000_000;
      suffix = "M";
    } else if (highest >= 10_000) {
      unit = 1_000;
      suffix = "K";
    }
    double shownStep = step / unit;
    int decimals = 0;
    while (decimals < 3 && Math.abs(shownStep - Math.rint(shownStep)) > 1e-6) {
      shownStep *= 10;
      decimals++;
    }
    return String.format(Locale.CANADA, "$%,." + decimals + "f%s", value / unit, suffix);
  }
}
