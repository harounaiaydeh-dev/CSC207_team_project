package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;
import java.util.function.Function;
import javax.accessibility.Accessible;
import javax.swing.AbstractAction;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.plaf.ComboBoxUI;
import javax.swing.plaf.basic.BasicComboBoxEditor;

/**
 * A choice between a few options, shown side by side in one rounded bar with the selected one
 * highlighted. It is a drop-down in every other way (same model, same events), so it can replace
 * one wherever all the options fit on screen. The left and right arrow keys move the selection.
 */
public class SegmentedBox extends JComboBox<String> {
  private static final int SEGMENT_PADDING = 14;
  private static final int INSET = 3;
  private Function<String, Color> highlight = item -> null;

  /** Creates the control with the given options; the first one is selected. */
  public SegmentedBox(String... items) {
    super(items);
    setFont(AppStyle.SMALL_BOLD);
    setOpaque(false);
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  }

  /**
   * Chooses the selected option's fill, e.g. green for BUY and red for SELL. Options without a
   * colour of their own use a neutral grey.
   *
   * @param highlight returns an option's colour, or null for the neutral one
   */
  public void setHighlight(Function<String, Color> highlight) {
    this.highlight = highlight;
    repaint();
  }

  @Override
  public void updateUI() {
    setUI(new SegmentedUi());
  }

  /** Returns the option under a horizontal position, or -1 if there are no options. */
  int indexAt(int x) {
    int count = getItemCount();
    return count == 0 ? -1 : Math.max(0, Math.min(count - 1, x * count / Math.max(1, getWidth())));
  }

  /** "BUY" is shown as "Buy"; short labels such as "3M" are left alone. */
  private static String display(String item) {
    boolean word = item.length() > 2 && item.chars().allMatch(Character::isLetter);
    return word
        ? item.substring(0, 1).toUpperCase(Locale.ROOT) + item.substring(1).toLowerCase(Locale.ROOT)
        : item;
  }

  /** Draws the segments and turns clicks and arrow keys into selections. */
  private static final class SegmentedUi extends ComboBoxUI {
    private final MouseAdapter clicks =
        new MouseAdapter() {
          @Override
          public void mousePressed(MouseEvent e) {
            SegmentedBox box = (SegmentedBox) e.getComponent();
            if (box.isEnabled() && SwingUtilities.isLeftMouseButton(e)) {
              box.requestFocusInWindow();
              box.setSelectedIndex(box.indexAt(e.getX()));
            }
          }
        };
    private final FocusListener focus =
        new FocusListener() {
          @Override
          public void focusGained(FocusEvent e) {
            e.getComponent().repaint();
          }

          @Override
          public void focusLost(FocusEvent e) {
            e.getComponent().repaint();
          }
        };

    @Override
    public void installUI(JComponent component) {
      final SegmentedBox box = (SegmentedBox) component;
      box.setFocusable(true);
      // Never shown, but some Java versions update the editor on every selection.
      box.setEditor(new BasicComboBoxEditor());
      box.addMouseListener(clicks);
      box.addFocusListener(focus);
      box.addItemListener(e -> box.repaint());
      bind(box, "LEFT", -1);
      bind(box, "RIGHT", 1);
    }

    @Override
    public void uninstallUI(JComponent component) {
      component.removeMouseListener(clicks);
      component.removeFocusListener(focus);
    }

    private static void bind(SegmentedBox box, String key, int step) {
      box.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), "segment" + key);
      box.getActionMap()
          .put(
              "segment" + key,
              new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                  int next = box.getSelectedIndex() + step;
                  if (box.isEnabled() && next >= 0 && next < box.getItemCount()) {
                    box.setSelectedIndex(next);
                  }
                }
              });
    }

    @Override
    public Dimension getPreferredSize(JComponent component) {
      SegmentedBox box = (SegmentedBox) component;
      FontMetrics metrics = box.getFontMetrics(AppStyle.SMALL_BOLD);
      int widest = 0;
      for (int i = 0; i < box.getItemCount(); i++) {
        widest = Math.max(widest, metrics.stringWidth(display(box.getItemAt(i))));
      }
      return new Dimension(
          Math.max(1, box.getItemCount()) * (widest + 2 * SEGMENT_PADDING),
          metrics.getHeight() + 16);
    }

    @Override
    public Dimension getMinimumSize(JComponent component) {
      return getPreferredSize(component);
    }

    @Override
    public void paint(Graphics g, JComponent component) {
      SegmentedBox box = (SegmentedBox) component;
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      int width = box.getWidth();
      int height = box.getHeight();
      g2.setColor(AppStyle.RAISED);
      g2.fillRoundRect(0, 0, width - 1, height - 1, height, height);
      if (box.isFocusOwner()) {
        g2.setColor(AppStyle.ACCENT);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(0, 0, width - 1, height - 1, height, height);
      }
      g2.setFont(AppStyle.SMALL_BOLD);
      FontMetrics metrics = g2.getFontMetrics();
      int count = box.getItemCount();
      for (int i = 0; i < count; i++) {
        final String text = display(box.getItemAt(i));
        final int left = width * i / count;
        final int right = width * (i + 1) / count;
        Color ink = AppStyle.MUTED;
        if (i == box.getSelectedIndex()) {
          Color fill = box.highlight.apply(box.getItemAt(i));
          g2.setColor(fill == null ? AppStyle.TEXT : fill);
          int inner = height - 2 * INSET;
          g2.fillRoundRect(left + INSET, INSET, right - left - 2 * INSET, inner - 1, inner, inner);
          ink = AppStyle.PAGE;
        }
        g2.setColor(box.isEnabled() ? ink : AppStyle.DISABLED_TEXT);
        g2.drawString(
            text,
            (left + right - metrics.stringWidth(text)) / 2,
            (height - metrics.getHeight()) / 2 + metrics.getAscent());
      }
      g2.dispose();
    }

    @Override
    public void setPopupVisible(JComboBox<?> box, boolean visible) {
      // Every option is already on screen, so there is no list to open.
    }

    @Override
    public boolean isPopupVisible(JComboBox<?> box) {
      return false;
    }

    /** A drop-down's only accessible child is its pop-up list, and there is none here. */
    @Override
    public int getAccessibleChildrenCount(JComponent component) {
      return 0;
    }

    @Override
    public Accessible getAccessibleChild(JComponent component, int index) {
      return null;
    }

    @Override
    public boolean isFocusTraversable(JComboBox<?> box) {
      return true;
    }
  }
}
