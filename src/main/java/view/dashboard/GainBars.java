package view.dashboard;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import javax.swing.JPanel;
import view.common.AppStyle;

/**
 * Ranks the holdings by how far each is up or down since it was bought. Bars for gains go right and
 * bars for losses go left, and every bar has its number beside it.
 */
class GainBars extends JPanel {
  private static final int ROW_HEIGHT = 38;
  private static final int LABEL_WIDTH = 56;
  private static final int VALUE_WIDTH = 62;
  private static final int BAR_HEIGHT = 14;

  private Map<String, Double> gains = new LinkedHashMap<>();

  GainBars() {
    setOpaque(false);
    setGains(Map.of());
  }

  /**
   * Shows new gains.
   *
   * @param newGains ticker to its gain in percent, from the best to the worst
   */
  void setGains(Map<String, Double> newGains) {
    gains = new LinkedHashMap<>(newGains);
    getAccessibleContext()
        .setAccessibleDescription(
            gains.entrySet().stream()
                .map(entry -> entry.getKey() + " " + percent(entry.getValue()) + ".")
                .collect(Collectors.joining(" ")));
    setPreferredSize(new Dimension(170, Math.max(1, gains.size()) * ROW_HEIGHT));
    revalidate();
    repaint();
  }

  private static String percent(double gain) {
    // Avoids showing a tiny loss as "-0.0%".
    double rounded = Math.round(gain * 10) / 10.0;
    return String.format(Locale.CANADA, "%+.1f%%", rounded == 0 ? 0.0 : rounded);
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    if (gains.isEmpty()) {
      g2.setFont(AppStyle.SMALL);
      g2.setColor(AppStyle.MUTED);
      g2.drawString("Nothing to rank yet.", 0, g2.getFontMetrics().getAscent() + 6);
      g2.dispose();
      return;
    }
    double best = 0;
    double worst = 0;
    for (double gain : gains.values()) {
      best = Math.max(best, gain);
      worst = Math.min(worst, gain);
    }
    double room = Math.max(10, getWidth() - LABEL_WIDTH - VALUE_WIDTH);
    double span = Math.max(best - worst, 0.1);
    final double zero = LABEL_WIDTH + room * -worst / span;
    g2.setColor(AppStyle.FIELD_BORDER);
    g2.fill(new Rectangle2D.Double(zero - 0.5, 2, 1, gains.size() * ROW_HEIGHT - 4));

    int top = 0;
    for (Map.Entry<String, Double> entry : gains.entrySet()) {
      final double gain = entry.getValue();
      final int middle = top + ROW_HEIGHT / 2;
      double length = Math.max(1.5, Math.abs(gain) / span * room);
      boolean up = gain >= 0;
      g2.setColor(up ? AppStyle.SUCCESS_TEXT : AppStyle.ERROR_TEXT);
      g2.fill(
          new RoundRectangle2D.Double(
              up ? zero : zero - length, middle - BAR_HEIGHT / 2.0, length, BAR_HEIGHT, 7, 7));

      String value = percent(gain);
      g2.setFont(AppStyle.NUMBER);
      FontMetrics metrics = g2.getFontMetrics();
      int baseline = middle + (metrics.getAscent() - metrics.getDescent()) / 2;
      g2.drawString(value, getWidth() - metrics.stringWidth(value) - 2, baseline);
      g2.setFont(AppStyle.BASE_BOLD);
      g2.setColor(AppStyle.TEXT);
      g2.drawString(entry.getKey(), 0, baseline);
      top += ROW_HEIGHT;
    }
    g2.dispose();
  }
}
