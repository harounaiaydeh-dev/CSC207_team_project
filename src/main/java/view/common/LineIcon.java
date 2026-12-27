package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.Icon;

/** A short line sample (solid or dashed) used in chart legends and card titles. */
public final class LineIcon implements Icon {
  private final Color colour;
  private final boolean dashed;

  /** Creates a line sample that matches a chart line. */
  public LineIcon(Color colour, boolean dashed) {
    this.colour = colour;
    this.dashed = dashed;
  }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setColor(colour);
    g2.setStroke(
        dashed
            ? new BasicStroke(
                2.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[] {4f, 3f}, 0f)
            : new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    int mid = y + getIconHeight() / 2;
    g2.drawLine(x + 1, mid, x + getIconWidth() - 1, mid);
    g2.dispose();
  }

  @Override
  public int getIconWidth() {
    return 18;
  }

  @Override
  public int getIconHeight() {
    return 10;
  }
}
