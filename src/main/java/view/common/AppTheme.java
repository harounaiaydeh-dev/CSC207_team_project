package view.common;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.metal.MetalLookAndFeel;

/**
 * Gives the parts of Swing the app does not draw itself (dialogs, tooltips, scroll bars) the same
 * dark look as the screens.
 */
public final class AppTheme {
  private AppTheme() {}

  /** Applies the theme. Call this once, before any window is created. */
  public static void install() {
    System.setProperty("awt.useSystemAAFontSettings", "on");
    System.setProperty("swing.aatext", "true");
    // Plain (not bold) text in Java's default look, matching every screen.
    UIManager.put("swing.boldMetal", Boolean.FALSE);
    try {
      // The same base look everywhere: macOS would otherwise mix light native controls in.
      UIManager.setLookAndFeel(new MetalLookAndFeel());
    } catch (UnsupportedLookAndFeelException e) {
      // Metal ships with Java and is always supported; if not, the default look stays.
    }
    for (String part : new String[] {"Panel", "OptionPane", "RootPane"}) {
      UIManager.put(part + ".background", AppStyle.CARD);
    }
    UIManager.put("OptionPane.messageForeground", AppStyle.TEXT);
    UIManager.put("OptionPane.messageFont", AppStyle.BASE);
    UIManager.put("OptionPane.buttonFont", AppStyle.BASE_BOLD);
    UIManager.put("Button.background", AppStyle.RAISED);
    UIManager.put("Button.foreground", AppStyle.TEXT);
    UIManager.put("Button.select", AppStyle.RAISED_HOVER);
    UIManager.put("Button.focus", AppStyle.ACCENT);
    UIManager.put("Button.gradient", null);
    UIManager.put(
        "Button.border",
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppStyle.FIELD_BORDER),
            BorderFactory.createEmptyBorder(7, 16, 7, 16)));
    UIManager.put("ToolTip.background", AppStyle.RAISED);
    UIManager.put("ToolTip.foreground", AppStyle.TEXT);
    UIManager.put("ToolTip.font", AppStyle.SMALL.deriveFont(Font.PLAIN));
    UIManager.put(
        "ToolTip.border",
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(AppStyle.FIELD_BORDER),
            BorderFactory.createEmptyBorder(5, 8, 5, 8)));
  }

  /** Gives a scroll pane thin, rounded scroll bars and removes its border. */
  public static void styleScroll(JScrollPane scroll) {
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    for (JScrollBar bar :
        new JScrollBar[] {scroll.getVerticalScrollBar(), scroll.getHorizontalScrollBar()}) {
      bar.setUI(new SlimScrollBarUi());
      bar.setOpaque(false);
      bar.setUnitIncrement(16);
    }
    scroll.getVerticalScrollBar().setPreferredSize(new Dimension(SlimScrollBarUi.THICKNESS, 0));
    scroll.getHorizontalScrollBar().setPreferredSize(new Dimension(0, SlimScrollBarUi.THICKNESS));
    // The corner beside a table's header would otherwise be a light square.
    scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, null);
  }

  /** A scroll bar with no arrows and no visible track. */
  private static final class SlimScrollBarUi extends BasicScrollBarUI {
    static final int THICKNESS = PagePanel.GUTTER;
    private static final int BAR = 6;

    @Override
    protected JButton createDecreaseButton(int orientation) {
      return noButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
      return noButton();
    }

    private static JButton noButton() {
      JButton button = new JButton();
      button.setPreferredSize(new Dimension(0, 0));
      button.setMinimumSize(new Dimension(0, 0));
      button.setMaximumSize(new Dimension(0, 0));
      button.setMargin(new Insets(0, 0, 0, 0));
      button.setFocusable(false);
      return button;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent component, Rectangle bounds) {
      // Nothing: the page shows through.
    }

    @Override
    protected void paintThumb(Graphics g, JComponent component, Rectangle bounds) {
      if (bounds.isEmpty()
          || scrollbar.getVisibleAmount() >= scrollbar.getMaximum() - scrollbar.getMinimum()) {
        return;
      }
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      Color thumb = isDragging || isThumbRollover() ? AppStyle.MUTED : AppStyle.FIELD_BORDER;
      g2.setColor(thumb);
      // The bar hugs the outer edge, leaving a gap beside the page.
      boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
      int x = vertical ? bounds.x + bounds.width - BAR : bounds.x;
      int y = vertical ? bounds.y : bounds.y + bounds.height - BAR;
      g2.fillRoundRect(
          x, y, vertical ? BAR : bounds.width, vertical ? bounds.height : BAR, BAR, BAR);
      g2.dispose();
    }
  }
}
