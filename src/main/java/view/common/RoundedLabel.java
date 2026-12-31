package view.common;

import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.BorderFactory;
import javax.swing.JLabel;

/** A label with a rounded, coloured background, used for message banners and small badges. */
public class RoundedLabel extends JLabel {
  private static final int ARC = 24;

  private RoundedLabel(int verticalPadding, int horizontalPadding) {
    super(" ");
    setOpaque(false);
    setBorder(
        BorderFactory.createEmptyBorder(
            verticalPadding, horizontalPadding, verticalPadding, horizontalPadding));
  }

  /** Creates a full-width message banner. */
  public static RoundedLabel banner() {
    RoundedLabel label = new RoundedLabel(10, 14);
    label.setFont(AppStyle.BASE);
    return label;
  }

  /** Creates a small badge for a word or a number. */
  public static RoundedLabel badge() {
    RoundedLabel label = new RoundedLabel(5, 12);
    label.setFont(AppStyle.SMALL_BOLD);
    return label;
  }

  @Override
  protected void paintComponent(Graphics g) {
    if (!getText().isBlank()) {
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      g2.setColor(getBackground());
      int arc = Math.min(ARC, getHeight());
      g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
      g2.dispose();
    }
    super.paintComponent(g);
  }
}
