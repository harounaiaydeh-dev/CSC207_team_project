package view.common;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * The top of a feature screen: a short line saying what the screen is for, a large headline under
 * it, who is signed in and, on some screens, buttons on the right.
 */
public class PageHeader extends JPanel {
  /** The name of a container that already shows who is signed in, such as the app's top bar. */
  public static final String SHOWS_USER = "appShell";

  private static final float SMALLEST = 26f;

  private final JLabel userLabel;
  private final JLabel subtitle;
  private final JLabel headline;

  /**
   * Creates the header.
   *
   * @param headline the large text; screens can change it to their main finding
   * @param subtitle what the screen is for
   * @param userLabel says who is signed in; the screen keeps its text up to date
   * @param actions buttons to show on the right
   */
  public PageHeader(String headline, String subtitle, JLabel userLabel, JButton... actions) {
    super(new BorderLayout(20, 0));
    this.userLabel = userLabel;
    this.headline = new JLabel(headline);
    this.subtitle = new JLabel(subtitle);
    setOpaque(false);
    // Lines the text up with the text inside the bubbles.
    setBorder(BorderFactory.createEmptyBorder(6, 12, 10, 0));
    this.headline.setFont(AppStyle.TITLE);
    this.headline.setForeground(AppStyle.TEXT);
    this.subtitle.setFont(AppStyle.CARD_TITLE);
    this.subtitle.setForeground(AppStyle.SOFT);
    final JPanel titles = new JPanel(new BorderLayout());
    titles.setOpaque(false);
    titles.add(this.subtitle, BorderLayout.NORTH);
    titles.add(this.headline, BorderLayout.CENTER);
    add(titles, BorderLayout.CENTER);
    titles.addComponentListener(
        new ComponentAdapter() {
          @Override
          public void componentResized(ComponentEvent e) {
            fitHeadline();
          }
        });

    userLabel.setFont(AppStyle.SMALL);
    userLabel.setForeground(AppStyle.SOFT);
    List<JComponent> items = new ArrayList<>(List.of(userLabel));
    items.addAll(List.of(actions));
    JPanel right = new JPanel(new BorderLayout());
    right.setOpaque(false);
    right.add(AppStyle.row(8, items), BorderLayout.NORTH);
    add(right, BorderLayout.EAST);
  }

  /** Changes the two lines of text, for example to the main result once there is one. */
  public void setText(String newHeadline, String newSubtitle) {
    headline.setText(newHeadline);
    headline.setToolTipText(newHeadline);
    subtitle.setText(newSubtitle);
    fitHeadline();
  }

  /** Makes a long headline smaller on a narrow window, so that all of it can be read. */
  private void fitHeadline() {
    int room = headline.getParent().getWidth() - 6;
    Font font = AppStyle.TITLE;
    // Letters are rounded to whole pixels, so the size that fits has to be measured.
    while (room > 0
        && font.getSize2D() > SMALLEST
        && headline.getFontMetrics(font).stringWidth(headline.getText()) > room) {
      font = font.deriveFont(font.getSize2D() - 1);
    }
    headline.setFont(font);
  }

  /** Hides the user's name when the window around this screen already shows it. */
  @Override
  public void addNotify() {
    super.addNotify();
    userLabel.setVisible(SwingUtilities.getAncestorNamed(SHOWS_USER, this) == null);
  }
}
