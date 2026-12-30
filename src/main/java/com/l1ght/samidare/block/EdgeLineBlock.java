package com.l1ght.samidare.block;

import com.l1ght.samidare.city.CityFixtureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Plane-aligned runs: the same visual edge is used for placement and joins. */
public class EdgeLineBlock extends ConnBlock {
    public enum Kind { CORRIDOR, CURTAIN_WALL, PLATFORM_WALL }
    private final Kind kind;

    public EdgeLineBlock(Properties properties, Kind kind, double[]... boxes) {
        super(properties, boxes);
        this.kind = kind;
    }

    private boolean acceptsEnd(BlockState neighbor, Direction towardNew) {
        if (neighbor.is(this)) return true;
        // Both exported Danchi guard types share the same 0.4–2 px rail plane and top handrail height.
        if (kind == Kind.CORRIDOR && neighbor.getBlock() instanceof EdgeLineBlock edge && edge.kind == Kind.CORRIDOR) return true;
        return kind == Kind.PLATFORM_WALL && neighbor.getBlock() instanceof CityFixtureBlock fixture
                && fixture.platformGateEnd(neighbor, towardNew);
    }

    public static boolean platformWall(BlockState state) {
        return state.getBlock() instanceof EdgeLineBlock edge && edge.kind == Kind.PLATFORM_WALL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, EdgePlacement.front(context));
        BlockPos pos = context.getClickedPos();
        BlockGetter level = context.getLevel();
        Direction face = context.getClickedFace();
        if (kind == Kind.CURTAIN_WALL && face.getAxis().isVertical()) {
            BlockState anchor = level.getBlockState(pos.relative(face.getOpposite()));
            if (anchor.is(this)) return connect(state.setValue(FACING, anchor.getValue(FACING)), level, pos);
        }
        if (kind == Kind.CURTAIN_WALL && face.getAxis().isHorizontal()) {
            // A separately placed tile still uses the same near edge when mounted onto a façade.
            var clicked = nearby(level, pos.relative(face.getOpposite()));
            if (clicked != null && clicked.isCollisionShapeFullBlock(level, pos.relative(face.getOpposite()))) {
                return connect(state.setValue(FACING, face.getOpposite()), level, pos);
            }
        }
        BlockState aligned = EdgePlacement.extend(context, state, this::acceptsEnd,
                neighbor -> state.setValue(FACING, neighbor.getValue(FACING)));
        return connect(aligned, level, pos);
    }

    protected static BlockState nearby(BlockGetter level, BlockPos pos) {
        return Conn.peek(level, pos);
    }

    private boolean linked(BlockState state, BlockGetter level, BlockPos pos, Direction side, boolean previous, Conn.Local local) {
        BlockState neighbor = Conn.neighbor(level, pos, side, local);
        return neighbor == null ? previous : acceptsEnd(neighbor, side.getOpposite())
                && neighbor.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    protected BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return reconnect(state, level, pos, null);
    }

    BlockState reconnect(BlockState state, BlockGetter level, BlockPos pos, Conn.Local local) {
        Direction front = state.getValue(FACING);
        Props.Conn old = state.getValue(conn());
        return state.setValue(conn(), Props.Conn.of(
                linked(state, level, pos, front.getClockWise(), old == Props.Conn.MIDDLE || old == Props.Conn.RIGHT, local),
                linked(state, level, pos, front.getCounterClockWise(), old == Props.Conn.MIDDLE || old == Props.Conn.LEFT, local)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        if (mirror == Mirror.NONE) return out;
        return out.setValue(conn(), switch (state.getValue(conn())) {
            case LEFT -> Props.Conn.RIGHT;
            case RIGHT -> Props.Conn.LEFT;
            default -> state.getValue(conn());
        });
    }

    public static final class CurtainWall extends EdgeLineBlock {
        public CurtainWall(Properties properties, double[]... boxes) {
            super(properties, Kind.CURTAIN_WALL, boxes);
            registerDefaultState(defaultBlockState().setValue(Props.UP, false).setValue(Props.DOWN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(Props.UP, Props.DOWN);
        }

        @Override
        BlockState reconnect(BlockState state, BlockGetter level, BlockPos pos, Conn.Local local) {
            return super.reconnect(state, level, pos, local)
                    .setValue(Props.UP, stacked(state, Conn.neighbor(level, pos, Direction.UP, local), Props.UP))
                    .setValue(Props.DOWN, stacked(state, Conn.neighbor(level, pos, Direction.DOWN, local), Props.DOWN));
        }

        private boolean stacked(BlockState state, BlockState neighbor,
                net.minecraft.world.level.block.state.properties.BooleanProperty previous) {
            return neighbor == null ? state.getValue(previous) : neighbor.is(this)
                    && neighbor.getValue(FACING) == state.getValue(FACING);
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
            return connect(state, level, pos);
        }

        public static String stackSuffix(BlockState state) {
            boolean up = state.getValue(Props.UP), down = state.getValue(Props.DOWN);
            return up ? down ? "_both" : "_up" : down ? "_down" : "";
        }
    }
}
