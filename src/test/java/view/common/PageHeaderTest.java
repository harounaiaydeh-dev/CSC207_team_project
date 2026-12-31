package view.common;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class PageHeaderTest {
  private static final String LONG = "You swing about as much as the market.";

  @Test
  void aLongHeadlineShrinksToFitANarrowWindow() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          PageHeader header = new PageHeader("Short", "Subtitle", new JLabel("user"));
          // Letters are rounded to whole pixels, so one width fitting does not mean all do.
          for (int width = 520; width < 760; width += 7) {
            header.setSize(width, 100);
            layOut(header);
            header.setText(LONG, "Subtitle");
            layOut(header);

            JLabel headline = headline(header);
            int needed = headline.getFontMetrics(headline.getFont()).stringWidth(LONG);
            assertTrue(needed <= headline.getWidth(), needed + " > " + headline.getWidth());
          }
        });
  }

  private static JLabel headline(Container container) {
    List<Container> open = new ArrayList<>(List.of(container));
    while (!open.isEmpty()) {
      for (Component child : open.remove(0).getComponents()) {
        if (child instanceof JLabel && LONG.equals(((JLabel) child).getText())) {
          return (JLabel) child;
        }
        open.add((Container) child);
      }
    }
    throw new AssertionError("No headline");
  }

  private static void layOut(Container container) {
    container.doLayout();
    for (Component child : container.getComponents()) {
      if (child instanceof Container) {
        layOut((Container) child);
      }
    }
  }
}
