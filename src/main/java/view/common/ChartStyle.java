package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * The parts every chart shares. Charts are drawn straight on the glowing background, so their text
 * sits on small dark tags and their lines have a soft shadow; both stay readable wherever the glow
 * is.
 */
public final class ChartStyle {
  /** The height of a {@link #tag}. */
  public static final int TAG_HEIGHT = 24;

  /** Faint enough not to compete with the lines. */
  public static final Color GRID = new Color(255, 255, 255, 40);

  private static final int TAG_PADDING = 11;

  private ChartStyle() {}

  /**
   * Joins points with a smooth line that never goes above or below the points themselves, so it
   * cannot suggest a value that was never reached (a monotone cubic curve).
   */
  public static Path2D curve(double[] x, double[] y) {
    Path2D path = new Path2D.Double();
    path.moveTo(x[0], y[0]);
    double slope = 0;
    for (int i = 1; i < x.length; i++) {
      double before = steepness(x, y, i);
      double after = i + 1 < x.length ? steepness(x, y, i + 1) : 0;
      // Flat at every peak and trough; elsewhere no steeper than the gentler side allows.
      double next = before * after <= 0 ? 0 : 2 * before * after / (before + after);
      double third = (x[i] - x[i - 1]) / 3;
      path.curveTo(
          x[i - 1] + third,
          y[i - 1] + slope * third,
          x[i] - third,
          y[i] - next * third,
          x[i],
          y[i]);
      slope = next;
    }
    return path;
  }

  private static double steepness(double[] x, double[] y, int i) {
    double run = x[i] - x[i - 1];
    return run <= 0 ? 0 : (y[i] - y[i - 1]) / run;
  }

  /** Draws a chart line with a soft shadow under it. */
  public static void line(Graphics2D g, Shape line, Color colour, float width) {
    g.setStroke(new BasicStroke(width + 3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(new Color(0, 0, 0, 60));
    g.draw(AffineTransform.getTranslateInstance(0, 2).createTransformedShape(line));
    g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(colour);
    g.draw(line);
  }

  /** Draws a dashed line, for something to compare the main lines with. */
  public static void dashedLine(Graphics2D g, Shape line, Color colour, float width) {
    g.setStroke(
        new BasicStroke(
            width,
            BasicStroke.CAP_ROUND,
            BasicStroke.JOIN_ROUND,
            10f,
            new float[] {2.5f * width, 3f * width},
            0f));
    g.setColor(colour);
    g.draw(line);
  }

  /** Marks a point on a line with a dark dot that has a coloured ring. */
  public static void dot(Graphics2D g, double x, double y, Color ring) {
    g.setColor(ring);
    g.fill(new Ellipse2D.Double(x - 6, y - 6, 12, 12));
    g.setColor(AppStyle.CARD);
    g.fill(new Ellipse2D.Double(x - 3.5, y - 3.5, 7, 7));
  }

  /** Returns how wide a tag with this text is. */
  public static int tagWidth(Graphics2D g, String text) {
    return g.getFontMetrics(AppStyle.SMALL).stringWidth(text) + 2 * TAG_PADDING;
  }

  /** Draws text on a dark rounded tag whose top left corner is at the given point. */
  public static void tag(Graphics2D g, String text, double x, double y) {
    FontMetrics metrics = g.getFontMetrics(AppStyle.SMALL);
    g.setColor(AppStyle.CARD);
    g.fill(
        new RoundRectangle2D.Double(x, y, tagWidth(g, text), TAG_HEIGHT, TAG_HEIGHT, TAG_HEIGHT));
    g.setFont(AppStyle.SMALL);
    g.setColor(AppStyle.TEXT);
    double baseline = y + (TAG_HEIGHT - metrics.getHeight()) / 2.0 + metrics.getAscent();
    g.drawString(text, (float) (x + TAG_PADDING), (float) baseline);
  }

  /** Draws a value label beside its grid line, ending at the given position. */
  public static void axisLabel(Graphics2D g, String text, int right, int y) {
    tag(g, text, right - tagWidth(g, text), y - TAG_HEIGHT / 2.0);
  }

  /** Draws the vertical line that shows which date the pointer is on. */
  public static void crosshair(Graphics2D g, double x, double top, double bottom) {
    g.setStroke(new BasicStroke(1f));
    g.setColor(new Color(255, 255, 255, 130));
    g.draw(new Line2D.Double(x, top, x, bottom));
  }

  /**
   * Draws a dark box with details beside the crosshair, kept inside the chart.
   *
   * @param chart the chart being drawn
   * @param x where the crosshair is
   * @param y where the box should start
   * @param lines the text, with the date first
   */
  public static void details(Graphics2D g, Component chart, double x, int y, List<String> lines) {
    FontMetrics metrics = g.getFontMetrics(AppStyle.SMALL);
    int widest = lines.stream().mapToInt(metrics::stringWidth).max().orElse(0);
    int width = widest + 30;
    int step = metrics.getHeight() + 3;
    int height = lines.size() * step + 18;
    double boxX = x + 16 + width > chart.getWidth() ? x - 16 - width : x + 16;
    boxX = Math.max(0, boxX);
    double boxY = Math.max(0, Math.min(y, chart.getHeight() - height));
    g.setColor(AppStyle.CARD);
    g.fill(new RoundRectangle2D.Double(boxX, boxY, width, height, 26, 26));
    g.setFont(AppStyle.SMALL);
    double baseline = boxY + 10 + metrics.getAscent();
    for (int i = 0; i < lines.size(); i++) {
      g.setColor(i == 0 ? AppStyle.MUTED : AppStyle.TEXT);
      g.drawString(lines.get(i), (float) (boxX + 14), (float) (baseline + i * step));
    }
  }
}
