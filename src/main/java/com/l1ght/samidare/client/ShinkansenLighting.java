package com.l1ght.samidare.client;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

final class ShinkansenLighting {
    private ShinkansenLighting() {}

    static void register(RegisterColorHandlersEvent.Block event) {
        Block[] blocks = SamidareContent.BLOCKS_BY_ID.entrySet().stream()
                .filter(entry -> usesCurvedFaces(entry.getKey()))
                .map(entry -> entry.getValue().get())
                .toArray(Block[]::new);

        event.register((state, level, pos, index) -> {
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
            int shade = Math.round(x * level.getShade(Direction.WEST, true)
                    + y * level.getShade(vertical, true) + z * level.getShade(Direction.NORTH, true));
            return 0xff000000 | shade * 0x010101;
        }, blocks);
    }

    private static boolean usesCurvedFaces(String id) {
        return id.startsWith("shinkansen_") && (id.contains("_nose_") || id.endsWith("_roof_side")
                || id.endsWith("_roof_center") || id.endsWith("_end_z0_r3"));
    }
}
