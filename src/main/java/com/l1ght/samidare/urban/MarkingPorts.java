package com.l1ght.samidare.urban;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** Select a compatible tile at placement without rewriting any existing stripes. */
final class MarkingPorts {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Map<String, Map<String, long[]>> PORTS = load();
    // The old straight piece occupies x=1..5 and x=9..13, scaled to the 64-texel comparison grid.
    private static final long ZEBRA = 0x000ffff0000ffff0L;
    private static final long[] STRAIGHT = {ZEBRA, 0L, ZEBRA, 0L};

    static BlockState match(StreetBlock block, BlockState preferred, BlockPlaceContext context) {
        var family = PORTS.get(block.id());
        if (family == null || context.getPlayer() != null && context.getPlayer().isSecondaryUseActive()) return preferred;
        var world = context.getLevel();
        var pos = context.getClickedPos();
        long[] neighbors = new long[4];
        int known = 0;
        boolean hasPaint = false;
        for (int edge = 0; edge < 4; edge++) {
            BlockPos at = pos.relative(SIDES[edge]);
            if (!world.hasChunkAt(at)) continue;
            var state = world.getBlockState(at);
            long[] signature = signature(state);
            if (signature == null) continue;
            neighbors[edge] = signature[(edge + 2) & 3];
            hasPaint |= neighbors[edge] != 0;
            known |= 1 << edge;
        }
        if (!hasPaint) return preferred;
        BlockState best = preferred;
        Direction front = preferred.getValue(StreetBlock.FACING);
        int bestScore = score(rotate(family.get(block.form(preferred)), front), neighbors, known);
        for (int turn = 0; turn < 4; turn++, front = front.getClockWise()) {
            for (var entry : family.entrySet()) {
                var ports = rotate(entry.getValue(), front);
                int score = score(ports, neighbors, known);
                if (score < bestScore && score <= 4) {
                    best = block.state(entry.getKey(), front);
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private static int score(long[] candidate, long[] neighbors, int known) {
        int penalty = 0;
        for (int i = 0; i < 4; i++) if ((known & 1 << i) != 0) {
            penalty += Long.bitCount(candidate[i] ^ neighbors[i]);
        }
        return penalty;
    }

    private static long[] signature(BlockState state) {
        if (state.getBlock() instanceof StreetBlock street && PORTS.containsKey(street.id())) {
            return rotate(PORTS.get(street.id()).get(street.form(state)), state.getValue(StreetBlock.FACING));
        }
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("samidare") && id.getPath().equals("road_crosswalk")
                ? rotate(STRAIGHT, state.getValue(StreetBlock.FACING)) : null;
    }

    private static long[] rotate(long[] edges, Direction front) {
        for (int i = 0; i < UrbanParts.turns(front); i++) {
            // UrbanParts turns west first: (x,z) -> (z,63-x) for a texture cell.
            edges = new long[]{edges[1], Long.reverse(edges[2]), edges[3], Long.reverse(edges[0])};
        }
        return edges;
    }

    private static Map<String, Map<String, long[]>> load() {
        try (var input = MarkingPorts.class.getResourceAsStream("/assets/samidare/marking_ports.json");
                var reader = new InputStreamReader(java.util.Objects.requireNonNull(input), StandardCharsets.UTF_8)) {
            var json = new Gson().fromJson(reader, JsonObject.class);
            var data = new LinkedHashMap<String, Map<String, long[]>>();
            json.entrySet().forEach(family -> {
                var forms = new LinkedHashMap<String, long[]>();
                family.getValue().getAsJsonObject().entrySet().forEach(entry -> {
                    var edges = entry.getValue().getAsJsonArray();
                    var bits = new long[4];
                    for (int i = 0; i < 4; i++) bits[i] = Long.parseUnsignedLong(edges.get(i).getAsString(), 16);
                    forms.put(entry.getKey(), bits);
                });
                data.put(family.getKey(), forms);
            });
            return data;
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private MarkingPorts() {}
}
