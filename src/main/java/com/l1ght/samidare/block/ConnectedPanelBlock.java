package com.l1ght.samidare.block;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ConnectedPanelBlock extends MultiBlock {
    public enum Mesh {
        NONE, GREEN, BALL;

        public static Mesh of(String id) {
            if (id.startsWith("green_mesh")) return GREEN;
            if (id.startsWith("ball_net")) return BALL;
            return NONE;
        }
    }

    public static boolean isGlassPanel(String id) {
        return id.equals("curtain_glass") || id.equals("curtain_wall_glass_continuous");
    }

    private final boolean glass;
    private final boolean cone;
    private final boolean stack;
    private final Mesh mesh;

    private static final ThreadLocal<Integer> FLAGS = ThreadLocal.withInitial(() -> 0);

    private static Properties flags(Properties p, boolean glass, boolean stack) {
        FLAGS.set((glass ? 1 : 0) | (stack ? 2 : 0));
        return p;
    }

    public ConnectedPanelBlock(Properties properties, int height, boolean glass, boolean cone, double[]... boxes) {
        this(properties, height, glass, cone, false, Mesh.NONE, boxes);
    }

    public ConnectedPanelBlock(Properties properties, int height, boolean glass, boolean cone, boolean stack,
            Mesh mesh, double[]... boxes) {
        super(flags(properties, glass, stack), 1, height, boxes);
        this.glass = glass;
        this.cone = cone;
        this.stack = stack;
        this.mesh = mesh;
        var state = defaultBlockState().setValue(GuardrailBlock.POST, true);
        if (stack) state = state.setValue(Props.UP, false);
        registerDefaultState(state);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return GuardrailBlock.rotateArms(super.rotate(state, rotation), GuardrailBlock.ARMS, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return GuardrailBlock.mirrorArms(super.mirror(state, mirror), GuardrailBlock.ARMS, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        GuardrailBlock.ARMS.values().forEach(builder::add);
        builder.add(GuardrailBlock.POST);
        int flags = FLAGS.get();
        if ((flags & 1) != 0) builder.add(Props.UP, Props.DOWN);
        else if ((flags & 2) != 0) builder.add(Props.UP);
    }

    @Override
    protected boolean hasCol() {
        return false;
    }

    @Override
    protected boolean needsSupport(int col) {
        return h > 1;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        PanelChunkRefresh.refreshPlacement(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        var next = super.updateShape(state, side, neighbor, level, pos, neighborPos);
        return next.is(this) ? connect(next, level, pos, side, neighbor) : next;
    }

    BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return connect(state, level, pos, null, null);
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos, Direction changed, BlockState replacement) {
        BlockPos base = anchorPos(state, pos);
        int count = 0;
        Direction first = null;
        boolean straight = false;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = pos.relative(direction);
            BlockState neighbor = direction == changed ? replacement
                    : level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(adjacent)
                    ? null : level.getBlockState(adjacent);
            boolean linked;
            if (neighbor == null) {
                linked = state.getValue(GuardrailBlock.ARMS.get(direction));
            } else if (glass) {
                linked = neighbor.is(this);
            } else if (cone) {
                linked = cone(neighbor) && (bar(state) || bar(neighbor));
            } else {
                linked = (mesh == Mesh.NONE ? neighbor.is(this) && MultiBlock.rowOf(neighbor) == MultiBlock.rowOf(state)
                        || neighbor.getBlock() instanceof TimberFenceGateBlock gate && gate.joins(neighbor, state, direction.getOpposite())
                        : hasPort(state, direction) && (
                           neighbor.getBlock() instanceof ConnectedPanelBlock panel
                               && mesh == panel.mesh && panel.hasPort(neighbor, direction.getOpposite())
                        || mesh == Mesh.GREEN && neighbor.getBlock() instanceof MeshPostBlock post
                               && post.hasPort(neighbor, direction.getOpposite())
                        || neighbor.getBlock() instanceof ExportedMultiBlock.Gate gate
                               && gate.connectsMesh(neighbor, mesh, direction.getOpposite())))
                        && aligned(state, neighbor, direction);
            }
            state = state.setValue(GuardrailBlock.ARMS.get(direction), linked);
            if (linked) {
                count++;
                if (first == null) first = direction;
                else if (first.getOpposite() == direction) straight = true;
            }
        }
        int spacing = h == 3 ? 3 : 2;
        int coordinate = first != null && first.getAxis() == Direction.Axis.X ? base.getX() : base.getZ();
        boolean post;
        if (glass) post = count >= 2 && (!straight || count != 2 || Math.floorMod(base.getX() + base.getZ(), 2) == 0);
        else post = count != 2 || !straight || Math.floorMod(h == 1 ? base.getX() + base.getZ() : coordinate, spacing) == 0;
        state = state.setValue(GuardrailBlock.POST, post || fixedPost());
        if (stack) {
            BlockState above = changed == Direction.UP ? replacement : level.getBlockState(pos.above());
            return state.setValue(Props.UP, above.getBlock() instanceof ConnectedPanelBlock panel && panel.mesh == mesh);
        }
        if (!glass) return state;
        return state
                .setValue(Props.UP, (changed == Direction.UP ? replacement : level.getBlockState(pos.above())).is(this))
                .setValue(Props.DOWN, glass && (changed == Direction.DOWN ? replacement : level.getBlockState(pos.below())).is(this));
    }

    protected boolean aligned(BlockState state, BlockState neighbor, Direction direction) {
        return true;
    }

    public static boolean shiftable(String id, String family) {
        return family.startsWith("rail/") && !id.startsWith("rail_flatbar") && !id.startsWith("rail_pedestrian_grid");
    }

    private static boolean cone(BlockState state) {
        return state.getBlock() instanceof ConnectedPanelBlock panel && panel.cone;
    }

    protected boolean fixedPost() {
        return false;
    }

    boolean hasPort(BlockState state, Direction side) {
        return true;
    }

    boolean greenMesh() {
        return mesh == Mesh.GREEN;
    }

    private static boolean bar(BlockState state) {
        return state.is(com.l1ght.samidare.registry.SamidareContent.BLOCKS_BY_ID.get("traffic_cone_bar").get());
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        var parts = new ArrayList<double[]>();
        boolean alone = GuardrailBlock.ARMS.values().stream().noneMatch(state::getValue);
        if (glass && alone) {
            return Block.box(6.45, 0, 6.45, 9.55, 16, 9.55);
        }
        if (cone) {
            for (double[] box : boxes) parts.add(box);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (state.getValue(GuardrailBlock.ARMS.get(direction))) {
                    double[] arm = switch (direction) {
                        case NORTH -> Shape.b(7.2, 13.4, 0, 8.8, 15, 8);
                        case EAST -> Shape.b(8, 13.4, 7.2, 16, 15, 8.8);
                        case SOUTH -> Shape.b(7.2, 13.4, 8, 8.8, 15, 16);
                        default -> Shape.b(0, 13.4, 7.2, 8, 15, 8.8);
                    };
                    parts.add(arm);
                }
            }
            return Shape.of(parts.toArray(double[][]::new), Direction.NORTH, 0, 0);
        }
        if (alone) {
            return boxes.length == 0 ? Block.box(6.2, 0, 6.2, 9.8, 16, 9.8)
                    : Shape.unclipped(boxes, Direction.NORTH);
        }
        boolean north = state.getValue(GuardrailBlock.ARMS.get(Direction.NORTH));
        boolean south = state.getValue(GuardrailBlock.ARMS.get(Direction.SOUTH));
        if (state.getValue(GuardrailBlock.POST) || glass) parts.add(Shape.b(6.2, 0, 6.2, 9.8, 16, 9.8));
        if (north) parts.add(Shape.b(7.4, 0, 0, 8.6, 16, 8));
        if (south) parts.add(Shape.b(7.4, 0, 8, 8.6, 16, 16));
        if (state.getValue(GuardrailBlock.ARMS.get(Direction.EAST))) parts.add(Shape.b(8, 0, 7.4, 16, 16, 8.6));
        if (state.getValue(GuardrailBlock.ARMS.get(Direction.WEST))) parts.add(Shape.b(0, 0, 7.4, 8, 16, 8.6));
        return Shape.of(parts.toArray(double[][]::new), Direction.NORTH, 0, 0);
    }
}
