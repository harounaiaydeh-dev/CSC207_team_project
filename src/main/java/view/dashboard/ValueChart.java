package view.dashboard;

import interface_adapter.dashboard.ValueHistoryState;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import javax.swing.JPanel;
import view.common.AppStyle;
import view.common.ChartStyle;

/**
 * What the portfolio was worth over time, as one large line across the whole window, against what
 * was paid for it (a dashed line). Every trade is marked in words, and pointing at the chart shows
 * the numbers for that day.
 *
 * <p>Trades whose labels would overlap share one label with a count.
 */
class ValueChart extends JPanel {
  private static final int RIGHT = 20;
  private static final int TOP = 44;
  private static final int BOTTOM = 40;

  private ValueHistoryState state = new ValueHistoryState();

  /** Each point as a day number, so uneven gaps between dates are drawn to scale. */
  private long[] days = {};

  private int hovered = -1;
  private double low;
  private double high = 1;

  ValueChart() {
    setOpaque(false);
    setPreferredSize(new Dimension(420, 210));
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
      low = Collections.min(all);
      high = Collections.max(all);
      // A flat line is drawn through the middle.
      double margin = Math.max((high - low) * 0.04, Math.max(high * 0.005, 0.01));
      low -= margin;
      high += margin;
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
    if (last < 1 || width <= 0 || mouseX < 0 || mouseX > getWidth()) {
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
    return getWidth() - RIGHT;
  }

  private int bottom() {
    return getHeight() - BOTTOM;
  }

  private double positionOf(int index) {
    long span = days[days.length - 1] - days[0];
    return (double) (days[index] - days[0]) / span * plotWidth();
  }

  private double heightOf(double value) {
    return bottom() - (value - low) / (high - low) * (bottom() - TOP);
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    if (state.getDates().size() < 2 || plotWidth() <= 0 || bottom() <= TOP) {
      if (!state.getMessage().isBlank()) {
        int width = ChartStyle.tagWidth(g2, state.getMessage());
        ChartStyle.tag(g2, state.getMessage(), (getWidth() - width) / 2.0, getHeight() / 2.0);
      }
    } else {
      drawDates(g2);
      ChartStyle.dashedLine(
          g2, pathOf(state.getCosts()), AppStyle.withAlpha(AppStyle.SERIES_MAIN, 170), 2f);
      ChartStyle.line(g2, pathOf(state.getValues()), AppStyle.SERIES_MAIN, 4f);
      int last = days.length - 1;
      ChartStyle.dot(
          g2, positionOf(last), heightOf(state.getValues().get(last)), AppStyle.SERIES_MAIN);
      drawTrades(g2);
      if (hovered >= 0) {
        drawHover(g2);
      }
    }
    g2.dispose();
  }

  private void drawDates(Graphics2D g2) {
    double y = getHeight() - ChartStyle.TAG_HEIGHT - 6;
    String first = AppStyle.dateLabel(LocalDate.ofEpochDay(days[0]));
    String last = AppStyle.dateLabel(LocalDate.ofEpochDay(days[days.length - 1]));
    ChartStyle.tag(g2, first, 16, y);
    ChartStyle.tag(g2, last, getWidth() - ChartStyle.tagWidth(g2, last) - 2, y);
  }

  private Path2D pathOf(List<Double> series) {
    double[] x = new double[series.size()];
    double[] y = new double[series.size()];
    for (int i = 0; i < x.length; i++) {
      x[i] = positionOf(i);
      y[i] = heightOf(series.get(i));
    }
    return ChartStyle.curve(x, y);
  }

  /** Splits the trades into groups whose labels would overlap. */
  private List<List<ValueHistoryState.TradeMark>> tradeGroups(FontMetrics metrics) {
    List<List<ValueHistoryState.TradeMark>> groups = new ArrayList<>();
    double busyUntil = Double.NEGATIVE_INFINITY;
    for (ValueHistoryState.TradeMark trade : state.getTrades()) {
      double half = metrics.stringWidth(trade.getLabel()) / 2.0 + 15;
      double x = positionOf(trade.getIndex());
      if (x - half > busyUntil) {
        groups.add(new ArrayList<>());
      }
      groups.get(groups.size() - 1).add(trade);
      busyUntil = x + half;
    }
    return groups;
  }

  private void drawTrades(Graphics2D g2) {
    for (List<ValueHistoryState.TradeMark> group : tradeGroups(getFontMetrics(AppStyle.SMALL))) {
      for (ValueHistoryState.TradeMark trade : group) {
        double y = heightOf(state.getValues().get(trade.getIndex()));
        ChartStyle.dot(g2, positionOf(trade.getIndex()), y, AppStyle.SERIES_MAIN);
      }
      final String label = group.size() == 1 ? group.get(0).getLabel() : group.size() + " trades";
      final int width = ChartStyle.tagWidth(g2, label);
      double first = positionOf(group.get(0).getIndex());
      double last = positionOf(group.get(group.size() - 1).getIndex());
      double x = (first + last) / 2 - width / 2.0;
      x = Math.max(6, Math.min(x, getWidth() - width - 6));
      // Above the highest part of the line it covers, so the label never hides the line.
      double y = heightOf(state.getValues().get(group.get(0).getIndex()));
      for (int i = 0; i < days.length; i++) {
        double at = positionOf(i);
        if (at >= x - 6 && at <= x + width + 6) {
          y = Math.min(y, heightOf(state.getValues().get(i)));
        }
      }
      ChartStyle.tag(g2, label, x, Math.max(0, y - ChartStyle.TAG_HEIGHT - 12));
    }
  }

  private void drawHover(Graphics2D g2) {
    final double x = positionOf(hovered);
    final double value = state.getValues().get(hovered);
    final double cost = state.getCosts().get(hovered);
    ChartStyle.crosshair(g2, x, 0, bottom());
    ChartStyle.dot(g2, x, heightOf(cost), AppStyle.SERIES_CONTEXT);
    ChartStyle.dot(g2, x, heightOf(value), AppStyle.SERIES_MAIN);

    List<String> lines = new ArrayList<>();
    lines.add(AppStyle.withDateLabels(state.getDates().get(hovered)));
    lines.add(String.format(Locale.CANADA, "Worth  $%,.2f", value));
    lines.add(String.format(Locale.CANADA, "You paid  $%,.2f", cost));
    for (ValueHistoryState.TradeMark trade : state.getTrades()) {
      if (Math.abs(positionOf(trade.getIndex()) - x) <= 7) {
        lines.add(trade.getDescription());
      }
    }
    ChartStyle.details(g2, this, x, 0, lines);
  }
}
