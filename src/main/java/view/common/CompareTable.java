package view.common;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** A small table of measures: a name with a short note under it, and two numbers beside it. */
public class CompareTable extends JPanel {
  private int rows;

  /**
   * Creates a table with only its heading row.
   *
   * @param first says what the first column of numbers is
   * @param second says what the second column of numbers is
   */
  public CompareTable(JLabel first, JLabel second) {
    super(new GridBagLayout());
    setOpaque(false);
    for (JLabel label : new JLabel[] {first, second}) {
      label.setFont(AppStyle.SMALL);
      label.setForeground(AppStyle.MUTED);
      label.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 5));
    }
    add(new JLabel(" "), at(0));
    add(rightAligned(first), at(1));
    add(rightAligned(second), at(2));
    rows++;
  }

  /**
   * Adds a row.
   *
   * @param name what is measured, in everyday words
   * @param note a smaller second line, such as the technical name
   * @param explanation shown when the pointer is over the row
   * @param value the first number
   * @param other the second number, shown more quietly
   */
  public void addRow(JLabel name, JLabel note, String explanation, JLabel value, JLabel other) {
    JPanel words = new JPanel(new GridLayout(2, 1));
    words.setOpaque(false);
    name.setFont(AppStyle.CARD_TITLE.deriveFont(15f));
    name.setForeground(AppStyle.TEXT);
    note.setFont(AppStyle.SMALL.deriveFont(12f));
    note.setForeground(AppStyle.MUTED);
    words.add(name);
    words.add(note);
    value.setFont(AppStyle.NUMBER_BOLD.deriveFont(16f));
    value.setForeground(AppStyle.TEXT);
    other.setFont(AppStyle.NUMBER.deriveFont(14f));
    other.setForeground(AppStyle.MUTED);
    final JLabel[] numbers = {rightAligned(value), rightAligned(other)};
    words.setToolTipText(explanation);
    name.setToolTipText(explanation);
    note.setToolTipText(explanation);
    words.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, AppStyle.CARD_BORDER),
            BorderFactory.createEmptyBorder(2, 0, 3, 0)));
    add(words, at(0));
    for (int i = 0; i < numbers.length; i++) {
      numbers[i].setToolTipText(explanation);
      numbers[i].setBorder(
          BorderFactory.createCompoundBorder(
              BorderFactory.createMatteBorder(1, 0, 0, 0, AppStyle.CARD_BORDER),
              BorderFactory.createEmptyBorder(0, 14, 0, 5)));
      add(numbers[i], at(i + 1));
    }
    rows++;
  }

  private GridBagConstraints at(int column) {
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = column;
    c.gridy = rows;
    c.fill = GridBagConstraints.BOTH;
    c.weightx = column == 0 ? 1 : 0;
    c.insets = new Insets(0, 0, rows == 0 ? 6 : 0, 0);
    return c;
  }

  private static JLabel rightAligned(JLabel label) {
    label.setHorizontalAlignment(SwingConstants.TRAILING);
    return label;
  }
}
