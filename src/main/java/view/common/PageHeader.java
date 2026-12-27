package view.common;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * The top of a feature screen: its title, a one-line description, who is signed in and, on some
 * screens, a button on the right.
 */
public class PageHeader extends JPanel {
  /** The name of a container that already shows who is signed in, such as the app's side bar. */
  public static final String SHOWS_USER = "appShell";

  private final JLabel userLabel;

  /**
   * Creates the header.
   *
   * @param title the screen's name
   * @param subtitle what the screen is for
   * @param userLabel says who is signed in; the screen keeps its text up to date
   * @param actions buttons to show on the right
   */
  public PageHeader(String title, String subtitle, JLabel userLabel, JButton... actions) {
    super(new BorderLayout());
    this.userLabel = userLabel;
    setOpaque(false);
    JLabel heading = new JLabel(title);
    heading.setFont(AppStyle.TITLE);
    heading.setForeground(AppStyle.TEXT);
    JLabel description = new JLabel(subtitle);
    description.setFont(AppStyle.BASE);
    description.setForeground(AppStyle.MUTED);
    JPanel titles = new JPanel(new GridLayout(2, 1, 0, 2));
    titles.setOpaque(false);
    titles.add(heading);
    titles.add(description);
    add(titles, BorderLayout.WEST);

    userLabel.setFont(AppStyle.SMALL);
    userLabel.setForeground(AppStyle.MUTED);
    List<JComponent> items = new ArrayList<>(List.of(userLabel));
    items.addAll(List.of(actions));
    JPanel right = AppStyle.row(14, items);
    add(right, BorderLayout.EAST);
  }

  /** Hides the user's name when the window around this screen already shows it. */
  @Override
  public void addNotify() {
    super.addNotify();
    userLabel.setVisible(SwingUtilities.getAncestorNamed(SHOWS_USER, this) == null);
  }
}
