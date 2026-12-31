package view.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** Checks the top bar and the segmented picker, which replace Swing's own tabs and drop-downs. */
class NavigationControlsTest {
  @Test
  void topBarLinksAndTabsStayInStep() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          JTabbedPane tabs = new JTabbedPane();
          tabs.addTab("One", new JPanel());
          tabs.addTab("Two", new JPanel());
          TopBar topBar = new TopBar(new JLabel("user"));
          topBar.navigate(tabs);
          List<JButton> links = buttons(topBar);
          assertEquals(2, links.size());
          assertEquals("One", links.get(0).getText());
          assertEquals("Current screen", descriptionOf(links.get(0)));

          links.get(1).doClick();
          assertEquals(1, tabs.getSelectedIndex());
          assertEquals("Current screen", descriptionOf(links.get(1)));

          tabs.setSelectedIndex(0);
          assertEquals("Current screen", descriptionOf(links.get(0)));
        });
  }

  @Test
  void datesReadAsWordsAndOtherTextIsLeftAlone() {
    assertEquals("5 Jan 2026", AppStyle.dateLabel(LocalDate.of(2026, 1, 5)));
    assertEquals(
        "5 Jan 2026 to 31 Dec 2026, 10 days",
        AppStyle.withDateLabels("2026-01-05 to 2026-12-31, 10 days"));
    assertEquals("Lot 2026-13-45", AppStyle.withDateLabels("Lot 2026-13-45"));
  }

  @Test
  void unknownAssetClassesKeepTheirName() {
    assertEquals("Commodities", AppStyle.assetClassName("COMMODITY"));
    assertEquals("CRYPTO", AppStyle.assetClassName("CRYPTO"));
  }

  @Test
  void segmentsCanBeClickedOrChosenWithTheArrowKeys() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          SegmentedBox box = new SegmentedBox("BUY", "SELL");
          box.setSize(200, 38);
          List<Object> chosen = new ArrayList<>();
          box.addActionListener(e -> chosen.add(box.getSelectedItem()));

          press(box, 150);
          assertEquals("SELL", box.getSelectedItem());
          press(box, 20);
          assertEquals("BUY", box.getSelectedItem());
          assertEquals(List.of("SELL", "BUY"), chosen);

          arrow(box, "segmentRIGHT");
          assertEquals("SELL", box.getSelectedItem());
          arrow(box, "segmentRIGHT");
          assertEquals("SELL", box.getSelectedItem(), "stops at the last segment");

          box.setEnabled(false);
          press(box, 20);
          assertEquals("SELL", box.getSelectedItem(), "ignores clicks while disabled");
        });
  }

  @Test
  void segmentsCanBeReadByAssistiveTechnology() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          SegmentedBox box = new SegmentedBox("1M", "3M");
          box.getAccessibleContext().setAccessibleName("Chart range");
          assertEquals("Chart range", box.getAccessibleContext().getAccessibleName());
          assertEquals(0, box.getAccessibleContext().getAccessibleChildrenCount());
        });
  }

  @Test
  void bundledFontsLoad() {
    assertTrue(AppStyle.BASE.getFamily().startsWith("Outfit"), AppStyle.BASE.getFamily());
    assertTrue(AppStyle.NUMBER.getFamily().startsWith("IBM Plex Mono"));
  }

  private static void press(SegmentedBox box, int x) {
    box.dispatchEvent(
        new MouseEvent(box, MouseEvent.MOUSE_PRESSED, 0, 0, x, 10, 1, false, MouseEvent.BUTTON1));
  }

  private static void arrow(SegmentedBox box, String action) {
    box.getActionMap().get(action).actionPerformed(new ActionEvent(box, 0, action));
  }

  private static String descriptionOf(JButton link) {
    return link.getAccessibleContext().getAccessibleDescription();
  }

  private static List<JButton> buttons(Container container) {
    List<JButton> found = new ArrayList<>();
    for (Component child : container.getComponents()) {
      if (child instanceof JButton) {
        found.add((JButton) child);
      } else if (child instanceof Container) {
        found.addAll(buttons((Container) child));
      }
    }
    return found;
  }
}
