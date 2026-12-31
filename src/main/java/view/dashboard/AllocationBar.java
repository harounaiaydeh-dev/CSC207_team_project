package view.dashboard;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JPanel;
import view.common.AppStyle;

/**
 * One bar split into a coloured part per asset class, as wide as its share of the portfolio. The
 * same numbers are always shown as text next to the bar, and the bar's accessible description lists
 * them, so screen readers get the information too.
 */
class AllocationBar extends JPanel {
  private static final int HEIGHT = 22;
  private static final int GAP = 3;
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
    if (percentages.isEmpty()) {
      g2.setColor(AppStyle.RAISED_HOVER);
      g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
    }
    double total = percentages.values().stream().mapToDouble(Double::doubleValue).sum();
    double room = getWidth() - GAP * (percentages.size() - 1.0);
    double x = 0;
    for (Map.Entry<String, Double> entry : percentages.entrySet()) {
      double width = total <= 0 ? 0 : Math.max(2, entry.getValue() / total * room);
      g2.setColor(AppStyle.colourFor(entry.getKey()));
      g2.fill(new RoundRectangle2D.Double(x, 0, width, getHeight(), 9, 9));
      x += width + GAP;
    }
    g2.dispose();
  }
}
