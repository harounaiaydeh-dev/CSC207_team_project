package view.common;

import java.awt.Color;

/**
 * A colour with two versions, one for each {@link Mood}. Components can keep using it like any
 * other colour, and it changes by itself when the mood does.
 */
final class MoodColour extends Color {
  private final int whenLosing;

  /**
   * Creates the colour.
   *
   * @param normal its red, green and blue while the portfolio is up, e.g. 0x3DF5A4
   * @param whenLosing the same while the portfolio is down
   */
  MoodColour(int normal, int whenLosing) {
    super(normal);
    this.whenLosing = 0xFF000000 | whenLosing;
  }

  /** Every other method of a colour is based on this one. */
  @Override
  public int getRGB() {
    return Mood.isLosing() ? whenLosing : super.getRGB();
  }
}
