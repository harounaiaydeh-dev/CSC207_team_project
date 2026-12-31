package view.common;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;

/** The look shared by every table: roomy rows, thin dividers and numbers that line up. */
public final class TableStyle {
  private static final int ROW_HEIGHT = 39;
  private static final int HEADER_HEIGHT = 30;

  /** The space on either side of the text in a cell. */
  private static final int SIDE = 8;

  private static final String FIRST_RIGHT = "firstRight";
  private static final String LAST_RIGHT = "lastRight";

  private TableStyle() {}

  /**
   * Styles a table and its header.
   *
   * @param table the table to style
   * @param firstRight the first column to right-align (numbers)
   * @param lastRight the last column to right-align
   * @param cells draws the cells
   */
  public static void apply(JTable table, int firstRight, int lastRight, Cell cells) {
    table.putClientProperty(FIRST_RIGHT, firstRight);
    table.putClientProperty(LAST_RIGHT, lastRight);
    table.setFont(AppStyle.BASE);
    table.setOpaque(false);
    table.setRowHeight(ROW_HEIGHT);
    table.setShowVerticalLines(false);
    table.setShowHorizontalLines(true);
    table.setGridColor(AppStyle.CARD_BORDER);
    table.setIntercellSpacing(new Dimension(0, 1));
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setDefaultRenderer(Object.class, cells);

    JTableHeader header = table.getTableHeader();
    header.setReorderingAllowed(false);
    header.setOpaque(false);
    DefaultTableCellRenderer headerCell = new DefaultTableCellRenderer();
    header.setDefaultRenderer(
        (t, value, selected, focused, row, column) -> {
          JLabel label =
              (JLabel)
                  headerCell.getTableCellRendererComponent(t, value, false, false, row, column);
          label.setFont(AppStyle.SMALL);
          label.setForeground(AppStyle.MUTED);
          label.setOpaque(false);
          label.setHorizontalAlignment(alignment(t, column));
          label.setBorder(
              BorderFactory.createCompoundBorder(
                  BorderFactory.createMatteBorder(0, 0, 1, 0, AppStyle.CARD_BORDER),
                  BorderFactory.createEmptyBorder(0, SIDE, 0, SIDE)));
          return label;
        });
    header.setPreferredSize(new Dimension(header.getPreferredSize().width, HEADER_HEIGHT));
    // Keeps the header's height, and so the last row, when a narrow window squeezes the table.
    header.setMinimumSize(new Dimension(0, HEADER_HEIGHT));
  }

  /**
   * Shares the table's width out by how much room the text in each column needs, so that long
   * amounts are not cut off while short columns have space to spare. Call it after filling a table.
   */
  public static void fitColumns(JTable table) {
    TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
    for (int column = 0; column < table.getColumnCount(); column++) {
      Object title = table.getColumnModel().getColumn(column).getHeaderValue();
      Component cell = header.getTableCellRendererComponent(table, title, false, false, -1, column);
      int width = cell.getPreferredSize().width;
      for (int row = 0; row < table.getRowCount(); row++) {
        cell = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
        width = Math.max(width, cell.getPreferredSize().width);
      }
      // Text can come out slightly wider than measured on high-resolution screens.
      table.getColumnModel().getColumn(column).setPreferredWidth(width + 4);
    }
  }

  /** A table with its header above it, as tall as its rows (the page scrolls, not the table). */
  public static JPanel block(JTable table) {
    JPanel block = new JPanel(new BorderLayout());
    block.setOpaque(false);
    block.add(table.getTableHeader(), BorderLayout.NORTH);
    block.add(table, BorderLayout.CENTER);
    return block;
  }

  private static int alignment(JTable table, int column) {
    int first = (Integer) table.getClientProperty(FIRST_RIGHT);
    int last = (Integer) table.getClientProperty(LAST_RIGHT);
    return column >= first && column <= last ? SwingConstants.RIGHT : SwingConstants.LEFT;
  }

  /** Draws a plain cell. Screens extend it to add colour, icons or badges to some columns. */
  public static class Cell extends DefaultTableCellRenderer {
    private Color badge;

    @Override
    public Component getTableCellRendererComponent(
        JTable table, Object value, boolean selected, boolean focused, int row, int column) {
      super.getTableCellRendererComponent(table, value, selected, false, row, column);
      badge = null;
      setBorder(BorderFactory.createEmptyBorder(0, SIDE, 0, SIDE));
      boolean number = alignment(table, column) == SwingConstants.RIGHT;
      setFont(number ? AppStyle.NUMBER.deriveFont(12.5f) : AppStyle.BASE);
      setForeground(AppStyle.TEXT);
      setBackground(AppStyle.TABLE_SELECTION);
      setOpaque(selected);
      setHorizontalAlignment(alignment(table, column));
      setIcon(null);
      setIconTextGap(10);
      return this;
    }

    /** Puts a rounded badge of the given colour behind the current cell's text. */
    protected final void showBadge(Color text, Color background) {
      setFont(AppStyle.SMALL_BOLD);
      setForeground(text);
      setBorder(BorderFactory.createEmptyBorder(0, SIDE + 10, 0, SIDE + 10));
      badge = background;
    }

    /** Shows a constant such as BUY as an ordinary word. */
    protected final void showAsWord(String constant) {
      setText(SegmentedBox.display(constant));
    }

    @Override
    protected void paintComponent(Graphics g) {
      if (badge != null) {
        Graphics2D g2 = (Graphics2D) g.create();
        AppStyle.smooth(g2);
        if (isOpaque()) {
          g2.setColor(getBackground());
          g2.fillRect(0, 0, getWidth(), getHeight());
          setOpaque(false);
        }
        int width = Math.min(getWidth(), getFontMetrics(getFont()).stringWidth(getText()) + 20);
        int x = getHorizontalAlignment() == SwingConstants.RIGHT ? getWidth() - SIDE - width : SIDE;
        int height = 26;
        g2.setColor(badge);
        g2.fillRoundRect(Math.max(0, x), (getHeight() - height) / 2, width, height, 16, 16);
        g2.dispose();
      }
      super.paintComponent(g);
    }
  }

  /** A tinted circle with the first letter of a user's name. */
  public static Icon userIcon(String username) {
    return new UserIcon(username.toUpperCase(Locale.ROOT));
  }

  private static final class UserIcon implements Icon {
    private static final int SIZE = 28;
    private final String letter;

    UserIcon(String name) {
      this.letter = name.isEmpty() ? "" : name.substring(0, name.offsetByCodePoints(0, 1));
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      g2.setColor(AppStyle.withAlpha(AppStyle.ACCENT, 70));
      g2.fillOval(x, y, SIZE, SIZE);
      g2.setColor(AppStyle.TEXT);
      g2.setFont(AppStyle.fontFor(AppStyle.SMALL_BOLD, letter));
      int width = g2.getFontMetrics().stringWidth(letter);
      int ascent = g2.getFontMetrics().getAscent();
      int height = g2.getFontMetrics().getHeight();
      g2.drawString(letter, x + (SIZE - width) / 2, y + (SIZE - height) / 2 + ascent);
      g2.dispose();
    }

    @Override
    public int getIconWidth() {
      return SIZE;
    }

    @Override
    public int getIconHeight() {
      return SIZE;
    }
  }
}
