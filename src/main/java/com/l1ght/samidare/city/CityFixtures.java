package com.l1ght.samidare.city;

import com.google.gson.Gson;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.Shape;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class CityFixtures {
    public static final List<Spec> ALL;
    public static final Map<String, Spec> BY_ID;

    static {
        try (var stream = Objects.requireNonNull(CityFixtures.class.getResourceAsStream("/assets/samidare/city_fixtures.json"));
                var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            ALL = List.of(new Gson().fromJson(reader, Spec[].class));
            BY_ID = ALL.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Spec::id, spec -> spec));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    public record Layout(int width, int depth, int height) {
        public int cells() {
            return width * depth * height;
        }

        public int x(int part) {
            return part % width;
        }

        public int y(int part) {
            return part / width % height;
        }

        public int z(int part) {
            return part / (width * height);
        }

        public BlockPos offset(int part, Direction front) {
            return BlockPos.ZERO.relative(front.getClockWise(), x(part)).above(y(part))
                    .relative(front.getOpposite(), z(part));
        }
    }

    public record Spec(int number, String id, String tab, String zh, String ja, String en, String mount,
            int width, int depth, int height, Layout legacy_layout, List<String> sequence, boolean editable,
            Map<String, int[]> pose_shapes, double[][][] shapes, Map<String, Map<String, double[]>> pivots,
            List<Integer> placement_parts, List<Integer> legacy_placement_parts) {
        public Layout layout() { return new Layout(width, depth, height); }
        public int cells() { return width * depth * height; }
        public int legacyCells() { return legacy_layout == null ? 0 : legacy_layout.cells(); }

        public double[][] boxes(String pose, int part) {
            return shapes[pose_shapes.get(pose)[part]];
        }

        public Vec3 pivot(String pose, String name) {
            double[] point = pivots.getOrDefault(pose, Map.of()).get(name);
            return point == null ? Vec3.ZERO : new Vec3(point[0], point[1], point[2]);
        }

        public boolean needsEntity() {
            return editable || switch (number) {
                case 8, 12, 14, 16, 29, 32, 33 -> true;
                default -> false;
            };
        }

        public String name(int language) {
            return language == 0 ? zh : language == 1 ? ja : en;
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, path);
    }

    public static Vec3 local(Vec3 point, BlockPos anchor, Direction front) {
        double x = (point.x - anchor.getX()) * 16 - 8;
        double z = (point.z - anchor.getZ()) * 16 - 8;
        return new Vec3(8 + x * front.getClockWise().getStepX() + z * front.getClockWise().getStepZ(),
                (point.y - anchor.getY()) * 16,
                8 + x * front.getOpposite().getStepX() + z * front.getOpposite().getStepZ());
    }

    public static Vec3 world(Vec3 point, BlockPos anchor, Direction front) {
        double x = point.x - 8, z = point.z - 8;
        return Vec3.atBottomCenterOf(anchor).add(
                (x * front.getClockWise().getStepX() + z * front.getOpposite().getStepX()) / 16,
                point.y / 16,
                (x * front.getClockWise().getStepZ() + z * front.getOpposite().getStepZ()) / 16);
    }

    private CityFixtures() {}
}
