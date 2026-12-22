package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class ShinkansenLighting {
    private ShinkansenLighting() {}

    static void register() {
        Block[] blocks = SamidareContent.BLOCKS_BY_ID.entrySet().stream()
                .filter(entry -> usesShellLighting(entry.getKey()))
                .map(entry -> entry.getValue().get())
                .toArray(Block[]::new);

        lit = java.util.Set.copyOf(java.util.Arrays.asList(blocks));
    }
    private static volatile java.util.Set<Block> lit=java.util.Set.of();
    public static boolean enabled(Block block){return lit.contains(block);}
    public static int shade(net.minecraft.world.level.block.state.BlockState state,
                            net.minecraft.client.renderer.block.BlockAndTintGetter level,int index){
            if (level == null || index < 0) return -1;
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

    // Formed shell and flat passenger panels share the same direction weights. In Create's
    // VirtualRenderWorld getShade() is neutral; the moving train still gets its real lightmap.
    private static boolean usesShellLighting(String id) {
        return id.startsWith("shinkansen_") && (id.contains("_nose_") || id.endsWith("_roof_side")
                || id.endsWith("_roof_center") || id.contains("_end_z0_r") || id.contains("_side_"));
    }
}
