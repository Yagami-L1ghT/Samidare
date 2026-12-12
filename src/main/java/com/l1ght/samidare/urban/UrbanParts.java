package com.l1ght.samidare.urban;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class UrbanParts {
    private static final Gson JSON = new Gson();
    private static final Catalog CATALOG = read("parts", Catalog.class);
    private static final Map<Long, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private UrbanParts() {}

    private record Catalog(Map<String, Family> families, Map<String, Recipe> recipes, double[][][] shapes) {}

    public record Family(List<String> names, String tab, @SerializedName("default") String defaultState,
                         List<String> variants, Rule auto, boolean ghost, String cycle,
                         @SerializedName("native") Map<String, NativeState> nativeStates) {}

    public record NativeState(String model, Map<String, String> properties, int rows) {}

    public record Rule(String type, List<String> styles, List<String> states, List<String> manual,
                       List<String> extras) {}

    public record Recipe(String family, String variant, int[][] cells) {
        int[] cell(BlockPos delta) {
            for (int[] sample : cells) {
                if (sample[0] == delta.getX() && sample[1] == delta.getY() && sample[2] == delta.getZ()) return sample;
            }
            return null;
        }
    }

    public record Placement(String recipe, BlockPos anchor, int turns) {
        Recipe model() { return UrbanParts.recipe(recipe); }
        boolean authored() { return recipe.startsWith("@"); }
        int orientation() {
            if (!authored()) return turns;
            double angle = Double.parseDouble(recipe.split("/")[2]);
            return Math.abs(angle % 90) > .001 ? -1 : Math.floorMod((int) (angle / 90), 4);
        }
        double elevation() {
            if (!authored()) return anchor.getY();
            return anchor.getY() + Double.parseDouble(recipe.split("/")[3].split(",")[1]) / 16;
        }
        int[] cell(BlockPos pos) { return model().cell(rotate(pos.subtract(anchor), -turns)); }
        BlockPos position(int[] cell) {
            return anchor.offset(rotate(new BlockPos(cell[0], cell[1], cell[2]), turns));
        }
        Placement change(String variant) {
            String next = model().family() + '/' + variant;
            if (!authored()) return new Placement(next, anchor, turns);
            var fields = recipe.split("/");
            String sceneVariant = '@' + next + '/' + fields[2] + '/' + fields[3];
            if (UrbanParts.recipe(sceneVariant) != null) return new Placement(sceneVariant, anchor, 0);
            double yaw = Double.parseDouble(fields[2]);
            int rotation = Math.floorMod((int) (yaw / 90), 4);
            var pivot = fields[3].split(",");
            double x = Double.parseDouble(pivot[0]) - (rotation == 2 || rotation == 3 ? 16 : 0);
            double y = Double.parseDouble(pivot[1]);
            double z = Double.parseDouble(pivot[2]) - (rotation == 1 || rotation == 2 ? 16 : 0);
            if (Math.abs(yaw % 90) > .001 || !onGrid(x) || !onGrid(y) || !onGrid(z)) return this;
            var origin = anchor.offset((int) Math.rint(x / 16), (int) Math.rint(y / 16), (int) Math.rint(z / 16));
            return new Placement(next, origin, rotation);
        }
    }

    private static boolean onGrid(double units) {
        return Math.abs(units / 16 - Math.rint(units / 16)) < .0001;
    }

    public static Map<String, Family> families() { return CATALOG.families(); }
    public static Recipe recipe(String key) { return CATALOG.recipes().get(key); }
    static Family family(String key) { return families().get(key); }

    public static void translations(int language, BiConsumer<String, String> add) {
        families().forEach((id, family) -> {
            if (family.nativeStates() == null) add.accept("block.samidare." + id, family.names().get(language));
        });
    }

    public static <T> T read(String name, Class<T> format) {
        try (var bytes = Objects.requireNonNull(UrbanParts.class.getResourceAsStream("/data/samidare/urban_city/" + name + ".json.gz"));
             var input = new InputStreamReader(new GZIPInputStream(bytes), StandardCharsets.UTF_8)) {
            return Objects.requireNonNull(JSON.fromJson(input, format));
        } catch (IOException error) {
            throw new IllegalStateException("Unable to read Samidare street assets " + name, error);
        }
    }

    public static BlockPos rotate(BlockPos pos, int turns) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return switch (turns & 3) {
            case 1 -> new BlockPos(z, y, -x);
            case 2 -> new BlockPos(-x, y, -z);
            case 3 -> new BlockPos(-z, y, x);
            default -> pos;
        };
    }

    static Direction rotate(Direction direction, int turns) {
        for (int i = 0; i < (turns & 3); i++) direction = direction.getCounterClockWise();
        return direction;
    }

    static int turns(Direction direction) {
        return switch (direction) {
            case WEST -> 1;
            case SOUTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
    }

    static VoxelShape shape(int index, int rotation) {
        return SHAPES.computeIfAbsent((long) index * 4 + (rotation & 3), ignored -> {
            VoxelShape out = Shapes.empty();
            for (double[] box : CATALOG.shapes()[index]) {
                double minX = box[0], minZ = box[2], maxX = box[3], maxZ = box[5];
                for (int i = 0; i < (rotation & 3); i++) {
                    double low = minX, high = maxX;
                    minX = minZ;
                    maxX = maxZ;
                    minZ = 16 - high;
                    maxZ = 16 - low;
                }
                out = Shapes.joinUnoptimized(out, Shapes.box(minX / 16, box[1] / 16, minZ / 16,
                        maxX / 16, box[4] / 16, maxZ / 16), BooleanOp.OR);
            }
            return out.optimize();
        });
    }
}
