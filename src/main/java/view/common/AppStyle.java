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
import java.awt.font.TextAttribute;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicButtonUI;

/**
 * Colours, fonts and borders shared by every screen, so the whole app looks consistent and the look
 * can be changed in one place.
 */
public final class AppStyle {
  public static final Color PAGE = new MoodColour(0x020605, 0x080304);
  public static final Color CARD = new MoodColour(0x07100C, 0x12080A);

  /** Thin lines inside a card, such as between the rows of a table. */
  public static final Color CARD_BORDER = new MoodColour(0x1F2A25, 0x2C1E21);

  /** A step lighter than a card, for things that sit on one: fields, chips and tooltips. */
  public static final Color RAISED = new MoodColour(0x17201C, 0x211619);

  public static final Color RAISED_HOVER = new MoodColour(0x25322C, 0x35242A);
  public static final Color TEXT = new Color(0xF4F8F6);
  public static final Color MUTED = new MoodColour(0xA3AFA9, 0xB5A6A8);

  /** Quieter text placed straight on the background, where {@link #MUTED} would be too dark. */
  public static final Color SOFT = new MoodColour(0xD3E2DA, 0xF0D9DB);

  public static final Color ACCENT = new MoodColour(0x3DF5A4, 0xFF7A86);
  public static final Color ACCENT_HOVER = new MoodColour(0x7DF9C2, 0xFF9DA6);
  public static final Color ACCENT_DARK = new MoodColour(0x27CB85, 0xE65F6C);

  /** Text placed on top of the accent colour. */
  public static final Color ON_ACCENT = new MoodColour(0x04140B, 0x23040A);

  public static final Color FIELD_BORDER = new MoodColour(0x2F3D36, 0x45303A);
  public static final Color DISABLED_BACKGROUND = new MoodColour(0x101814, 0x1A1114);
  public static final Color DISABLED_TEXT = new MoodColour(0x6D7A73, 0x84727A);
  public static final Color TABLE_SELECTION = new MoodColour(0x15372A, 0x43202A);

  // Gains are always green and losses always red, whatever the mood.
  public static final Color ERROR_TEXT = new Color(0xFF7F93);
  public static final Color ERROR_BACKGROUND = new Color(0x3A1420);
  public static final Color SUCCESS_TEXT = new Color(0x3DF5A4);
  public static final Color SUCCESS_BACKGROUND = new Color(0x0C3222);
  public static final Color WARNING_TEXT = new Color(0xF5C669);
  public static final Color WARNING_BACKGROUND = new Color(0x33270C);

  /** The main line of every chart; charts are drawn straight on the glowing background. */
  public static final Color SERIES_MAIN = Color.WHITE;

  public static final Color SERIES_COMPARE = new Color(0xFFE08A);
  public static final Color SERIES_CONTEXT = new Color(0xC6D3E6);

  /** Words, in Outfit. */
  public static final Font BASE = loadFont("Outfit-Regular.ttf", Font.PLAIN, 14f);

  public static final Font BASE_BOLD = loadFont("Outfit-SemiBold.ttf", Font.BOLD, 14f);
  public static final Font SMALL = BASE.deriveFont(13f);
  public static final Font SMALL_BOLD = BASE_BOLD.deriveFont(13f);
  private static final Font MEDIUM = loadFont("Outfit-Medium.ttf", Font.PLAIN, 16f);
  public static final Font CARD_TITLE = MEDIUM;
  public static final Font LEAD = MEDIUM.deriveFont(18f);
  public static final Font BIG_NUMBER = tight(MEDIUM, 28f);
  public static final Font TITLE = tight(MEDIUM, 46f);
  public static final Font HERO_NUMBER = tight(MEDIUM, 92f);

  /** Numbers in tables and fields, in IBM Plex Mono so their digits line up. */
  public static final Font NUMBER = loadFont("IBMPlexMono-Regular.ttf", Font.PLAIN, 13f);

  public static final Font NUMBER_BOLD = loadFont("IBMPlexMono-Medium.ttf", Font.BOLD, 13f);

