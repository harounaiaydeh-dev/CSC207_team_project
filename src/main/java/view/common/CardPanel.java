package view.common;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/** A dark bubble with rounded corners that floats on the {@link Backdrop}. */
public class CardPanel extends JPanel {
  private static final int ARC = 44;

  /** Creates an empty bubble. */
  public CardPanel(LayoutManager layout) {
    super(layout);
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setColor(AppStyle.CARD);
    g2.fillRoundRect(0, 0, getWidth(), getHeight(), ARC, ARC);
    g2.dispose();
    super.paintComponent(g);
  }
}
