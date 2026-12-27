package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;

/**
 * A rounded button that looks the same on every operating system. A primary button is filled with
 * the accent colour; a secondary one is dark with a thin outline.
 */
public class StyledButton extends JButton {
  private static final int ARC = 20;
  private boolean primary;

  /**
   * Creates a button.
   *
   * @param text the button's label
   * @param primary true for a filled accent button, false for an outlined one
   */
  public StyledButton(String text, boolean primary) {
    super(text);
    this.primary = primary;
    AppStyle.makeFlat(this);
    setFont(AppStyle.BASE_BOLD);
    setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
    setEnabled(true);
  }

  /**
   * Switches between the filled and the outlined look, e.g. to mark the selected one of two toggle
   * buttons.
   *
   * @param primary true for the filled look
   */
  public void setPrimary(boolean primary) {
    this.primary = primary;
    setEnabled(isEnabled());
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    if (enabled) {
      setForeground(primary ? AppStyle.ON_ACCENT : AppStyle.TEXT);
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    } else {
      setForeground(AppStyle.DISABLED_TEXT);
      setCursor(Cursor.getDefaultCursor());
    }
    repaint();
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setColor(backgroundColour());
    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
    if (!primary) {
      g2.setColor(isEnabled() ? AppStyle.FIELD_BORDER : AppStyle.CARD_BORDER);
      g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
    }
    if (isEnabled() && isFocusOwner()) {
      g2.setColor(primary ? AppStyle.TEXT : AppStyle.ACCENT);
      g2.setStroke(new BasicStroke(2f));
      g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, ARC - 2, ARC - 2);
    }
    g2.dispose();
    super.paintComponent(g);
  }

  private Color backgroundColour() {
    if (!isEnabled()) {
      return AppStyle.DISABLED_BACKGROUND;
    }
    if (getModel().isPressed()) {
      return primary ? AppStyle.ACCENT_DARK : AppStyle.CARD;
    }
    if (getModel().isRollover()) {
      return primary ? AppStyle.ACCENT_HOVER : AppStyle.RAISED_HOVER;
    }
    return primary ? AppStyle.ACCENT : AppStyle.RAISED;
  }
}
