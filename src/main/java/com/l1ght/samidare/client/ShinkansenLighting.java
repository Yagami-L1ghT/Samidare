package com.l1ght.samidare.client;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

final class ShinkansenLighting {
    private ShinkansenLighting() {}

    static void register(RegisterColorHandlersEvent.BlockTintSources event) {
        Block[] blocks = SamidareContent.BLOCKS_BY_ID.entrySet().stream()
                .filter(entry -> usesShellLighting(entry.getKey()))
                .map(entry -> entry.getValue().get())
                .toArray(Block[]::new);

        // The tint ID encodes XYZ weights and a vertical sign, not a palette offset.
        // BlockColors holds the list itself and indexes it on demand. Cache used IDs only.
        event.register(new java.util.AbstractList<net.minecraft.client.color.block.BlockTintSource>() {
            private final java.util.concurrent.ConcurrentMap<Integer, ShellTint> used = new java.util.concurrent.ConcurrentHashMap<>();
            @Override public int size() { return 1 << 17; }
            @Override public ShellTint get(int index) {
                return used.computeIfAbsent(java.util.Objects.checkIndex(index,size()), ShellTint::new);
            }
        }, blocks);
    }
    private record ShellTint(int index) implements net.minecraft.client.color.block.BlockTintSource {
        @Override public int color(net.minecraft.world.level.block.state.BlockState state) { return -1; }
        @Override public int colorInWorld(net.minecraft.world.level.block.state.BlockState state,
                net.minecraft.client.renderer.block.BlockAndTintGetter level, net.minecraft.core.BlockPos pos) {
            int x = index & 255;
            int y = (index >> 8) & 255;
            int z = 255 - x - y;
            Direction vertical = (index & (1 << 16)) == 0 ? Direction.UP : Direction.DOWN;
            if (state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.X) {
                int originalX = x;
                x = z;
                z = originalX;
            }
            int shade = Math.round(x * level.cardinalLighting().byFace(Direction.WEST)
                    + y * level.cardinalLighting().byFace(vertical) + z * level.cardinalLighting().byFace(Direction.NORTH));
            return 0xff000000 | shade * 0x010101;
        }
    }

    // Formed shell and flat passenger panels share the same direction weights. In Create's
    // VirtualRenderWorld getShade() is neutral; the moving train still gets its real lightmap.
    private static boolean usesShellLighting(String id) {
        return id.startsWith("shinkansen_") && (id.contains("_nose_") || id.endsWith("_roof_side")
                || id.endsWith("_roof_center") || id.contains("_end_z0_r") || id.contains("_side_"));
    }
}
