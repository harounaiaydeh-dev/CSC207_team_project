package view.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Path2D;
import org.junit.jupiter.api.Test;

class ChartStyleTest {
  /** A curve that dips below a low point would show a value the portfolio never had. */
  @Test
  void aCurveNeverGoesPastTheValuesItConnects() {
    double[] x = {0, 10, 20, 30, 40, 55};
    double[] y = {50, 50, 90, 88, 20, 20};

    Path2D curve = ChartStyle.curve(x, y);

    double[] point = new double[6];
    for (FlatteningPathIterator i = new FlatteningPathIterator(curve.getPathIterator(null), 0.1);
        !i.isDone();
        i.next()) {
      i.currentSegment(point);
      int left = 0;
      while (left < x.length - 2 && point[0] > x[left + 1]) {
        left++;
      }
      assertTrue(point[1] >= Math.min(y[left], y[left + 1]) - 0.01, "too low at " + point[0]);
      assertTrue(point[1] <= Math.max(y[left], y[left + 1]) + 0.01, "too high at " + point[0]);
    }
    assertEquals(55, curve.getCurrentPoint().getX());
    assertEquals(20, curve.getCurrentPoint().getY());
  }
}
