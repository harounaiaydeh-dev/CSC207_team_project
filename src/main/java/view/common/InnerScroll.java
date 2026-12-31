package view.common;

import java.awt.event.MouseWheelEvent;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * A scroll pane inside a page that scrolls too. Once its own content cannot move any further, the
 * mouse wheel moves the page, so the pointer never gets stuck over a list.
 */
public class InnerScroll extends JScrollPane {
  /** Wraps the content, which scrolls vertically only. */
  public InnerScroll(JComponent content) {
    super(
        content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    AppTheme.styleScroll(this);
  }

  @Override
  protected void processMouseWheelEvent(MouseWheelEvent e) {
    if (canMove(e.getWheelRotation()) || getParent() == null) {
      super.processMouseWheelEvent(e);
      return;
    }
    getParent().dispatchEvent(SwingUtilities.convertMouseEvent(this, e, getParent()));
  }

  /** Returns whether there is more to see in the wheel's direction. */
  boolean canMove(int direction) {
    JScrollBar bar = getVerticalScrollBar();
    return direction < 0
        ? bar.getValue() > bar.getMinimum()
        : bar.getValue() + bar.getVisibleAmount() < bar.getMaximum();
  }
}
