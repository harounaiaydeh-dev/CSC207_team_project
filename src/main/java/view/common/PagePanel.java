package view.common;

import java.awt.Dimension;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;

/**
 * The page inside a scroll pane: as wide as the window, and as tall as the window unless the
 * content needs more room, in which case it scrolls.
 */
public class PagePanel extends JPanel implements Scrollable {
  /** Width kept free on the right for the scroll bar, whether or not it is needed. */
  public static final int GUTTER = 14;

  /** Creates an empty page. */
  public PagePanel(LayoutManager layout) {
    super(layout);
    setOpaque(false);
  }

  /** Wraps this page in a scroll pane that only scrolls vertically. */
  public JScrollPane inScrollPane() {
    JScrollPane scroll =
        new JScrollPane(
            this, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    AppTheme.styleScroll(scroll);
    return scroll;
  }

  @Override
  public Dimension getPreferredScrollableViewportSize() {
    return getPreferredSize();
  }

  @Override
  public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
    return 16;
  }

  @Override
  public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
    return Math.max(visible.height - 32, 16);
  }

  @Override
  public boolean getScrollableTracksViewportWidth() {
    return true;
  }

  @Override
  public boolean getScrollableTracksViewportHeight() {
    return getParent() != null && getParent().getHeight() > getPreferredSize().height;
  }
}
