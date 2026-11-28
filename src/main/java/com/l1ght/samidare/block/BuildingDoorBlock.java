package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

import static com.l1ght.samidare.block.Shape.b;

/** Approximate collision volumes for the frame and moving parts of the exported door models. */
public class BuildingDoorBlock extends ExportedMultiBlock.Gate {
    public enum Kind {
        HINGED, FRAMELESS, FOLDING, SLIDING, DOUBLE, AUTOMATIC, SHUTTER, RESTAURANT;

        public static Kind forId(String id) {
            return switch (id) {
                case "door_frameless_glass" -> FRAMELESS;
                case "door_bath_fold" -> FOLDING;
                case "door_sliding", "door_senbon_koshi" -> SLIDING;
                case "door_double", "door_double_glass" -> DOUBLE;
                case "door_sliding_automatic" -> AUTOMATIC;
                case "door_roller_shutter" -> SHUTTER;
                case "restaurant_service_door" -> RESTAURANT;
                default -> HINGED;
            };
        }

        private boolean hinged() {
            return this == HINGED || this == FRAMELESS || this == FOLDING || this == RESTAURANT;
        }
    }

    private final Kind kind;

    public BuildingDoorBlock(Properties properties, int width, Kind kind) {
        super(properties, width, 2, true, kind.hinged());
        this.kind = kind;
    }

    @Override
    protected double[][] boxes(BlockState state) {
        boolean open = state.getValue(BlockStateProperties.OPEN);
        boolean right = kind.hinged() && state.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.RIGHT;
        List<double[]> parts = new ArrayList<>();
        switch (kind) {
            case SLIDING -> {
                frame(parts, 3, 31.1, .30, true, true);
                parts.add(b(open ? 11.40 : .88, .34, .20, open ? 18.86 : 8.34, 31.05, 1.18));
                parts.add(b(open ? 12.18 : 7.66, .34, 1.48, open ? 19.64 : 15.12, 31.05, 2.58));
            }
            case FOLDING -> {
                frame(parts, 2.2, 31.22, .19, true, true);
                if (open) {
                    parts.add(b(12.24, .24, 1.68, 13.64, 31.12, 8.76));
                    parts.add(b(13.80, .24, 1.68, 15.20, 31.12, 8.76));
                } else parts.add(b(.88, .24, .20, 15.12, 31.12, 1.60));
            }
            case FRAMELESS -> {
                frame(parts, 2.2, 31.22, .19, true, true);
                parts.add(open ? b(14.435, .36, 1.71, 14.565, 30.98, 15.89)
                        : b(.91, .36, .835, 15.09, 30.98, .965));
            }
            case HINGED -> {
                frame(parts, 2.2, 31.22, .19, true, true);
                parts.add(open ? b(13.80, .24, 1.68, 15.20, 31.12, 15.92)
                        : b(.88, .24, .20, 15.12, 31.12, 1.60));
            }
            case DOUBLE -> {
                boolean first = colOf(state) == 0;
                frame(parts, 2.2, 31.22, .19, first, !first);
                double[] leaf = open ? b(13.80, .24, 1.68, 15.20, 31.12, 16.76)
                        : b(.04, .24, .20, 15.12, 31.12, 1.60);
                parts.add(first ? mirror(leaf) : leaf);
            }
            case AUTOMATIC -> {
                boolean first = colOf(state) == 0;
                frame(parts, 3.4, 29.25, .24, first, !first);
                parts.add(first ? b(.88, .24, .11, 8.42, 29.35, 1.13)
                        : b(7.58, .24, .11, 15.12, 29.35, 1.13));
                parts.add(first ? b(open ? .88 : 8.02, .24, 1.47, open ? 8.79 : 15.93, 29.25, 2.34)
                        : b(open ? 7.21 : .07, .24, 1.47, open ? 15.12 : 7.98, 29.25, 2.34));
            }
            case SHUTTER -> {
                parts.add(b(0, 0, .22, 1.45, 29.89, 2.28));
                parts.add(b(14.55, 0, .22, 16, 29.89, 2.28));
                parts.add(b(0, 29.79, -.12, 16, 31.64, 2.56));
                parts.add(b(.46, open ? 29.22 : 0, .75, 15.54, 29.89, 1.77));
            }
            case RESTAURANT -> parts.add(open ? b(14.15, 0, 0, 16.30, 32, 16)
                    : b(.15, 0, .10, 15.85, 31.85, 1.75));
        }
        if (right) parts.replaceAll(BuildingDoorBlock::mirror);
        return Shape.inRow(parts.toArray(double[][]::new), rowOf(state));
    }

    private static void frame(List<double[]> parts, double depth, double head, double sill, boolean left, boolean right) {
        if (left) parts.add(b(0, 0, -.18, .82, 32, depth));
        if (right) parts.add(b(15.18, 0, -.18, 16, 32, depth));
        parts.add(b(0, 0, -.18, 16, sill, depth));
        parts.add(b(0, head, -.18, 16, 32, depth));
    }

    private static double[] mirror(double[] box) {
        return b(16 - box[3], box[1], box[2], 16 - box[0], box[4], box[5]);
    }

}
