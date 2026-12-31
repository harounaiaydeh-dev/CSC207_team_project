package view.common;

import java.awt.BorderLayout;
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
 * The app's main navigation, across the top of the window: the logo, one link per feature, and the
 * signed-in user on the right. The features themselves live in a {@link JTabbedPane} whose own tabs
 * are hidden; the bar and the tabbed pane always show the same selection.
 */
public class TopBar extends JPanel {
  private static final int HEIGHT = 56;
  private final JPanel links = new JPanel(new GridBagLayout());

  /**
   * Creates a bar with no links yet.
   *
   * @param user shown on the right: who is signed in, and a way to log out
   */
  public TopBar(JComponent user) {
    super(new BorderLayout(18, 0));
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 16));
    setPreferredSize(new Dimension(0, HEIGHT));

    JLabel brand = new JLabel("Portfolio Tracker", NavIcon.logo(28), SwingConstants.LEADING);
    brand.setFont(AppStyle.LEAD.deriveFont(17f));
    brand.setForeground(AppStyle.TEXT);
    brand.setIconTextGap(9);
    // Text can come out slightly wider than measured on high-resolution screens.
    brand.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 6));
    links.setOpaque(false);
    JPanel linksAtLeft = new JPanel(new BorderLayout());
    linksAtLeft.setOpaque(false);
    linksAtLeft.add(links, BorderLayout.WEST);
    add(brand, BorderLayout.WEST);
    add(linksAtLeft, BorderLayout.CENTER);
    add(user, BorderLayout.EAST);
  }

  /**
   * Adds a link for every tab and hides the tabs themselves.
   *
   * @param features the feature screens, one per tab
   */
  public void navigate(JTabbedPane features) {
    features.setUI(new HiddenTabsUi());
    features.setBorder(null);
    features.setOpaque(false);
    features.setFocusable(false);
    final List<NavLink> added = new ArrayList<>();
    GridBagConstraints c = new GridBagConstraints();
    c.gridy = 0;
    c.weighty = 1;
    c.fill = GridBagConstraints.VERTICAL;
    for (int i = 0; i < features.getTabCount(); i++) {
      final int index = i;
      NavLink link = new NavLink(features.getTitleAt(i));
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

  /** One entry in the bar, underlined while its screen is shown. */
  private static final class NavLink extends JButton {
    private boolean current;

    NavLink(String text) {
      super(text);
      AppStyle.makeFlat(this);
      setFont(AppStyle.CARD_TITLE.deriveFont(15f));
      setBorder(BorderFactory.createEmptyBorder(0, 13, 0, 13));
      setCurrent(false);
    }

    void setCurrent(boolean current) {
      this.current = current;
      setForeground(current ? AppStyle.TEXT : AppStyle.SOFT);
      getAccessibleContext().setAccessibleDescription(current ? "Current screen" : null);
      repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      if (getModel().isRollover() && !current) {
        g2.setColor(AppStyle.withAlpha(AppStyle.TEXT, 24));
        g2.fillRoundRect(2, 10, getWidth() - 4, getHeight() - 20, 18, 18);
      }
      if (current) {
        g2.setColor(AppStyle.ACCENT);
        g2.fillRoundRect(11, getHeight() - 7, getWidth() - 22, 3, 3, 3);
      }
      if (isFocusOwner()) {
        g2.setColor(AppStyle.ACCENT);
        g2.drawRoundRect(2, 10, getWidth() - 5, getHeight() - 21, 18, 18);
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
      // The bar shows the choices instead.
    }

    @Override
    protected void paintContentBorder(Graphics g, int placement, int selected) {
      // No border.
    }
  }
}
