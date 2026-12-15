package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import java.util.ArrayList;

/** Local car-end profile, shared by both series. ConnBlock selects a column and rotates it.
 * The 12/16 wide passage starts at the actual floor (12) and ends at the lintel (44). */
final class ShinkansenEnd {
    private ShinkansenEnd() {}

    static double[][] row(int row) {
        var boxes = new ArrayList<double[]>();
        for (var column : new Props.Conn[]{Props.Conn.SINGLE, Props.Conn.LEFT, Props.Conn.MIDDLE, Props.Conn.RIGHT}) {
            int c = column.ordinal();
            double y = row == 0 ? 12 : 0;
            if (row == 0) boxes.add(Shape.b(0, 3, 0, 16, 12, 16, c));
            if (column == Props.Conn.LEFT || column == Props.Conn.RIGHT) {
                boxes.add(Shape.b(0, y, 2, 16, 16, 3.2, c));
                double x = column == Props.Conn.RIGHT ? 0 : 14.8;
                boxes.add(Shape.b(x, y, 3.2, x + 1.2, 16, 16, c));
                continue;
            }
            // SINGLE uses the middle model too. Keep jambs, rubber seals and header solid.
            boxes.add(Shape.b(0, y, 2, 2, 16, 3.2, c));
            boxes.add(Shape.b(14, y, 2, 16, 16, 3.2, c));
            if (row != 0) {
                double high = row == 2 ? 13 : 16;
                boxes.add(Shape.b(1, 0, 0, 2, high, 2, c));
                boxes.add(Shape.b(14, 0, 0, 15, high, 2, c));
            }
            if (row == 2) {
                boxes.add(Shape.b(2, 12, 2, 14, 16, 3.2, c));
                boxes.add(Shape.b(2, 12, 0, 14, 13, 2, c));
            }
        }
        return boxes.toArray(double[][]::new);
    }
}
