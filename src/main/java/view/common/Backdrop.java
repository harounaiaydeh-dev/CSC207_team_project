package view.common;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * The glowing background of the app: green while the portfolio is up and red while it is down. The
 * screens on top of it are see-through, so their cards look like separate bubbles.
 */
public class Backdrop extends JPanel {
  /** Puts the glow behind the bottom of the screen. */
  public static final double LOW = 0.9;

  /** Puts the glow behind the middle of the screen, where the dashboard's chart is. */
  public static final double MIDDLE = 0.56;

  private static final String GLOW = "backdropGlow";

  private double glow = LOW;

  /** The background is drawn once and kept, because drawing it is slow. */
  private BufferedImage picture;

  private boolean pictureLosing;
  private double pictureGlow;

  /** Creates an empty background with the glow at the bottom. */
  public Backdrop(LayoutManager layout) {
    super(layout);
    setBackground(AppStyle.PAGE);
  }

  /** Puts a single screen on a background of its own, for windows that show just that screen. */
  public static Backdrop around(JComponent screen) {
    Backdrop backdrop = new Backdrop(new BorderLayout());
    backdrop.add(screen, BorderLayout.CENTER);
    backdrop.showGlowFor(screen);
    return backdrop;
  }

  /** Says where the glow should be while a screen is shown; without this it is at the bottom. */
  public static void placeGlow(JComponent screen, double height) {
    screen.putClientProperty(GLOW, height);
  }

  /** Moves the glow to where the given screen wants it. */
  public final void showGlowFor(JComponent screen) {
    Object wanted = screen.getClientProperty(GLOW);
    glow = wanted instanceof Double ? (Double) wanted : LOW;
    repaint();
  }

  @Override
  protected void paintComponent(Graphics g) {
    if (getWidth() <= 0 || getHeight() <= 0) {
      return;
    }
    if (picture == null
        || picture.getWidth() != getWidth()
        || picture.getHeight() != getHeight()
        || pictureLosing != Mood.isLosing()
        || pictureGlow != glow) {
      picture = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
      pictureLosing = Mood.isLosing();
      pictureGlow = glow;
      Graphics2D canvas = picture.createGraphics();
      draw(canvas, pictureLosing);
      canvas.dispose();
    }
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    g2.drawImage(picture, 0, 0, null);
    g2.dispose();
  }

  private void draw(Graphics2D g, boolean losing) {
    int width = getWidth();
    int height = getHeight();
    g.setPaint(
        new LinearGradientPaint(
            0,
            0,
            0,
            Math.max(1, height),
            new float[] {0f, 0.5f, 1f},
            losing
                ? new Color[] {new Color(0x080304), new Color(0x2C0810), new Color(0x44101C)}
                : new Color[] {new Color(0x020605), new Color(0x06281C), new Color(0x0A3B2A)}));
    g.fillRect(0, 0, width, height);

    double y = height * glow;
    paintGlow(
        g,
        width * 0.1,
        y,
        width * 0.59,
        height * 0.5,
        new float[] {0f, 0.4f, 1f},
        losing
            ? new Color[] {rgba(0xE23C78, 255), rgba(0x821446, 204), rgba(0x821446, 0)}
            : new Color[] {rgba(0x1BC7A6, 255), rgba(0x0C7868, 204), rgba(0x0C7868, 0)});
    paintGlow(
        g,
        width * 0.68,
        y,
        width * 0.7,
        height * 0.48,
        new float[] {0f, 0.26f, 0.52f, 1f},
        losing
            ? new Color[] {
              rgba(0xFF8A78, 255), rgba(0xEB3E52, 255), rgba(0xA01C38, 191), rgba(0x4A0A1C, 0)
            }
            : new Color[] {
              rgba(0x4FF0A8, 255), rgba(0x1FCF84, 255), rgba(0x129660, 191), rgba(0x084630, 0)
            });
  }

  /** Paints an oval glow that fades out towards its edge. */
  private void paintGlow(
      Graphics2D g,
      double x,
      double y,
      double radiusX,
      double radiusY,
      float[] stops,
      Color[] colours) {
    float radius = (float) Math.max(1, radiusY);
    AffineTransform oval = new AffineTransform();
    oval.translate(x, y);
    oval.scale(Math.max(1, radiusX) / radius, 1);
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setPaint(
        new RadialGradientPaint(
            new Point2D.Double(0, 0),
            radius,
            new Point2D.Double(0, 0),
            stops,
            colours,
            RadialGradientPaint.CycleMethod.NO_CYCLE,
            RadialGradientPaint.ColorSpaceType.SRGB,
            oval));
    g2.fillRect(0, 0, getWidth(), getHeight());
    g2.dispose();
  }

  private static Color rgba(int rgb, int alpha) {
    return AppStyle.withAlpha(new Color(rgb), alpha);
  }
}
