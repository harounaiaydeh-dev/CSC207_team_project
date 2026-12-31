package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicPasswordFieldUI;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.plaf.basic.ComboPopup;

/** The rounded dark look of text fields, password fields and drop-downs. */
final class RoundedFields {
  private static final int ARC = 18;

  private RoundedFields() {}

  /** Paints the field's rounded background, with an accent outline while it has the focus. */
  private static void paintField(Graphics g, JComponent field, boolean focused) {
    Graphics2D g2 = (Graphics2D) g.create();
    AppStyle.smooth(g2);
    g2.setColor(field.isEnabled() ? AppStyle.RAISED : AppStyle.DISABLED_BACKGROUND);
    g2.fillRoundRect(0, 0, field.getWidth() - 1, field.getHeight() - 1, ARC, ARC);
    boolean invalid = AppStyle.isInvalid(field);
    Color outline = focused ? AppStyle.ACCENT : AppStyle.FIELD_BORDER;
    g2.setColor(invalid ? AppStyle.ERROR_TEXT : outline);
    g2.setStroke(new BasicStroke(focused || invalid ? 1.5f : 1f));
    g2.drawRoundRect(0, 0, field.getWidth() - 1, field.getHeight() - 1, ARC, ARC);
    g2.dispose();
  }

  /** The look of a text field. */
  static final class TextUi extends BasicTextFieldUI {
    @Override
    protected void paintSafely(Graphics g) {
      paintField(g, getComponent(), getComponent().isFocusOwner());
      super.paintSafely(g);
    }
  }

  /** The look of a password field. */
  static final class PasswordUi extends BasicPasswordFieldUI {
    @Override
    protected void paintSafely(Graphics g) {
      paintField(g, getComponent(), getComponent().isFocusOwner());
      super.paintSafely(g);
    }
  }

  /** The look of a drop-down: a rounded field with a small arrow, and a dark list. */
  static final class ComboUi extends BasicComboBoxUI {
    @Override
    protected JButton createArrowButton() {
      JButton arrow =
          new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
              Graphics2D g2 = (Graphics2D) g.create();
              AppStyle.smooth(g2);
              g2.setColor(comboBox.isEnabled() ? AppStyle.MUTED : AppStyle.DISABLED_TEXT);
              g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
              double x = getWidth() / 2.0 - 1;
              double y = getHeight() / 2.0;
              Path2D chevron = new Path2D.Double();
              chevron.moveTo(x - 4, y - 2);
              chevron.lineTo(x, y + 2);
              chevron.lineTo(x + 4, y - 2);
              g2.draw(chevron);
              g2.dispose();
            }
          };
      AppStyle.makeFlat(arrow);
      arrow.setBorder(null);
      return arrow;
    }

    /** Overlaps the text's right-hand padding with the arrow, so short boxes show more text. */
    @Override
    protected Rectangle rectangleForCurrentValue() {
      Rectangle bounds = super.rectangleForCurrentValue();
      bounds.width += 10;
      return bounds;
    }

    @Override
    protected ListCellRenderer<Object> createRenderer() {
      return new ItemRenderer();
    }

    @Override
    protected ComboPopup createPopup() {
      ComboPopup popup = super.createPopup();
      JList<?> list = popup.getList();
      list.setBackground(AppStyle.RAISED);
      list.setSelectionBackground(AppStyle.RAISED_HOVER);
      list.setSelectionForeground(AppStyle.TEXT);
      ((JComponent) popup).setBorder(BorderFactory.createLineBorder(AppStyle.FIELD_BORDER));
      return popup;
    }

    @Override
    public void installUI(JComponent component) {
      super.installUI(component);
      // The previous look's renderer would paint light rows.
      comboBox.setRenderer(new ItemRenderer());
      comboBox.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
    }

    @Override
    public void paint(Graphics g, JComponent component) {
      paintField(g, component, comboBox.isFocusOwner() || isPopupVisible(comboBox));
      paintCurrentValue(g, rectangleForCurrentValue(), false);
    }

    @Override
    public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
      Object value = comboBox.getSelectedItem();
      Component cell = new ItemRenderer().getListCellRendererComponent(listBox, value, -1, false);
      cell.setForeground(comboBox.isEnabled() ? AppStyle.TEXT : AppStyle.DISABLED_TEXT);
      currentValuePane.paintComponent(
          g, cell, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, true);
    }
  }

  /** A drop-down item with the same padding as a text field. */
  private static final class ItemRenderer extends DefaultListCellRenderer {
    Component getListCellRendererComponent(
        JList<?> list, Object value, int index, boolean selected) {
      return getListCellRendererComponent(list, value, index, selected, false);
    }

    @Override
    public Component getListCellRendererComponent(
        JList<?> list, Object value, int index, boolean selected, boolean focused) {
      JLabel label =
          (JLabel) super.getListCellRendererComponent(list, value, index, selected, false);
      Color background = selected ? AppStyle.RAISED_HOVER : AppStyle.RAISED;
      label.setFont(AppStyle.BASE);
      label.setForeground(AppStyle.TEXT);
      label.setBackground(background);
      // The closed drop-down paints its own rounded background behind the text.
      label.setOpaque(index >= 0);
      label.setBorder(BorderFactory.createEmptyBorder(8, 11, 8, 11));
      return label;
    }
  }
}
