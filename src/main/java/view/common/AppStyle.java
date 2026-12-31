package view.common;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * Colours, fonts and borders shared by every screen, so the whole app looks consistent and the look
 * can be changed in one place.
 */
public final class AppStyle {
  public static final Color PAGE = new Color(0x0B0C10);
  public static final Color CARD = new Color(0x14161B);
  public static final Color CARD_TOP = new Color(0x1A1D24);
  public static final Color CARD_BORDER = new Color(0x262A33);

  /** A step lighter than a card, for things that sit on one: fields, chips and tooltips. */
  public static final Color RAISED = new Color(0x1F232B);

  public static final Color RAISED_HOVER = new Color(0x2A2F39);
  public static final Color TEXT = new Color(0xF3F4F7);
  public static final Color MUTED = new Color(0x979DAA);
  public static final Color ACCENT = new Color(0x4FE0AE);
  public static final Color ACCENT_HOVER = new Color(0x74EBC3);
  public static final Color ACCENT_DARK = new Color(0x35BE90);

  /** Text placed on top of the accent colour. */
  public static final Color ON_ACCENT = new Color(0x05251A);

  public static final Color FIELD_BORDER = new Color(0x343944);
  public static final Color DISABLED_BACKGROUND = new Color(0x1B1E25);
  public static final Color DISABLED_TEXT = new Color(0x656B78);
  public static final Color TABLE_SELECTION = new Color(0x2B2A45);

  public static final Color ERROR_TEXT = new Color(0xFF8598);
  public static final Color ERROR_BACKGROUND = new Color(0x3A1C25);
  public static final Color SUCCESS_TEXT = new Color(0x5BE3B3);
  public static final Color SUCCESS_BACKGROUND = new Color(0x12322A);
  public static final Color WARNING_TEXT = new Color(0xF5C669);
  public static final Color WARNING_BACKGROUND = new Color(0x37290F);

  /** The main line of every chart, and the glow behind the log-in screen. */
  public static final Color SERIES_MAIN = new Color(0x8671F5);

  public static final Color SERIES_COMPARE = new Color(0xC98F1B);
  public static final Color SERIES_CONTEXT = new Color(0x8A93A6);
  public static final Color GLOW = new Color(0xD65F9E);

  public static final Font BASE = loadFont("Inter-Regular.ttf", Font.PLAIN, 13f);
  public static final Font BASE_BOLD = loadFont("Inter-SemiBold.ttf", Font.BOLD, 13f);
  public static final Font SMALL = BASE.deriveFont(12f);
  public static final Font SMALL_BOLD = BASE_BOLD.deriveFont(12f);
  public static final Font TITLE = loadFont("Inter-Bold.ttf", Font.BOLD, 24f);
  public static final Font CARD_TITLE = BASE_BOLD.deriveFont(15f);
  public static final Font BIG_NUMBER = BASE_BOLD.deriveFont(28f);
  public static final Font HERO_NUMBER = BASE_BOLD.deriveFont(40f);

  private static final String INVALID = "invalid";
  private static final DateTimeFormatter DATE_LABEL =
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
  private static final Pattern ISO_DATE = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b");

  private AppStyle() {}

  /**
   * Loads one of the bundled Inter fonts, so the app looks the same on every computer. If the file
   * cannot be read, Java's own sans-serif font is used instead.
   */
  private static Font loadFont(String file, int fallbackStyle, float size) {
    try (InputStream data = AppStyle.class.getResourceAsStream("/fonts/" + file)) {
      if (data != null) {
        Font font = Font.createFont(Font.TRUETYPE_FONT, data);
        // Labels that contain HTML look fonts up by name, so the font has to be registered too.
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
        return font.deriveFont(size);
      }
    } catch (IOException | FontFormatException e) {
      // Falls through to the built-in font.
    }
    return new Font(Font.SANS_SERIF, fallbackStyle, Math.round(size));
  }

  /**
   * Returns the font to use for text the user typed, such as a username. Inter has no glyphs for
   * some scripts (Arabic or Chinese, for example), and Java's own font does.
   */
  public static Font fontFor(Font preferred, String text) {
    return preferred.canDisplayUpTo(text) < 0
        ? preferred
        : new Font(Font.SANS_SERIF, preferred.getStyle(), preferred.getSize());
  }

