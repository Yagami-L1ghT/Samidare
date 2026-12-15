package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.Props;
import java.util.ArrayList;

/** The centre cells of these shells are intentionally hollow. For a single piece
 * (also used by the inventory), show the physical left panel, never the void.
 * Do not change LEFT/MIDDLE/RIGHT, which are stored in the assembled trains. */
public final class ShinkansenNose {
    private ShinkansenNose() {}

    public static boolean hollowCenter(String id) {
        return switch (id) {
            case "shinkansen_n700s_nose_z2_r1",
                    "shinkansen_n700s_nose_z3_r1",
                    "shinkansen_n700s_nose_z4_r1",
                    "shinkansen_n700s_nose_z5_r2",
                    "shinkansen_n700s_nose_z6_r1",
                    "shinkansen_n700s_nose_z6_r2",
                    "shinkansen_n700s_nose_z7_r1",
                    "shinkansen_n700s_nose_z7_r2",
                    "shinkansen_s0_nose_z1_r1",
                    "shinkansen_s0_nose_z3_r1",
                    "shinkansen_s0_nose_z3_r2",
                    "shinkansen_s0_nose_z4_r1",
                    "shinkansen_s0_nose_z4_r2" -> true;
            default -> false;
        };
    }

    static double[][] withSinglePanel(String id, double[][] boxes) {
        if (!hollowCenter(id)) return boxes;
        var result = new ArrayList<double[]>();
        for (var part : boxes) {
            if (part[6] == Props.Conn.SINGLE.ordinal()) continue;
            result.add(part);
            if (part[6] == Props.Conn.LEFT.ordinal()) {
                var isolated = part.clone();
                isolated[6] = Props.Conn.SINGLE.ordinal();
                result.add(isolated);
            }
        }
        return result.toArray(double[][]::new);
    }
}
