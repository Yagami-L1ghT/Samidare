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
import net.minecraft.world.level.block.state.properties.Property;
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

    private static final Direction[] PORTS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    private final boolean glass;
    private final boolean cone;
    private final boolean stack;
    private final Mesh mesh;
    private final MeshPostLayout sockets;

    private static final ThreadLocal<Integer> FLAGS = ThreadLocal.withInitial(() -> 0);

    private static Properties flags(Properties p, boolean glass, boolean stack, MeshPostLayout sockets) {
        FLAGS.set((glass ? 1 : 0) | (stack ? 2 : 0) | (sockets == null ? 0 : 4));
        return p;
    }

    public ConnectedPanelBlock(Properties properties, int height, boolean glass, boolean cone, double[]... boxes) {
        this(properties, height, glass, cone, false, Mesh.NONE, boxes);
    }

    public ConnectedPanelBlock(Properties properties, int height, boolean glass, boolean cone, boolean stack,
            Mesh mesh, double[]... boxes) {
        this(properties, height, glass, cone, stack, mesh, null, boxes);
    }

    protected ConnectedPanelBlock(Properties properties, int height, boolean glass, boolean cone, boolean stack,
            Mesh mesh, MeshPostLayout sockets, double[]... boxes) {
        super(flags(properties, glass, stack, sockets), 1, height, sockets == null ? new Property<?>[0] : sockets.properties(), boxes);
        FLAGS.remove();
        this.glass = glass;
        this.cone = cone;
        this.stack = stack;
        this.mesh = mesh;
        this.sockets = sockets;
        var state = defaultBlockState();
        if (sockets == null) state = state.setValue(GuardrailBlock.POST, true);
        else for (var port : sockets.ports()) state = state.setValue(port.property(), false);
        if (stack) state = state.setValue(Props.UP, false);
        registerDefaultState(state);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        var rotated = super.rotate(state, rotation);
        return sockets == null ? GuardrailBlock.rotateArms(rotated, GuardrailBlock.ARMS, rotation) : rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return sockets == null ? GuardrailBlock.mirrorFacingArms(state, mirror) : sockets.mirror(state, mirror);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        int flags = FLAGS.get();
        if ((flags & 4) == 0) {
            GuardrailBlock.ARMS.values().forEach(builder::add);
            builder.add(GuardrailBlock.POST);
        }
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
        if (!level.isClientSide() && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        PanelChunkRefresh.refreshPlacement(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        var next = super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
        return next.is(this) ? connect(next, level, pos, side, neighbor, null) : next;
    }

    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return reconnect(state, level, pos, null);
    }

    final BlockState reconnect(BlockState state, BlockGetter level, BlockPos pos, Conn.Local local) {
        return connect(state, level, pos, null, null, local);
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos, Direction changed, BlockState replacement, Conn.Local local) {
        // Panels are one column wide. Row offsets never change either horizontal coordinate.
        BlockPos base = pos;
        int count = 0;
        Direction first = null;
        boolean straight = false;
        for (Direction direction : PORTS) {
            if (sockets != null && !sockets.hasPort(state, direction)) continue;
            BlockState neighbor = direction == changed ? replacement
                    : Conn.neighbor(level, pos, direction, local);
            boolean linked;
            if (neighbor == null) {
                linked = hasLink(state, direction);
            } else if (glass) {
                linked = neighbor.getBlock() instanceof ConnectedPanelBlock panel && panel.glass && panel.h == h;
            } else if (cone) {
                linked = cone(neighbor) && (bar(state) || bar(neighbor));
            } else {
                linked = (mesh == Mesh.NONE ? samePanel(neighbor) && MultiBlock.rowOf(neighbor) == MultiBlock.rowOf(state)
                        || neighbor.getBlock() instanceof TimberFenceGateBlock gate && gate.joins(neighbor, state, direction.getOpposite())
                        : hasPort(state, direction) && (
                           neighbor.getBlock() instanceof ConnectedPanelBlock panel
                               && mesh == panel.mesh && panel.hasPort(neighbor, direction.getOpposite())
                        || mesh == Mesh.GREEN && neighbor.getBlock() instanceof MeshPostBlock post
                               && post.hasPort(neighbor, direction.getOpposite())
                        || neighbor.getBlock() instanceof MeshTransitionPostBlock post
                               && post.accepts(neighbor, mesh, direction.getOpposite())
                        || neighbor.getBlock() instanceof ExportedMultiBlock.Gate gate
                               && gate.connectsMesh(neighbor, mesh, direction.getOpposite())))
                        && aligned(state, neighbor, direction);
            }
            state = sockets == null ? state.setValue(GuardrailBlock.ARMS.get(direction), linked) : sockets.set(state, direction, linked);
            if (linked) {
                count++;
                if (first == null) first = direction;
                else if (first.getOpposite() == direction) straight = true;
            }
        }
        if (sockets != null) return state;
        int spacing = h == 3 ? 3 : 2;
        int coordinate = first != null && first.getAxis() == Direction.Axis.X ? base.getX() : base.getZ();
        boolean post;
        if (glass) post = count >= 2 && (!straight || count != 2 || Math.floorMod(base.getX() + base.getZ(), 2) == 0);
        else post = count != 2 || !straight || Math.floorMod(h == 1 ? base.getX() + base.getZ() : coordinate, spacing) == 0;
        state = state.setValue(GuardrailBlock.POST, post);
        if (!stack && !glass) return state;
        BlockState above = changed == Direction.UP ? replacement : local == null
                ? level.getBlockState(pos.above()) : Conn.neighbor(level, pos, Direction.UP, local);
        if (stack) {
            return state.setValue(Props.UP, above.getBlock() instanceof ConnectedPanelBlock panel && panel.mesh == mesh);
        }
        BlockState below = changed == Direction.DOWN ? replacement : local == null
                ? level.getBlockState(pos.below()) : Conn.neighbor(level, pos, Direction.DOWN, local);
        return state.setValue(Props.UP, glassCourse(above)).setValue(Props.DOWN, glassCourse(below));
    }

    private boolean glassCourse(BlockState state) {
        return state.getBlock() instanceof ConnectedPanelBlock panel && panel.glass && panel.h == h;
    }
    protected boolean aligned(BlockState state, BlockState neighbor, Direction direction) {
        return true;
    }

    protected boolean samePanel(BlockState neighbor) { return neighbor.is(this); }

    public static boolean shiftable(String id, String family) {
        return family.startsWith("rail/") && !id.startsWith("rail_flatbar") && !id.startsWith("rail_pedestrian_grid");
    }

    private static boolean cone(BlockState state) {
        return state.getBlock() instanceof ConnectedPanelBlock panel && panel.cone;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbor, Direction side) {
        // Only paired low-mesh arms have identical end profiles. Gates, posts,
        // transitions and one-sided stale connections must retain the end plate.
        return (mesh == Mesh.GREEN && h == 1 && sockets == null && side.getAxis().isHorizontal()
                && neighbor.is(this) && hasLink(state, side) && hasLink(neighbor, side.getOpposite()))
                || super.skipRendering(state, neighbor, side);
    }

    protected final boolean hasLink(BlockState state, Direction side) {
        return sockets == null ? state.getValue(GuardrailBlock.ARMS.get(side)) : sockets.connected(state, side);
    }

    private boolean alone(BlockState state) {
        for (Direction side : Direction.Plane.HORIZONTAL) if (hasLink(state, side)) return false;
        return true;
    }

    boolean hasPort(BlockState state, Direction side) {
        return sockets == null || sockets.hasPort(state, side);
    }

    boolean greenMesh() {
        return mesh == Mesh.GREEN;
    }

    Mesh mesh() { return mesh; }

    private static boolean bar(BlockState state) {
        return state.is(com.l1ght.samidare.registry.SamidareContent.BLOCKS_BY_ID.get("traffic_cone_bar").get());
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        // For special posts the stored links are relative, so the front still affects geometry.
        BlockState key = sockets == null ? state.setValue(FACING, Direction.NORTH) : state;
        if (h > 1) key = key.setValue(rowProperty(h), 0);
        if (state.hasProperty(Props.UP)) key = key.setValue(Props.UP, false);
        if (state.hasProperty(Props.DOWN)) key = key.setValue(Props.DOWN, false);
        if (sockets == null && (glass || cone || alone(state))) {
            key = key.setValue(GuardrailBlock.POST, true);
        }
        return key;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        var parts = new ArrayList<double[]>();
        boolean alone = alone(state);
        if (glass && alone) {
            return Block.box(6.45, 0, 6.45, 9.55, 16, 9.55);
        }
        if (cone) {
            for (double[] box : boxes) parts.add(box);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (hasLink(state, direction)) {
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
        boolean north = hasLink(state, Direction.NORTH);
        boolean south = hasLink(state, Direction.SOUTH);
        if (sockets != null || glass || state.getValue(GuardrailBlock.POST)) parts.add(Shape.b(6.2, 0, 6.2, 9.8, 16, 9.8));
        if (north) parts.add(Shape.b(7.4, 0, 0, 8.6, 16, 8));
        if (south) parts.add(Shape.b(7.4, 0, 8, 8.6, 16, 16));
        if (hasLink(state, Direction.EAST)) parts.add(Shape.b(8, 0, 7.4, 16, 16, 8.6));
        if (hasLink(state, Direction.WEST)) parts.add(Shape.b(0, 0, 7.4, 8, 16, 8.6));
        return Shape.of(parts.toArray(double[][]::new), Direction.NORTH, 0, 0);
    }
}
