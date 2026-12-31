package view.common;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class TableStyleTest {
  @Test
  void columnsGetTheWidthTheirTextNeeds() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          Object[][] rows = {{"SPY", "5", "-$1,239.80 (-30.3%)"}, {"GOOGL", "12,500", "+$1.00"}};
          JTable table = new JTable(rows, new Object[] {"Ticker", "Shares", "Gain/Loss"});
          TableStyle.apply(table, 1, 2, new TableStyle.Cell());

          TableStyle.fitColumns(table);
          table.setSize(330, 100);
          table.doLayout();

          for (int row = 0; row < 2; row++) {
            for (int column = 0; column < 3; column++) {
              Component cell =
                  table.prepareRenderer(table.getCellRenderer(row, column), row, column);
              int needed = cell.getPreferredSize().width;
              int width = table.getColumnModel().getColumn(column).getWidth();
              assertTrue(needed <= width, rows[row][column] + ": " + needed + " > " + width);
            }
          }
        });
  }
}
