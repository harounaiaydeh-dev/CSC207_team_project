package view.common;

import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * What a screen shows before it has any results: an icon, a heading, what to do next, and a short
 * list of what will appear. The caller owns the message label, so it can change the instructions.
 */
public final class EmptyState {
  private EmptyState() {}

  /**
   * Fills a panel with an empty state, centred.
   *
   * @param target the panel to fill; its layout is replaced
   * @param icon drawn above the heading
   * @param heading what the screen is for
   * @param message what to do next
   * @param points what the results will include; may be left out
   */
  public static void fill(
      JPanel target, NavIcon icon, String heading, JLabel message, String... points) {
    target.setLayout(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.insets = new Insets(0, 0, 14, 0);
    target.add(new JLabel("", icon.inCircle(AppStyle.SERIES_MAIN), JLabel.CENTER), c);

    JLabel title = new JLabel(heading);
    title.setFont(AppStyle.CARD_TITLE.deriveFont(17f));
    title.setForeground(AppStyle.TEXT);
    // Text can come out slightly wider than measured on high-resolution screens.
    title.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
    c.insets = new Insets(0, 0, 6, 0);
    target.add(title, c);

    message.setFont(AppStyle.BASE);
    message.setForeground(AppStyle.MUTED);
    message.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
    c.insets = new Insets(0, 0, 0, 0);
    target.add(message, c);

    if (points.length > 0) {
      List<JLabel> items = new ArrayList<>();
      for (String point : points) {
        JLabel item = new JLabel(point, NavIcon.check(AppStyle.ACCENT), JLabel.LEADING);
        item.setFont(AppStyle.SMALL);
        item.setForeground(AppStyle.TEXT);
        item.setIconTextGap(8);
        item.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        items.add(item);
      }
      c.insets = new Insets(24, 0, 0, 0);
      target.add(AppStyle.row(24, items), c);
    }
  }

  /** Returns a full page holding one card with an empty state; see {@link #fill}. */
  public static JPanel page(NavIcon icon, String heading, JLabel message, String... points) {
    CardPanel card = new CardPanel(new BorderLayout());
    fill(card, icon, heading, message, points);
    JPanel page = new JPanel(new BorderLayout());
    page.setOpaque(false);
    page.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, PagePanel.GUTTER));
    page.add(card, BorderLayout.CENTER);
    return page;
  }
}
