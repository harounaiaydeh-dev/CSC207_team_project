package view.dashboard;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JPanel;
import view.common.AppStyle;

/**
 * A row of thin ticks, coloured by asset class in proportion to its share of the portfolio. The
 * same numbers are always shown as text next to the bar, and the bar's accessible description lists
 * them, so screen readers get the information too.
 */
class AllocationBar extends JPanel {
  private static final int HEIGHT = 36;
  private static final int TICK_WIDTH = 4;
  private static final int TICK_PITCH = 7;
  private Map<String, Double> percentages = new LinkedHashMap<>();

  AllocationBar() {
    setOpaque(false);
    setPreferredSize(new Dimension(240, HEIGHT));
    setMinimumSize(new Dimension(80, HEIGHT));
  }

  /**
   * Shows a new allocation.
   *
   * @param newPercentages asset class name to its share from 0 to 100
   */
  void setPercentages(Map<String, Double> newPercentages) {
    percentages = new LinkedHashMap<>(newPercentages);
    StringBuilder description = new StringBuilder("Allocation: ");
    if (percentages.isEmpty()) {
      description.append("no holdings");
    }
    for (Map.Entry<String, Double> entry : percentages.entrySet()) {
      description
          .append(AppStyle.assetClassName(entry.getKey()))
          .append(' ')
          .append(String.format("%.1f%%", entry.getValue()))
          .append(". ");
    }
    getAccessibleContext().setAccessibleDescription(description.toString().trim());
    setToolTipText(description.toString().trim());
    repaint();
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    int ticks = Math.max(1, getWidth() / TICK_PITCH);
    double pitch = (double) getWidth() / ticks;
    for (int i = 0; i < ticks; i++) {
      // Each tick stands for the share of the portfolio at its middle.
      g2.setColor(colourAt((i + 0.5) * 100 / ticks));
      g2.fill(
          new RoundRectangle2D.Double(
              i * pitch, 0, TICK_WIDTH, getHeight(), TICK_WIDTH, TICK_WIDTH));
    }
    g2.dispose();
  }

  private Color colourAt(double percent) {
    double covered = 0;
    Color colour = AppStyle.RAISED_HOVER;
    for (Map.Entry<String, Double> entry : percentages.entrySet()) {
      covered += entry.getValue();
      colour = AppStyle.colourFor(entry.getKey());
      if (percent <= covered) {
        break;
      }
    }
    return colour;
  }
}
