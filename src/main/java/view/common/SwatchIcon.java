package view.common;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.Icon;

/** A small rounded colour square that marks an asset class in legends, forms and tables. */
public final class SwatchIcon implements Icon {
  private static final int SIZE = 10;
  private final Color colour;

  /** Creates a swatch of the given colour. */
  public SwatchIcon(Color colour) {
    this.colour = colour;
  }

  @Override
  public void paintIcon(Component c, Graphics g, int x, int y) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setColor(colour);
    g2.fillRoundRect(x, y, SIZE, SIZE, 5, 5);
    g2.dispose();
  }

  @Override
  public int getIconWidth() {
    return SIZE;
  }

  @Override
  public int getIconHeight() {
    return SIZE;
  }
}
