package view.dashboard;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JLabel;
import view.common.AppStyle;
import view.common.SwatchIcon;

/** One row of the allocation list: a colour, a name on the left and its share on the right. */
class MixLabel extends JLabel {
  private final String name;
  private final String share;

  /** Creates the row; screen readers get it as one phrase, e.g. "Stocks 49.8%". */
  MixLabel(String name, String share, Color colour) {
    super(name + " " + share, new SwatchIcon(colour), LEADING);
    this.name = name;
    this.share = share;
    setFont(AppStyle.BASE);
    setForeground(AppStyle.TEXT);
  }

  @Override
  public Dimension getPreferredSize() {
    return new Dimension(super.getPreferredSize().width + 20, 23);
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    FontMetrics metrics = g2.getFontMetrics(AppStyle.BASE);
    final int baseline = (getHeight() + metrics.getAscent() - metrics.getDescent()) / 2;
    getIcon().paintIcon(this, g2, 0, (getHeight() - getIcon().getIconHeight()) / 2);
    g2.setColor(getForeground());
    g2.setFont(AppStyle.BASE);
    g2.drawString(name, getIcon().getIconWidth() + 9, baseline);
    g2.setFont(AppStyle.NUMBER);
    int width = g2.getFontMetrics().stringWidth(share);
    g2.drawString(share, getWidth() - width - 2, baseline);
    g2.dispose();
  }
}
