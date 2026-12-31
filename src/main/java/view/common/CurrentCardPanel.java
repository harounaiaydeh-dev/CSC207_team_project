package view.common;

import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import javax.swing.JPanel;

/** A see-through panel that takes the size of the card being shown, not of the largest one. */
public class CurrentCardPanel extends JPanel {
  /** Creates an empty panel; add the cards by name. */
  public CurrentCardPanel(CardLayout cards) {
    super(cards);
    setOpaque(false);
  }

  @Override
  public Dimension getPreferredSize() {
    for (Component card : getComponents()) {
      if (card.isVisible()) {
        return card.getPreferredSize();
      }
    }
    return super.getPreferredSize();
  }
}
