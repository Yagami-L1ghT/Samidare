package com.l1ght.samidare.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

final class CityConnections {
    // Clockwise from north. Corner i is formed by edge i and its clockwise neighbor.
    static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    static int sandbox(CityFixtureBlock block, BlockGetter level, BlockPos pos) {
        int mask = 0;
        for (int i = 0; i < 4; i++) {
            if (!level.getBlockState(pos.relative(SIDES[i])).is(block)) mask |= 1 << i;
        }
        for (int i = 0; i < 4; i++) {
            int next = (i+1)%4;
            if ((mask & (1 << i | 1 << next)) == 0
                    && !level.getBlockState(pos.relative(SIDES[i]).relative(SIDES[next])).is(block)) {
                mask |= 1 << (i+4);
            }
        }
        return mask;
    }

    static String ends(CityFixtureBlock block, BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(CityFixtureBlock.FACING);
        boolean left = sameFacing(block, level, pos.relative(facing.getCounterClockWise()), facing);
        boolean right = sameFacing(block, level, pos.relative(facing.getClockWise()), facing);
        return left ? right ? "middle" : "right" : right ? "left" : "single";
    }

    static String waitingSeat(CityFixtureBlock block, BlockGetter level, BlockPos pos, BlockState state) {
        String length = ends(block, level, pos, state);
        if (!length.equals("middle")) return length;
        var facing = state.getValue(CityFixtureBlock.FACING);
        var upstream = facing.getCounterClockWise();
        int offset = 1;
        // A bank's support spacing starts at the end seat, not at a world-coordinate grid.
        for (; offset < 48 && sameFacing(block, level, pos.relative(upstream, offset), facing); offset++) {}
        return offset == 48 || (offset - 1) % 3 == 0 ? "middle_supported" : length;
    }

    private static boolean sameFacing(CityFixtureBlock block, BlockGetter level, BlockPos pos, Direction facing) {
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(block) && state.getValue(CityFixtureBlock.FACING) == facing;
    }

    static String gate(CityFixtureBlock block, BlockGetter level, BlockPos pos, BlockState state, boolean open) {
        // Each terminal is local to its own slice, including across a chunk boundary.
        Direction front = state.getValue(CityFixtureBlock.FACING);
        Direction side = block.part(state) == 0 ? front.getCounterClockWise() : front.getClockWise();
        BlockState neighbor = level.getBlockState(pos.relative(side));
        boolean connected = neighbor.is(block) && neighbor.getValue(CityFixtureBlock.FACING) == front
                && block.part(neighbor) != block.part(state);
        if (!connected) return open ? "open" : "closed";
        return (open ? "open_" : "") + (block.part(state) == 0 ? "joined_left" : "joined_right");
    }

    static CityFixtureBlock.Visual curtain(CityFixtureBlock block, BlockGetter level, BlockPos pos, BlockState state,
            boolean open) {
        int candidate = preferredPorts(block, level, pos, state);
        int ports = 0;
        for (Direction side : SIDES) {
            if ((candidate & bit(side)) == 0) continue;
            BlockPos other = pos.relative(side);
            if ((preferredPorts(block, level, other, level.getBlockState(other)) & bit(side.getOpposite())) != 0) {
                ports |= bit(side);
            }
        }
        Direction front = state.getValue(CityFixtureBlock.FACING);
        for (Direction facing : new Direction[] {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
            int left = bit(facing.getCounterClockWise()), right = bit(facing.getClockWise()), ahead = bit(facing);
            String key = ports == 0 ? "" : ports == left ? "_joined_left" : ports == right ? "_joined_right"
                    : ports == (left | right) ? "_joined_both" : ports == (left | ahead) ? "_corner_left"
                            : ports == (right | ahead) ? "_corner_right" : null;
            if (key != null) {
                String pose = key.isEmpty() ? open ? "open" : "closed"
                        : (open ? "open" : "") + key;
                return new CityFixtureBlock.Visual(pose.startsWith("_") ? pose.substring(1) : pose, facing, 0);
            }
        }
        throw new IllegalStateException("Curtain ports " + ports);
    }

    private static int preferredPorts(CityFixtureBlock block, BlockGetter level, BlockPos pos, BlockState state) {
        int mask = 0;
        Direction facing = state.getValue(CityFixtureBlock.FACING);
        for (Direction side : SIDES) {
            BlockState other = level.getBlockState(pos.relative(side));
            if (!other.is(block) || block.part(other) != block.part(state)) continue;
            boolean oursAlong = facing.getAxis() != side.getAxis();
            boolean theirsAlong = other.getValue(CityFixtureBlock.FACING).getAxis() != side.getAxis();
            // Two separate head-on tracks are not one rail. An across port can bend into an end.
            if (oursAlong || theirsAlong) mask |= bit(side);
        }
        if (Integer.bitCount(mask) <= 2) return mask;
        int across = bit(facing.getClockWise()) | bit(facing.getCounterClockWise());
        return (mask & across) == across ? across : mask & (bit(facing) | bit(facing.getOpposite()));
    }

    private static int bit(Direction direction) {
        return 1 << direction.get2DDataValue();
    }

    private CityConnections() {}
}