  private static final String INVALID = "invalid";
  private static final DateTimeFormatter DATE_LABEL =
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
  private static final Pattern ISO_DATE = Pattern.compile("\\b\\d{4}-\\d{2}-\\d{2}\\b");

  private AppStyle() {}

  /**
   * Loads one of the bundled fonts, so the app looks the same on every computer. If the file cannot
   * be read, Java's own sans-serif font is used instead.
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

  /** Large text looks better with its letters slightly closer together. */
  private static Font tight(Font font, float size) {
    return font.deriveFont(size).deriveFont(Map.of(TextAttribute.TRACKING, -0.035f));
  }

  /**
   * Returns the font to use for text the user typed, such as a username. Outfit has no glyphs for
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
   * Returns the colour for an asset class, which is the same in either mood. Every colour is also
   * labelled with text, so colour is never the only way to tell them apart.
   */
  public static Color colourFor(String assetClass) {
    switch (assetClass) {
      case "STOCK":
        return new Color(0x3DF5A4);
      case "BOND":
        return new Color(0x1BB5C7);
      case "COMMODITY":
        return new Color(0xF2D16B);
      case "CASH":
        return new Color(0x8FA39A);
      default:
        return new Color(0xC79BFF);
    }
  }

  /** A small grey caption, used above fields and inside cards. */
  public static JLabel caption(String text) {
    JLabel label = new JLabel(text);
    label.setFont(SMALL);
    label.setForeground(MUTED);
    // Text can come out slightly wider than measured on high-resolution screens.
    label.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
    return label;
  }

  /** The heading of a card. */
  public static JLabel cardTitle(String text) {
    JLabel title = new JLabel(text);
    title.setFont(CARD_TITLE);
    title.setForeground(TEXT);
    // Text can come out slightly wider than measured on high-resolution screens.
    title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
    return title;
  }

  /** Text that wraps onto as many lines as it needs. */
  public static JTextArea paragraph(String text, Font font) {
    JTextArea area = new JTextArea(text);
    area.setFont(font);
    area.setForeground(TEXT);
    area.setEditable(false);
    area.setFocusable(false);
    area.setOpaque(false);
    area.setLineWrap(true);
    area.setWrapStyleWord(true);
    // Text can come out slightly wider than measured on high-resolution screens.
    area.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 14));
    return area;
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
    final CardPanel card = new CardPanel(new BorderLayout(0, 4));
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
  public static final int FIELD_HEIGHT = 40;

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
      if (!(field instanceof JPasswordField)) {
        text.setFont(NUMBER);
      }
      text.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 8));
      text.setCaretColor(ACCENT);
      text.setDisabledTextColor(DISABLED_TEXT);
      text.setSelectionColor(TABLE_SELECTION);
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
            setForeground(selected ? ON_ACCENT : TEXT);
          }

          @Override
          protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            boolean active = getModel().isPressed() || getModel().isRollover();
            if (!isEnabled()) {
              g2.setColor(DISABLED_BACKGROUND);
            } else if (isSelected()) {
              g2.setColor(ACCENT);
            } else {
              g2.setColor(active ? RAISED_HOVER : RAISED);
            }
            int arc = getHeight() - 1;
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
            if (isFocusOwner()) {
              g2.setColor(isSelected() ? TEXT : ACCENT);
              g2.setStroke(new BasicStroke(1.5f));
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

  /** Creates a heading that is also a button, for switching between two views inside one card. */
  public static JButton titleButton(String text) {
    JButton button =
        new JButton(text) {
          @Override
          public void setSelected(boolean selected) {
            super.setSelected(selected);
            setForeground(selected ? TEXT : MUTED);
          }

          @Override
          protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            if (isSelected()) {
              g2.setColor(ACCENT);
              g2.fillRoundRect(0, getHeight() - 3, getWidth() - 6, 3, 3, 3);
            }
            if (isFocusOwner()) {
              g2.setColor(ACCENT);
              g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 5, 10, 10);
            }
            g2.dispose();
          }
        };
    makeFlat(button);
    button.setFont(CARD_TITLE);
    button.setForeground(MUTED);
    button.setBorder(BorderFactory.createEmptyBorder(0, 0, 7, 6));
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
