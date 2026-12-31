package view.common;

import java.awt.Window;

/**
 * Whether the signed-in user's portfolio is up or down overall. The whole app follows it: the
 * background and the accent colour are green while the portfolio is up and red while it is down.
 */
public final class Mood {
  private static volatile boolean losing;

  private Mood() {}

  /** Returns whether the portfolio is worth less than what was paid for it. */
  public static boolean isLosing() {
    return losing;
  }

  /** Switches the app between green (false) and red (true). */
  public static void setLosing(boolean nowLosing) {
    if (losing == nowLosing) {
      return;
    }
    losing = nowLosing;
    for (Window window : Window.getWindows()) {
      window.repaint();
    }
  }
}
