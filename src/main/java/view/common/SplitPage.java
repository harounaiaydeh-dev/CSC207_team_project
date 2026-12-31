package view.common;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * A page with its main result large on the left, straight on the background, and a column of
 * bubbles on the right for the choices and the details.
 */
public class SplitPage extends PagePanel {
  /** The space between two bubbles. */
  public static final int GAP = 12;

  /** The space between a bubble and the edge of the window. */
  public static final int EDGE = 16;

  private static final int SIDE_WIDTH = 400;

  /**
   * Creates the page.
   *
   * @param main fills the left of the page
   * @param bubbles go one under the other on the right; hidden ones take no room
   */
  public SplitPage(JComponent main, List<? extends JComponent> bubbles) {
    super(new GridBagLayout());
    // The page keeps room for its scroll bar on the right, which counts as part of the edge.
    setBorder(BorderFactory.createEmptyBorder(0, EDGE, EDGE, EDGE - GUTTER));
    JPanel side = new JPanel(new GridBagLayout());
    side.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.BOTH;
    for (JComponent bubble : bubbles) {
      side.add(bubble, c);
      c.insets = new Insets(GAP, 0, 0, 0);
    }
    // Pushes the bubbles to the top when the window is taller than they are.
    c.weighty = 1;
    c.insets = new Insets(0, 0, 0, 0);
    JPanel rest = new JPanel();
    rest.setOpaque(false);
    side.add(rest, c);

    GridBagConstraints p = new GridBagConstraints();
    p.fill = GridBagConstraints.BOTH;
    p.weighty = 1;
    p.weightx = 1;
    p.insets = new Insets(0, 0, 0, GAP);
    add(new FixedWidth(main, 1), p);
    p.weightx = 0;
    p.insets = new Insets(6, 0, 0, 0);
    add(new FixedWidth(side, SIDE_WIDTH), p);
  }

  /**
   * Asks for a width of its own whatever its content would like, but keeps the content's height.
   */
  private static final class FixedWidth extends JPanel {
    private final int width;

    FixedWidth(JComponent content, int width) {
      super(new BorderLayout());
      this.width = width;
      setOpaque(false);
      add(content, BorderLayout.CENTER);
    }

    @Override
    public Dimension getPreferredSize() {
      return new Dimension(width, super.getPreferredSize().height);
    }

    @Override
    public Dimension getMinimumSize() {
      return getPreferredSize();
    }
  }
}
