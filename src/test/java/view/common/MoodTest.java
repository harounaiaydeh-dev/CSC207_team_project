package view.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Checks that the whole look turns green or red with the portfolio. */
class MoodTest {
  @AfterEach
  void backToGreen() {
    Mood.setLosing(false);
  }

  @Test
  void theAccentFollowsTheMood() {
    assertFalse(Mood.isLosing());
    int green = AppStyle.ACCENT.getRGB();
    assertTrue(AppStyle.ACCENT.getGreen() > AppStyle.ACCENT.getRed());

    Mood.setLosing(true);
    assertTrue(AppStyle.ACCENT.getRed() > AppStyle.ACCENT.getGreen());

    Mood.setLosing(false);
    assertEquals(green, AppStyle.ACCENT.getRGB());
  }

  @Test
  void gainsStayGreenAndLossesStayRedInEitherMood() {
    int gain = AppStyle.SUCCESS_TEXT.getRGB();
    int loss = AppStyle.ERROR_TEXT.getRGB();
    Mood.setLosing(true);
    assertEquals(gain, AppStyle.SUCCESS_TEXT.getRGB());
    assertEquals(loss, AppStyle.ERROR_TEXT.getRGB());
  }

  @Test
  void theBackgroundIsRepaintedInTheNewColour() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          Backdrop backdrop = new Backdrop(null);
          backdrop.setSize(400, 300);
          Color up = glowOf(backdrop);
          assertTrue(up.getGreen() > up.getRed() + 40, up.toString());

          Mood.setLosing(true);
          Color down = glowOf(backdrop);
          assertTrue(down.getRed() > down.getGreen() + 40, down.toString());
          assertNotEquals(up, down);
        });
  }

  private static Color glowOf(Backdrop backdrop) {
    BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = image.createGraphics();
    backdrop.paint(g);
    g.dispose();
    return new Color(image.getRGB(270, 270));
  }
}
