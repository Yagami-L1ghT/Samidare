package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A straight splice: the profile of each arm comes from the actual adjacent course. */
public final class MeshTransitionPostBlock extends MultiBlock {
    public static final String GREEN = "green_mesh_transition_post";
    public static final String BALL = "ball_net_transition_post";
    private final ConnectedPanelBlock.Mesh mesh;
    private final Ports ports;

    public enum Profile implements StringRepresentable {
        NONE("none", "", ""),
        GREEN_LOW("short", "green_mesh_side_cutout", "green_mesh_transition_clip_short"),
        GREEN_BASE("bottom", "green_mesh_tall_side_r0_cutout", "green_mesh_transition_clip_bottom"),
        GREEN_TOP("top", "green_mesh_tall_side_r1_cutout", "green_mesh_transition_clip_top"),
        BALL_BASE("bottom", "ball_net_side_r0_cutout", "ball_net_transition_clip_bottom"),
        BALL_MIDDLE("middle", "ball_net_side_r1_cutout", "ball_net_transition_clip_middle"),
        BALL_TOP("top", "ball_net_side_r2_cutout", "ball_net_transition_clip_top"),
        BALL_STACKED("stacked", "ball_net_single_side_cutout", "ball_net_transition_clip_middle");

        private final String id;
        private final String model;
        private final String clip;
        Profile(String id, String model, String clip) { this.id = id; this.model = model; this.clip = clip; }
        @Override public String getSerializedName() { return id; }
        public String model() { return model; }
        public String clip() { return clip; }
    }

    private record Ports(EnumProperty<Profile> left, EnumProperty<Profile> right) {
        Ports(List<Profile> profiles) {
            this(EnumProperty.create("left", Profile.class, profiles), EnumProperty.create("right", Profile.class, profiles));
        }
    }

    private static final Ports GREEN_PORTS = new Ports(List.of(Profile.NONE, Profile.GREEN_LOW, Profile.GREEN_BASE, Profile.GREEN_TOP));
    private static final Ports BALL_PORTS = new Ports(List.of(Profile.NONE, Profile.BALL_BASE, Profile.BALL_MIDDLE, Profile.BALL_TOP, Profile.BALL_STACKED));

    public static boolean handles(String id) { return GREEN.equals(id) || BALL.equals(id); }

    public MeshTransitionPostBlock(Properties properties, String id, int height) {
        this(properties, ConnectedPanelBlock.Mesh.of(id), height, GREEN.equals(id) ? GREEN_PORTS : BALL_PORTS);
    }

    private MeshTransitionPostBlock(Properties properties, ConnectedPanelBlock.Mesh mesh, int height, Ports ports) {
        super(properties, 1, height, new Property<?>[]{ports.left(), ports.right()});
        this.mesh = mesh;
        this.ports = ports;
        registerDefaultState(defaultBlockState().setValue(left(), Profile.NONE).setValue(right(), Profile.NONE));
    }

    public EnumProperty<Profile> left() { return ports.left(); }
    public EnumProperty<Profile> right() { return ports.right(); }

    @Override
    protected MapCodec<MeshTransitionPostBlock> codec() {
        return simpleCodec(properties -> new MeshTransitionPostBlock(properties, mesh, h, ports));
    }

