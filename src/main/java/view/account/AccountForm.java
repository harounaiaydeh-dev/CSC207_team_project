package view.account;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingConstants;
import view.common.AppStyle;
import view.common.CardPanel;
import view.common.NavIcon;

/**
 * The shared layout of the log-in and sign-up screens: a card centred on a glowing dark page,
 * holding the logo, a title, captioned fields, an error banner and two buttons. It only arranges
 * components; the views own them and their behaviour.
 */
final class AccountForm extends JPanel {
  private final JPanel rows = new JPanel(new GridBagLayout());
  private int nextRow;

  /**
   * Creates an empty form.
   *
   * @param title the large heading at the top of the card
   * @param subtitle a short grey line under the heading
   */
  AccountForm(String title, String subtitle) {
    super(new GridBagLayout());
    setBackground(AppStyle.PAGE);
    setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

    rows.setOpaque(false);
    CardPanel card = new CardPanel(new GridBagLayout());
    card.setBorder(BorderFactory.createEmptyBorder(32, 34, 34, 34));
    card.add(rows, fill(0, 0));
    // Centres the card on the page.
    add(card, new GridBagConstraints());

    addRow(new JLabel(NavIcon.logo()), 18);
    JLabel heading = new JLabel(title, SwingConstants.CENTER);
    heading.setFont(AppStyle.TITLE);
    heading.setForeground(AppStyle.TEXT);
    addRow(heading, 4);

    JLabel caption = new JLabel(subtitle, SwingConstants.CENTER);
    caption.setFont(AppStyle.BASE);
    caption.setForeground(AppStyle.MUTED);
    addRow(caption, 26);
  }

  /** Paints a soft violet and pink glow rising from the bottom of the page. */
  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    paintGlow(g2, 0.38, AppStyle.SERIES_MAIN, 120);
    paintGlow(g2, 0.66, AppStyle.GLOW, 95);
    g2.dispose();
  }

  private void paintGlow(Graphics2D g2, double across, Color colour, int strength) {
    float radius = Math.max(1f, Math.max(getWidth(), getHeight()) * 0.55f);
    g2.setPaint(
        new RadialGradientPaint(
            new Point2D.Double(getWidth() * across, getHeight() * 1.12),
            radius,
            new float[] {0f, 1f},
            new Color[] {AppStyle.withAlpha(colour, strength), AppStyle.withAlpha(colour, 0)}));
    g2.fillRect(0, 0, getWidth(), getHeight());
  }

  /** Adds a field with a grey caption above it. */
  void addField(String caption, JComponent field) {
    JLabel label = AppStyle.caption(caption);
    label.setLabelFor(field);
    AppStyle.styleField(field);
    addRow(label, 6);
    addRow(field, 14);
  }

  /**
   * Adds a password field with a show/hide toggle button and an optional muted helper hint below.
   */
  void addPasswordField(String caption, JPasswordField field, String hint) {
    JLabel label = AppStyle.caption(caption);
    label.setLabelFor(field);
    AppStyle.styleField(field);

    char defaultEcho = field.getEchoChar();
    JButton toggle = AppStyle.chipButton("Show");
    toggle.setToolTipText("Show or hide password");
    toggle.setFocusable(true);
    toggle.addActionListener(
        e -> {
          boolean revealing = field.getEchoChar() != (char) 0;
          field.setEchoChar(revealing ? (char) 0 : defaultEcho);
          toggle.setText(revealing ? "Hide" : "Show");
        });

    JPanel row = new JPanel(new BorderLayout(8, 0));
    row.setOpaque(false);
    row.add(field, BorderLayout.CENTER);
    row.add(toggle, BorderLayout.EAST);

    addRow(label, 6);
    if (hint != null && !hint.isEmpty()) {
      addRow(row, 4);
      JLabel hintLabel = new JLabel(hint);
      hintLabel.setFont(AppStyle.SMALL);
      hintLabel.setForeground(AppStyle.MUTED);
      addRow(hintLabel, 14);
    } else {
      addRow(row, 14);
    }
  }

  /** Adds the error banner. It stays hidden until {@link #showError} gives it a message. */
  void addErrorBanner(JLabel banner) {
    banner.setForeground(AppStyle.ERROR_TEXT);
    banner.setBackground(AppStyle.ERROR_BACKGROUND);
    showError(banner, "");
    addRow(banner, 14);
  }

  /** Adds the main action (filled) above the secondary one (outlined). */
  void addButtons(JButton primary, JButton secondary) {
    addRow(primary, 10);
    addRow(secondary, 0);
  }

  /**
   * Shows a message in the banner, or hides the banner when the message is empty. A message with
   * several lines (separated by {@code \n}) is shown with each line on its own row.
   *
   * @param banner a label added with {@link #addErrorBanner}
   * @param message the error to show; empty to hide the banner
   */
  static void showError(JLabel banner, String message) {
    boolean hasError = !message.isEmpty();
    banner.setText(hasError ? toLabelText(message) : " ");
    banner.setVisible(hasError);
  }

  /** A JLabel shows only one line of plain text, so multi-line messages are turned into HTML. */
  private static String toLabelText(String message) {
    if (!message.contains("\n")) {
      return message;
    }
    String escaped = message.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    return "<html>" + escaped.replace("\n", "<br>") + "</html>";
  }

  /** Adds a full-width row with the given space below it. */
  private void addRow(JComponent component, int spaceBelow) {
    GridBagConstraints c = fill(0, nextRow++);
    c.insets = new Insets(0, 0, spaceBelow, 0);
    rows.add(component, c);
  }

  private static GridBagConstraints fill(int x, int y) {
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = x;
    c.gridy = y;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    return c;
  }
}
