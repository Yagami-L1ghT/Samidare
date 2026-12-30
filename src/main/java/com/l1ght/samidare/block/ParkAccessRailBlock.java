package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ParkAccessRailBlock extends FacingBlock implements com.l1ght.samidare.port.Removal {
    public static final BooleanProperty EAST_LANE = BooleanProperty.create("east_lane");
    public static final BooleanProperty SOUTH_LANE = BooleanProperty.create("south_lane");
    public static final double INSET = 1.8;
    static final double RAIL_HEIGHT = 14.55;
    private static final int FRONT_LINK = 1;
    private static final int REAR_LINK = 2;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Map<Flat, VoxelShape> FLAT_SHAPES = new ConcurrentHashMap<>();
    private static final AtomicLong CONNECTION_REVISION = new AtomicLong();
    private record FlatKey(BlockPos pos, BlockState state) {}
    private record Frame(java.lang.ref.WeakReference<ServerLevel> level, long tick, long revision, Map<FlatKey, Flat> values) {}
    private static final ThreadLocal<Frame> FRAME = new ThreadLocal<>();

    public record Flat(Direction front, boolean right, int links, int bend) {
        public boolean corner() { return bend >= 0; }
    }
    private record Port(Direction side, boolean farLane, int height) {}
    private record Neighbor(BlockPos pos, BlockState state) {}
    private record Run(EnumSet<Direction> sides, boolean east, boolean south) {
        boolean lane(Direction side) { return side.getAxis() == Direction.Axis.Z ? east : south; }
    }

    public ParkAccessRailBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(EAST_LANE, false).setValue(SOUTH_LANE, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(ParkAccessRailBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EAST_LANE, SOUTH_LANE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // The rail itself has no front. On open ground its length runs across the view.
        var state = super.getStateForPlacement(context).setValue(FACING, EdgePlacement.front(context).getClockWise());
        var hit = context.getClickLocation();
        var pos = context.getClickedPos();
        state = state.setValue(EAST_LANE, hit.x - pos.getX() >= .5).setValue(SOUTH_LANE, hit.z - pos.getZ() >= .5);
        var level = context.getLevel();
        Direction clickedFrom = context.getClickedFace().getOpposite();
        for (Direction axis : new Direction[]{Direction.NORTH, Direction.WEST}) {
            BooleanProperty lane = axis.getAxis() == Direction.Axis.Z ? EAST_LANE : SOUTH_LANE;
            boolean far = state.getValue(lane);
            double click = axis.getAxis() == Direction.Axis.Z ? hit.x - pos.getX() : hit.z - pos.getZ();
            int height = pos.getY() * 3;
            boolean onNearRamp = rampAt(level, pos, new Port(axis, false, height)) != null
                    || rampAt(level, pos, new Port(axis.getOpposite(), false, height)) != null;
            boolean onFarRamp = rampAt(level, pos, new Port(axis, true, height)) != null
                    || rampAt(level, pos, new Port(axis.getOpposite(), true, height)) != null;
            var clicked = available(level, pos.relative(clickedFrom));
            if (clickedFrom.getAxis() == axis.getAxis() && clicked != null && clicked.is(this)) {
                state = state.setValue(lane, preferred(level, pos.relative(clickedFrom), clicked).lane(axis));
            } else if ((click <= .20 || click >= .80) && clickedFrom == Direction.DOWN) {
                // A deliberate click near the edge should not be dragged to the inner lane.
                continue;
            } else if (onNearRamp != onFarRamp) {
                state = state.setValue(lane, onFarRamp);
            } else if (!onNearRamp) {
                // A clearly established line takes precedence over aiming near a pixel seam.
                boolean near = false, distant = false;
                for (Direction side : new Direction[]{axis, axis.getOpposite()}) {
                    BlockState neighbor = available(level, pos.relative(side));
                    if (neighbor == null || !neighbor.is(this) || neighbor.getValue(FACING).getAxis() != side.getAxis())
                        continue;
                    if (flatLane(neighbor, side)) distant = true; else near = true;
                }
                if (near != distant && (distant != far)) state = state.setValue(lane, distant);
            }
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean east = state.getValue(EAST_LANE);
        boolean south = state.getValue(SOUTH_LANE);
        BlockState out = super.rotate(state, rotation);
        return switch (rotation) {
            case NONE -> out;
            case CLOCKWISE_90 -> out.setValue(EAST_LANE, !south).setValue(SOUTH_LANE, east);
            case CLOCKWISE_180 -> out.setValue(EAST_LANE, !east).setValue(SOUTH_LANE, !south);
            case COUNTERCLOCKWISE_90 -> out.setValue(EAST_LANE, south).setValue(SOUTH_LANE, !east);
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return switch (mirror) {
            case NONE -> out;
            case LEFT_RIGHT -> out.setValue(EAST_LANE, state.getValue(EAST_LANE))
                    .setValue(SOUTH_LANE, !state.getValue(SOUTH_LANE));
            case FRONT_BACK -> out.setValue(EAST_LANE, !state.getValue(EAST_LANE))
                    .setValue(SOUTH_LANE, state.getValue(SOUTH_LANE));
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, SupportType.CENTER);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side == Direction.DOWN && !canSurvive(state, level, pos)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : state;
    }

    private static BlockState available(BlockGetter level, BlockPos pos) {
        return level instanceof LevelReader reader && !reader.hasChunkAt(pos) ? null : level.getBlockState(pos);
    }

    private static boolean flatLane(BlockState state, Direction side) {
        return state.getValue(side.getAxis() == Direction.Axis.Z ? EAST_LANE : SOUTH_LANE);
    }

    private static boolean rampLane(Direction front, boolean right) {
        return right == (front.getClockWise().getAxisDirection() == Direction.AxisDirection.POSITIVE);
    }

    private static boolean accepts(BlockState state, BlockPos pos, Port target) {
        if (state.getBlock() instanceof ParkAccessRailBlock) {
            return flatLane(state, target.side()) == target.farLane() && pos.getY() * 3 == target.height();
        }
        if (!(state.getBlock() instanceof ParkRampBlock ramp)) return false;
        Direction front = state.getValue(FACING);
        if (front.getAxis() != target.side().getAxis()) return false;
        boolean right = rampLane(front, true) == target.farLane();
        int height = pos.getY() * 3 + ramp.rise() + (target.side() == front ? 0 : 1);
        return height == target.height() && state.getValue(right ? ParkRampBlock.RIGHT_RAIL : ParkRampBlock.LEFT_RAIL);
    }

    private static Neighbor neighbor(BlockGetter level, BlockPos pos, Port port) {
        BlockPos across = pos.relative(port.side());
        var opposite = new Port(port.side().getOpposite(), port.farLane(), port.height());
        for (int dy : new int[]{0, -1, 1}) {
            BlockPos point = across.above(dy);
            BlockState block = available(level, point);
            if (block != null && accepts(block, point, opposite)) return new Neighbor(point, block);
        }
        return null;
    }

    private static Neighbor rampAt(BlockGetter level, BlockPos pos, Port port) {
        BlockPos across = pos.relative(port.side());
        var opposite = new Port(port.side().getOpposite(), port.farLane(), port.height());
        for (int dy = 0; dy >= -1; dy--) {
            BlockPos point = across.above(dy);
            BlockState state = available(level, point);
            if (state != null && state.getBlock() instanceof ParkRampBlock && accepts(state, point, opposite))
                return new Neighbor(point, state);
        }
        return null;
    }

    private static int turnPriority(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        Direction axis = side.getClockWise();
        int priority = 0;
        for (Direction end : new Direction[]{axis, axis.getOpposite()}) {
            var port = new Port(end, flatLane(state, end), pos.getY() * 3);
            if (rampAt(level, pos, port) != null) return 2;
            BlockState neighbor = available(level, pos.relative(end));
            if (neighbor != null && neighbor.is(state.getBlock()) && flatLane(neighbor, end) == port.farLane()
                    && neighbor.getValue(FACING).getAxis() == end.getAxis()) priority = 1;
        }
        return priority;
    }

    /** Both sides of a flat join must choose the same actual section of the block boundary. */
    private static Boolean sharedLane(BlockGetter level, BlockPos pos, BlockState state, Direction side, BlockState other) {
        boolean ours = flatLane(state, side), theirs = flatLane(other, side);
        if (ours == theirs) return ours;
        int aBends = turnPriority(level, pos, state, side);
        int bBends = turnPriority(level, pos.relative(side), other, side.getOpposite());
        if (aBends == bBends || aBends == 2 && bBends == 2) return null;
        // Only the free leg of an elbow can move. Never move a straight rail across the walkway.
        BlockState straight = aBends > bBends ? other : state;
        return straight.getValue(FACING).getAxis() == side.getAxis() ? flatLane(straight, side) : null;
    }

    private static Flat elbow(BlockState state, EnumSet<Direction> sides) {
        if (sides.size() != 2 || sides.stream().map(Direction::getAxis).distinct().count() != 2) return null;
        for (Direction front : HORIZONTAL) {
            if (!sides.contains(front) || !sides.contains(front.getCounterClockWise())) continue;
            // Every elbow uses north and west as its local ends.
            boolean east = state.getValue(EAST_LANE), south = state.getValue(SOUTH_LANE);
            for (int i = 0; i < Shape.rotY(front) / 90; i++) {
                boolean previous = east;
                east = south;
                south = !previous;
            }
            return new Flat(front, east, 3, (east ? 1 : 0) | (south ? 2 : 0));
        }
        return null;
    }

    private static Run preferred(BlockGetter level, BlockPos pos, BlockState state) {
        var found = EnumSet.noneOf(Direction.class);
        var slopes = EnumSet.noneOf(Direction.class);
        var lanes = new java.util.EnumMap<Direction, Boolean>(Direction.class);
        for (Direction side : HORIZONTAL) {
            boolean lane = flatLane(state, side);
            if (rampAt(level, pos, new Port(side, lane, pos.getY() * 3)) != null) {
                slopes.add(side);
                found.add(side);
                lanes.put(side, lane);
                continue;
            }
            BlockState other = available(level, pos.relative(side));
            if (other == null || !other.is(state.getBlock())) continue;
            Boolean shared = sharedLane(level, pos, state, side, other);
            if (shared != null) {
                found.add(side);
                lanes.put(side, shared);
            }
        }
        Direction front = state.getValue(FACING);
        if (found.size() > 2 || found.size() == 2 && found.stream().map(Direction::getAxis).distinct().count() == 1) {
            var chosen = EnumSet.noneOf(Direction.class);
            // Do not let a bystander on the landing cut off the actual sloping handrail.
            Direction start = slopes.isEmpty() ? front : slopes.iterator().next();
            for (Direction side : new Direction[]{start, start.getOpposite(), front, front.getOpposite(),
                    front.getClockWise(), front.getCounterClockWise()}) {
                if (!found.contains(side)) continue;
                if (chosen.size() == 1) {
                    Direction first = chosen.iterator().next();
                    if (first.getAxis() == side.getAxis() && lanes.get(first) != lanes.get(side)) continue;
                }
                chosen.add(side);
                if (chosen.size() == 2) break;
            }
            found = chosen;
        }
        boolean east = state.getValue(EAST_LANE), south = state.getValue(SOUTH_LANE);
        for (Direction side : found) {
            if (side.getAxis() == Direction.Axis.Z) east = lanes.get(side);
            else south = lanes.get(side);
        }
        return new Run(found, east, south);
    }

    private static boolean joins(BlockGetter level, BlockPos pos, Port port) {
        var neighbor = neighbor(level, pos, port);
        if (neighbor != null && neighbor.state().getBlock() instanceof ParkRampBlock) return true;
        BlockPos across = pos.relative(port.side());
        BlockState state = available(level, across);
        if (state == null || !(state.getBlock() instanceof ParkAccessRailBlock) || across.getY() * 3 != port.height()) {
            // The high end of a ramp is one block below its landing.
            if (neighbor == null || !(neighbor.state().getBlock() instanceof ParkAccessRailBlock)) return false;
            across = neighbor.pos();
            state = neighbor.state();
        }
        Run other = preferred(level, across, state);
        Direction end = port.side().getOpposite();
        return other.sides().contains(end) && other.lane(end) == port.farLane();
    }

    public static int rampLinks(BlockGetter level, BlockPos pos, BlockState state, boolean right) {
        Direction front = state.getValue(FACING);
        int floor = pos.getY() * 3 + ((ParkRampBlock)state.getBlock()).rise();
        boolean lane = rampLane(front, right);
        return (joins(level, pos, new Port(front, lane, floor)) ? FRONT_LINK : 0)
                | (joins(level, pos, new Port(front.getOpposite(), lane, floor + 1)) ? REAR_LINK : 0);
    }

    public static Flat flat(BlockGetter level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            long rev = CONNECTION_REVISION.get(), time = server.getGameTime();
            var frame = FRAME.get();
            if (frame == null || frame.level().get() != server || frame.tick() != time || frame.revision() != rev) {
                frame = new Frame(new java.lang.ref.WeakReference<>(server), time, rev, new HashMap<>());
                FRAME.set(frame);
            }
            if (frame.values().size() < 512) {
                return frame.values().computeIfAbsent(new FlatKey(pos.immutable(), state), key -> findFlat(level, pos, state));
            }
        }
        return findFlat(level, pos, state);
    }

    private static Flat findFlat(BlockGetter level, BlockPos pos, BlockState state) {
        var run = preferred(level, pos, state);
        var sides = run.sides();
        Direction front = state.getValue(FACING);
        sides.removeIf(side -> !joins(level, pos, new Port(side, run.lane(side), pos.getY() * 3)));
        if (sides.isEmpty()) return new Flat(front, flatLane(state, front) == rampLane(front, true), 0, -1);
        BlockState aligned = state.setValue(EAST_LANE, run.east()).setValue(SOUTH_LANE, run.south());
        var corner = elbow(aligned, sides);
        if (corner != null) return corner;
        if (sides.iterator().next().getAxis() != front.getAxis()) front = front.getClockWise();
        int links = (sides.contains(front) ? FRONT_LINK : 0)
                | (sides.contains(front.getOpposite()) ? REAR_LINK : 0);
        return new Flat(front, run.lane(front) == rampLane(front, true), links, -1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FLAT_SHAPES.computeIfAbsent(flat(level, pos, state), ParkAccessRailBlock::shape);
    }

    private static VoxelShape shape(Flat layout) {
        double x = layout.right() ? 16 - INSET : INSET;
        var boxes = new ArrayList<double[]>();
        if (layout.corner()) {
            double z = (layout.bend() & 2) == 0 ? INSET : 16 - INSET;
            boxes.add(Shape.b(x - .53, 0, 0, x + .53, RAIL_HEIGHT, z + .53));
            boxes.add(Shape.b(0, 0, z - .53, x + .53, RAIL_HEIGHT, z + .53));
        } else {
            double from = (layout.links() & FRONT_LINK) != 0 ? 0 : .65;
            double to = (layout.links() & REAR_LINK) != 0 ? 16 : 15.35;
            boxes.add(Shape.b(x - .53, 0, from, x + .53, RAIL_HEIGHT, to));
        }
        return Shape.unclipped(boxes.toArray(double[][]::new), layout.front());
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) refresh(level, pos);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!replacement.is(this)) refresh(level, pos);
    }

    static void refresh(Level level, BlockPos center) {
        if (level.isClientSide()) return;
        CONNECTION_REVISION.incrementAndGet();
        // A corner's choice can change the other end of its neighbor, even across a vertical step.
        for (BlockPos point : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
            if (Math.abs(point.getX() - center.getX()) + Math.abs(point.getZ() - center.getZ()) > 3) continue;
            if (!level.hasChunkAt(point)) continue;
            BlockState state = level.getBlockState(point);
            if (state.getBlock() instanceof ParkRampBlock || state.getBlock() instanceof ParkAccessRailBlock) {
                level.sendBlockUpdated(point.immutable(), state, state, UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            Direction run = flat(level, pos, state).front();
            for (var side : HORIZONTAL) {
                if (rampAt(level, pos, new Port(side, flatLane(state, side), pos.getY() * 3)) != null) {
                    run = side.getClockWise(); // Preserve the attached slope's lane; move the free leg of the elbow.
                    break;
                }
            }
            var lane = run.getAxis() == Direction.Axis.Z ? EAST_LANE : SOUTH_LANE;
            if (level.mayInteract(player, pos) && level.setBlock(pos, state.cycle(lane), UPDATE_ALL)) refresh(level, pos);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public static final class RailItem extends BlockItem {
        public RailItem(ParkAccessRailBlock block) {
            super(block, com.l1ght.samidare.port.RegistryKeys.item().useBlockDescriptionPrefix());
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ParkRampBlock)) return super.useOn(context);
            var player = context.getPlayer();
            if (player != null && !player.mayBuild()) return InteractionResult.FAIL;
            var side = ParkRampBlock.railSide(state, pos, context.getClickLocation());
            if (state.getValue(side)) return InteractionResult.FAIL;
            BlockState fitted = state.setValue(side, true);
            if (!level.isClientSide() && level.setBlock(pos, fitted, UPDATE_ALL)) {
                refresh(level, pos);
                level.playSound(null, pos, getBlock().defaultBlockState().getSoundType().getPlaceSound(),
                        SoundSource.BLOCKS, 1, 1);
                if (player == null || !player.isCreative()) context.getItemInHand().shrink(1);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
}