    boolean accepts(BlockState state, ConnectedPanelBlock.Mesh family, Direction side) {
        return mesh == family && state.getValue(FACING).getAxis() != side.getAxis() && side.getAxis().isHorizontal();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var preferred = super.getStateForPlacement(context);
        var level = context.getLevel();
        var at = context.getClickedPos();
        // Prefer the plane of an actual attachment, then the plane with the most courses.
        // No nearby fence: use the same facing as ordinary posts.
        var best = preferred;
        int bestScore = -1;
        for (int turn = 0; turn < 2; turn++) {
            var state = turn == 0 ? preferred : preferred.setValue(FACING, preferred.getValue(FACING).getClockWise());
            int score = 0;
            var rightSide = state.getValue(FACING).getClockWise();
            for (int y = 0; y < h; y++) {
                var row = connect(member(state, 0, y), level, at.above(y));
                if (row.getValue(left()) != Profile.NONE) score += rightSide == context.getClickedFace() ? 8 : 1;
                if (row.getValue(right()) != Profile.NONE) score += rightSide.getOpposite() == context.getClickedFace() ? 8 : 1;
            }
            if (score > bestScore) {
                best = state;
                bestScore = score;
            }
        }
        return connect(best, level, at);
    }

    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        var rightSide = state.getValue(FACING).getClockWise();
        return readSide(readSide(state, level, pos, rightSide.getOpposite(), left()), level, pos, rightSide, right());
    }

    private BlockState readSide(BlockState state, BlockGetter level, BlockPos pos, Direction side, EnumProperty<Profile> property) {
        var adjacent = pos.relative(side);
        if (level instanceof LevelReader reader && !reader.hasChunkAt(adjacent)) return state;
        return state.setValue(property, profile(level.getBlockState(adjacent), side.getOpposite()));
    }

    private Profile profile(BlockState facingNeighbor, Direction towardPost) {
        var neighbor = facingNeighbor.getBlock();
        int row = rowOf(facingNeighbor);
        if (neighbor instanceof ConnectedPanelBlock panel && panel.mesh() == mesh && panel.hasPort(facingNeighbor, towardPost)) {
            if (mesh == ConnectedPanelBlock.Mesh.GREEN) {
                return panel.h == 1 ? Profile.GREEN_LOW : row == 0 ? Profile.GREEN_BASE : Profile.GREEN_TOP;
            }
            if (panel.h == 1) {
                return facingNeighbor.hasProperty(Props.UP) && facingNeighbor.getValue(Props.UP) ? Profile.BALL_STACKED : Profile.BALL_TOP;
            }
            return row == 0 ? Profile.BALL_BASE : row == panel.h - 1 ? Profile.BALL_TOP : Profile.BALL_MIDDLE;
        }
        if (mesh == ConnectedPanelBlock.Mesh.GREEN && neighbor instanceof MeshPostBlock post && post.hasPort(facingNeighbor, towardPost)) {
            return Profile.GREEN_LOW;
        }
        if (neighbor instanceof ExportedMultiBlock.Gate gate && gate.connectsMesh(facingNeighbor, mesh, towardPost)) {
            if (mesh == ConnectedPanelBlock.Mesh.GREEN) return gate.h == 1 ? Profile.GREEN_LOW : row == 0 ? Profile.GREEN_BASE : Profile.GREEN_TOP;
            return row == 0 ? Profile.BALL_BASE : Profile.BALL_TOP;
        }
        return Profile.NONE;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        var next = super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
        if (!next.is(this) || !accepts(next, mesh, side)) return next;
        return next.setValue(side == next.getValue(FACING).getClockWise() ? right() : left(), profile(neighbor, side.getOpposite()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide() && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        PanelChunkRefresh.refreshPlacement(level, pos);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror)
                .setValue(left(), state.getValue(right())).setValue(right(), state.getValue(left()));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        var facing = state.getValue(FACING);
        int row = rowOf(state);
        var shape = post(row);
        if (state.getValue(left()) != Profile.NONE) shape = Shapes.or(shape, arm(facing.getCounterClockWise()));
        if (state.getValue(right()) != Profile.NONE) shape = Shapes.or(shape, arm(facing.getClockWise()));
        return shape.optimize();
    }

    private static VoxelShape arm(Direction side) {
        return Shape.of(new double[][]{Shape.b(7.4, 0, 0, 8.6, 16, 8)}, side, 0, 0);
    }

    private VoxelShape post(int row) {
        var shaft = box(6.5, 0, 6.5, 9.5, 16, 9.5);
        if (row == 0) return Shapes.or(shaft, box(4.5, 0, 4.5, 11.5, 1.5, 11.5));
        return row == h - 1 ? Shapes.or(shaft, box(6, 15, 6, 10, 16, 10)) : shaft;
    }
}
