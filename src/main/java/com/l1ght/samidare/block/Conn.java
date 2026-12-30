package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class Conn {
    /** Unknown is not air. A lighting worker must never wait for the server to load its neighbour. */
    static BlockState peek(BlockGetter level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            if (!server.getServer().isSameThread()) return null;
            var chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(pos);
        }
        return level instanceof LevelReader reader && !reader.hasChunkAt(pos) ? null : level.getBlockState(pos);
    }

    /** One synchronous recovery scan. Never store this cursor in state or use a
     * chunk as a BlockGetter for the adjacent column (local coordinates wrap). */
    static final class Local {
        private final net.minecraft.world.level.chunk.LevelChunk chunk;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private final int x0, z0;

        Local(net.minecraft.world.level.chunk.LevelChunk chunk) {
            this.chunk = chunk;
            x0 = chunk.getPos().getMinBlockX();
            z0 = chunk.getPos().getMinBlockZ();
        }

        private BlockState read(BlockGetter level, BlockPos pos, Direction side) {
            cursor.setWithOffset(pos, side);
            if (((cursor.getX() - x0 | cursor.getZ() - z0) & ~15) == 0) return chunk.getBlockState(cursor);
            return peek(level, cursor);
        }
    }

    static BlockState neighbor(BlockGetter level, BlockPos pos, Direction side, Local local) {
        return local == null ? peek(level, pos.relative(side)) : local.read(level, pos, side);
    }

    public static boolean linked(BlockGetter l, BlockPos p, Block self, Direction f, Direction side) {
        BlockState n = l.getBlockState(p.relative(side));
        return n.is(self) && n.getValue(HorizontalDirectionalBlock.FACING) == f;
    }

    public static Props.Conn line(BlockGetter l, BlockPos p, Block self, Direction f) {
        return Props.Conn.of(linked(l, p, self, f, f.getClockWise()), linked(l, p, self, f, f.getCounterClockWise()));
    }

    public static Props.Conn corner(BlockGetter l, BlockPos p, Block self, Direction f,
            Direction outerBase, Direction innerBase) {
        BlockState back = l.getBlockState(p.relative(f.getOpposite()));
        if (back.is(self) && back.getValue(HorizontalDirectionalBlock.FACING).getAxis() != f.getAxis()) {
            return back.getValue(HorizontalDirectionalBlock.FACING) == outerBase
                    ? Props.Conn.OUTER : Props.Conn.OUTER_FLIP;
        }
        BlockState front = l.getBlockState(p.relative(f));
        if (front.is(self) && front.getValue(HorizontalDirectionalBlock.FACING).getAxis() != f.getAxis()) {
            return front.getValue(HorizontalDirectionalBlock.FACING) == innerBase
                    ? Props.Conn.INNER : Props.Conn.INNER_FLIP;
        }
        return Props.Conn.SINGLE;
    }

    private Conn() {
    }
}