  /** Smooth edges and text for components that draw themselves. */
  public static void smooth(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(
        RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
  }

  /** Returns a colour with the given opacity, from 0 (invisible) to 255 (solid). */
  public static Color withAlpha(Color colour, int alpha) {
    return new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), alpha);
  }

  /**
   * Returns the colour for an asset class. Stocks, bonds and commodities stay distinguishable for
   * colour-blind users on the dark cards, and cash is a neutral grey; every colour is also labelled
   * with text, so colour is never the only way to tell them apart.
   */
  public static Color colourFor(String assetClass) {
    switch (assetClass) {
      case "STOCK":
        return SERIES_MAIN;
      case "BOND":
        return new Color(0x1FA3C9);
      case "COMMODITY":
        return SERIES_COMPARE;
      case "CASH":
        return SERIES_CONTEXT;
      default:
        return GLOW;
    }
  }

  /** A small grey caption, used above fields and inside cards. */
  public static JLabel caption(String text) {
    JLabel label = new JLabel(text);
    label.setFont(SMALL_BOLD);
    label.setForeground(MUTED);
    // Text can come out slightly wider than measured on high-resolution screens.
    label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    return label;
  }

  /** Lines components up in a row, centred vertically, with the given gap between them. */
  public static JPanel row(int gap, List<? extends JComponent> components) {
    JPanel row = new JPanel(new GridBagLayout());
    row.setOpaque(false);
    GridBagConstraints c = new GridBagConstraints();
    c.gridy = 0;
    for (JComponent component : components) {
      row.add(component, c);
      c.insets = new Insets(0, gap, 0, 0);
    }
    // Takes up the space left over, so the components stay on the left.
    c.weightx = 1;
    c.insets = new Insets(0, 0, 0, 0);
    row.add(Box.createHorizontalGlue(), c);
    return row;
  }

  /** A card with a small caption, a big number and a grey note, one above the other. */
  public static CardPanel statCard(JLabel caption, JLabel value, JLabel note) {
    final CardPanel card = new CardPanel(new BorderLayout(0, 6));
    value.setFont(BIG_NUMBER);
    value.setForeground(TEXT);
    note.setFont(SMALL);
    note.setForeground(MUTED);
    card.add(caption, BorderLayout.NORTH);
    card.add(value, BorderLayout.CENTER);
    card.add(note, BorderLayout.SOUTH);
    return card;
  }

  /** Height shared by text fields and drop-downs so the form lines up. */
  public static final int FIELD_HEIGHT = 38;

  /** Gives a text field or drop-down a rounded dark background and a common height. */
  public static void styleField(JComponent field) {
    field.setFont(BASE);
    field.setForeground(TEXT);
    field.setBackground(RAISED);
    field.setOpaque(false);
    if (field instanceof SegmentedBox) {
      // Draws itself.
      field.setBorder(null);
    } else if (field instanceof JComboBox) {
      ((JComboBox<?>) field).setUI(new RoundedFields.ComboUi());
    } else if (field instanceof JTextField) {
      JTextField text = (JTextField) field;
      if (field instanceof JPasswordField) {
        text.setUI(new RoundedFields.PasswordUi());
      } else {
        text.setUI(new RoundedFields.TextUi());
      }
      text.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
      text.setCaretColor(ACCENT);
      text.setDisabledTextColor(DISABLED_TEXT);
      text.setSelectionColor(withAlpha(SERIES_MAIN, 150));
      text.setSelectedTextColor(TEXT);
      onTextChange(
          text,
          () -> {
            if (isInvalid(text)) {
              setInvalid(text, false);
            }
          });
      text.addFocusListener(
          new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
              field.repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
              field.repaint();
            }
          });
    }
    Dimension size = field.getPreferredSize();
    field.setPreferredSize(new Dimension(size.width, FIELD_HEIGHT));
    field.setMinimumSize(new Dimension(40, FIELD_HEIGHT));
  }

  /** Runs an action every time the text of a field changes. */
  public static void onTextChange(JTextField field, Runnable action) {
    field
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              @Override
              public void insertUpdate(DocumentEvent e) {
                action.run();
              }

              @Override
              public void removeUpdate(DocumentEvent e) {
                action.run();
              }

              @Override
              public void changedUpdate(DocumentEvent e) {
                action.run();
              }
            });
  }

  /**
   * Creates a compact pill-shaped button for quick presets and shortcuts. Calling {@code
   * setSelected(true)} fills it, to show which preset is in use.
   */
  public static JButton chipButton(String text) {
    JButton button =
        new JButton(text) {
          @Override
          public void setSelected(boolean selected) {
            super.setSelected(selected);
            setForeground(selected ? PAGE : TEXT);
          }

          @Override
          protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            boolean active = getModel().isPressed() || getModel().isRollover();
            if (!isEnabled()) {
              g2.setColor(DISABLED_BACKGROUND);
            } else if (isSelected()) {
              g2.setColor(TEXT);
            } else {
              g2.setColor(active ? RAISED_HOVER : RAISED);
            }
            int arc = getHeight() - 1;
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            if (isFocusOwner()) {
              g2.setColor(ACCENT);
              g2.setStroke(new BasicStroke(isSelected() ? 2.5f : 1.5f));
              g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            }
            g2.dispose();
            super.paintComponent(g);
          }
        };
    makeFlat(button);
    button.setFont(SMALL_BOLD);
    button.setForeground(TEXT);
    button.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
    return button;
  }

  /**
   * Marks a text field as holding a mistake: its outline turns red until its text is edited.
   *
   * @param field a field styled with {@link #styleField}
   * @param invalid true to mark the field, false to clear the mark
   */
  public static void setInvalid(JComponent field, boolean invalid) {
    field.putClientProperty(INVALID, invalid);
    field.getAccessibleContext().setAccessibleDescription(invalid ? "Needs correcting" : null);
    field.repaint();
  }

  /** Returns whether a field is marked as holding a mistake. */
  public static boolean isInvalid(JComponent field) {
    return Boolean.TRUE.equals(field.getClientProperty(INVALID));
  }

  /** Returns a date the way people write it, e.g. "31 Dec 2026". */
  public static String dateLabel(LocalDate date) {
    return date.format(DATE_LABEL);
  }

  /** Rewrites every year-month-day date inside a sentence with {@link #dateLabel}. */
  public static String withDateLabels(String text) {
    return ISO_DATE
        .matcher(text)
        .replaceAll(
            match -> {
              try {
                return dateLabel(LocalDate.parse(match.group()));
              } catch (DateTimeParseException e) {
                // Looks like a date but is not one, so it stays as it was.
                return match.group();
              }
            });
  }

  /** Returns the everyday name of an asset class, e.g. "Stocks" for "STOCK". */
  public static String assetClassName(String assetClass) {
    switch (assetClass) {
      case "STOCK":
        return "Stocks";
      case "BOND":
        return "Bonds";
      case "COMMODITY":
        return "Commodities";
      case "CASH":
        return "Cash";
      default:
        return assetClass;
    }
  }

  /** Removes a button's built-in look, for buttons that paint their own background. */
  static void makeFlat(JButton button) {
    button.setUI(new FlatButtonUi());
    button.setContentAreaFilled(false);
    button.setFocusPainted(false);
    button.setBorderPainted(false);
    button.setOpaque(false);
    button.setRolloverEnabled(true);
    button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  }

  /** Draws disabled text in one readable grey; Swing would draw it as an embossed shadow. */
  private static final class FlatButtonUi extends BasicButtonUI {
    @Override
    protected void paintText(Graphics g, AbstractButton button, Rectangle bounds, String text) {
      if (button.isEnabled()) {
        super.paintText(g, button, bounds, text);
        return;
      }
      smooth((Graphics2D) g);
      g.setColor(DISABLED_TEXT);
      g.drawString(text, bounds.x, bounds.y + g.getFontMetrics().getAscent());
    }
  }
}
