package view.common;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import javax.swing.Icon;

/** The line icons of the screens, and the app's logo. */
public enum NavIcon {
  /** Four tiles. */
  DASHBOARD {
    @Override
    void draw(Graphics2D g) {
      g.drawRoundRect(2, 2, 6, 6, 2, 2);
      g.drawRoundRect(12, 2, 6, 6, 2, 2);
      g.drawRoundRect(2, 12, 6, 6, 2, 2);
      g.drawRoundRect(12, 12, 6, 6, 2, 2);
    }
  },
  /** A magnifying glass. */
  LOOKUP {
    @Override
    void draw(Graphics2D g) {
      g.drawOval(2, 2, 12, 12);
      g.drawLine(13, 13, 18, 18);
    }
  },
  /** A rising line. */
  PERFORMANCE {
    @Override
    void draw(Graphics2D g) {
      Path2D line = new Path2D.Double();
      line.moveTo(2, 15);
      line.lineTo(7.5, 9);
      line.lineTo(11.5, 12.5);
      line.lineTo(18, 5);
      g.draw(line);
      g.drawLine(13, 5, 18, 5);
      g.drawLine(18, 5, 18, 10);
    }
  },
  /** Two sliders. */
  REBALANCE {
    @Override
    void draw(Graphics2D g) {
      g.drawLine(2, 6, 9, 6);
      g.drawLine(15, 6, 18, 6);
      g.drawOval(9, 3, 6, 6);
      g.drawLine(2, 14, 5, 14);
      g.drawLine(11, 14, 18, 14);
      g.drawOval(5, 11, 6, 6);
    }
  },
  /** A shield. */
  RISK {
    @Override
    void draw(Graphics2D g) {
      Path2D shield = new Path2D.Double();
      shield.moveTo(10, 2);
      shield.lineTo(17, 4.5);
      shield.lineTo(17, 9.5);
      shield.curveTo(17, 14, 14, 16.8, 10, 18.2);
      shield.curveTo(6, 16.8, 3, 14, 3, 9.5);
      shield.lineTo(3, 4.5);
      shield.closePath();
      g.draw(shield);
    }
  };

  abstract void draw(Graphics2D g);

  /** Returns this icon, enlarged, in a tinted circle of the same colour. */
  public Icon inCircle(Color colour) {
    return new SquareIcon(56) {
      @Override
      void draw(Graphics2D g) {
        g.setColor(AppStyle.withAlpha(colour, 45));
        g.fillOval(0, 0, 56, 56);
        g.translate(15, 15);
        g.scale(1.3, 1.3);
        g.setColor(AppStyle.TEXT);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        NavIcon.this.draw(g);
      }
    };
  }

  /** Returns a small tick, for lists. */
  static Icon check(Color colour) {
    return new SquareIcon(12) {
      @Override
      void draw(Graphics2D g) {
        g.setColor(colour);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(2, 6, 5, 9);
        g.drawLine(5, 9, 10, 3);
      }
    };
  }

  /** Returns the app's logo: a peak drawn in one line. */
  public static Icon logo(int size) {
    return new SquareIcon(size) {
      @Override
      void draw(Graphics2D g) {
        g.scale(size / 28.0, size / 28.0);
        Path2D peak = new Path2D.Double();
        peak.moveTo(3, 21.5);
        peak.curveTo(9.5, 21.5, 9.5, 6.5, 14, 6.5);
        peak.curveTo(18.5, 6.5, 18.5, 21.5, 25, 21.5);
        g.setColor(AppStyle.ACCENT);
        g.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(peak);
      }
    };
  }

  /** An icon drawn in its own square, starting at (0, 0). */
  private abstract static class SquareIcon implements Icon {
    private final int size;

    SquareIcon(int size) {
      this.size = size;
    }

    abstract void draw(Graphics2D g);

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
      Graphics2D g2 = (Graphics2D) g.create();
      AppStyle.smooth(g2);
      g2.translate(x, y);
      draw(g2);
      g2.dispose();
    }

    @Override
    public int getIconWidth() {
      return size;
    }

    @Override
    public int getIconHeight() {
      return size;
    }
  }
}
