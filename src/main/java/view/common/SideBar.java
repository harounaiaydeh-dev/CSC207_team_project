package view.common;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/**
 * The app's main navigation: the logo at the top, one button per feature, and the signed-in user at
 * the bottom. The features themselves live in a {@link JTabbedPane} whose own tabs are hidden; the
 * side bar and the tabbed pane always show the same selection.
 */
public class SideBar extends JPanel {
  private static final int WIDTH = 208;
  private final JPanel links = new JPanel(new GridBagLayout());

  /**
   * Creates a side bar with no links yet.
   *
   * @param user shown at the bottom: who is signed in, and a way to log out
   */
  public SideBar(JComponent user) {
    super(new GridBagLayout());
    setBackground(AppStyle.PAGE);
    setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, AppStyle.CARD_BORDER),
            BorderFactory.createEmptyBorder(22, 14, 18, 14)));
    setPreferredSize(new Dimension(WIDTH, 0));
    setMinimumSize(new Dimension(WIDTH, 0));

    JLabel brand = new JLabel("Portfolio Tracker", NavIcon.logo(), SwingConstants.LEADING);
    brand.setFont(AppStyle.CARD_TITLE);
    brand.setForeground(AppStyle.TEXT);
    brand.setIconTextGap(11);
    links.setOpaque(false);

    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(0, 2, 26, 0);
    add(brand, c);
    c.insets = new Insets(0, 0, 0, 0);
    c.weighty = 1;
    c.anchor = GridBagConstraints.NORTH;
    add(links, c);
    c.weighty = 0;
    add(user, c);
  }

  /**
   * Adds a link for every tab and hides the tabs themselves.
   *
   * @param features the feature screens, one per tab
   * @param icons one icon per tab, in the same order
   */
  public void navigate(JTabbedPane features, NavIcon... icons) {
    features.setUI(new HiddenTabsUi());
    features.setBorder(null);
    features.setOpaque(false);
    features.setFocusable(false);
    final List<NavLink> added = new ArrayList<>();
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.insets = new Insets(0, 0, 6, 0);
    for (int i = 0; i < features.getTabCount(); i++) {
      final int index = i;
      NavLink link = new NavLink(features.getTitleAt(i), icons[i]);
      link.setToolTipText(features.getToolTipTextAt(i));
      link.addActionListener(e -> features.setSelectedIndex(index));
      added.add(link);
      links.add(link, c);
    }
    Runnable follow =
        () -> {
          for (int i = 0; i < added.size(); i++) {
            added.get(i).setCurrent(i == features.getSelectedIndex());
          }
        };
    features.addChangeListener(e -> follow.run());
    follow.run();
  }

  /** One entry in the side bar. */
  private static final class NavLink extends JButton {
    private final NavIcon icon;
    private boolean current;

    NavLink(String text, NavIcon icon) {
      super(text);
      this.icon = icon;
      AppStyle.makeFlat(this);
      setHorizontalAlignment(SwingConstants.LEADING);
      setIconTextGap(12);
      setBorder(BorderFactory.createEmptyBorder(11, 12, 11, 12));
      setCurrent(false);
    }

    void setCurrent(boolean current) {
      this.current = current;
      setFont(current ? AppStyle.BASE_BOLD : AppStyle.BASE);
      setForeground(current ? AppStyle.TEXT : AppStyle.MUTED);
      setIcon(icon.in(current ? AppStyle.ACCENT : AppStyle.MUTED));
      getAccessibleContext().setAccessibleDescription(current ? "Current screen" : null);
      repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
      Color fill = null;
      if (current) {
        fill = AppStyle.RAISED;
      } else if (getModel().isRollover()) {
        fill = AppStyle.CARD;
      }
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      if (fill != null) {
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
      }
      if (isFocusOwner()) {
        g2.setColor(AppStyle.ACCENT);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
      }
      g2.dispose();
      super.paintComponent(g);
    }
  }

  /** A tabbed pane that shows only the selected screen, with no tabs and no border. */
  private static final class HiddenTabsUi extends BasicTabbedPaneUI {
    @Override
    protected int calculateTabAreaHeight(int placement, int runs, int tabHeight) {
      return 0;
    }

    @Override
    protected Insets getContentBorderInsets(int placement) {
      return new Insets(0, 0, 0, 0);
    }

    @Override
    protected Insets getTabAreaInsets(int placement) {
      return new Insets(0, 0, 0, 0);
    }

    @Override
    protected void paintTabArea(Graphics g, int placement, int selected) {
      // The side bar shows the choices instead.
    }

    @Override
    protected void paintContentBorder(Graphics g, int placement, int selected) {
      // No border.
    }
  }
}
