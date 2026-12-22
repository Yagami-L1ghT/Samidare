package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RevolvingDoorBlock extends MultiBlock {
    public static final int SIZE = 3;
    public static final IntegerProperty X = IntegerProperty.create("model_x", 0, SIZE - 1);
    public static final IntegerProperty Z = IntegerProperty.create("model_z", 0, SIZE - 1);
    public static final IntegerProperty SPIN = IntegerProperty.create("spin", 0, 3);
    private static final double[][] HOUSING = housingBoxes();
    private static final double[][][] WINGS = {wingBoxes(0), wingBoxes(1), wingBoxes(2), wingBoxes(3)};
    private final ConcurrentHashMap<BlockState, VoxelShape> housingShapes = new ConcurrentHashMap<>();

    public RevolvingDoorBlock(Properties properties) {
        super(properties, SIZE, SIZE);
        registerDefaultState(defaultBlockState().setValue(X, 0).setValue(Props.ROW, 0).setValue(Z, 0).setValue(SPIN, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Props.ROW, X, Z, SPIN);
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        var out = new ArrayList<BlockPos>(SIZE * SIZE * SIZE);
        for (int z = 0; z < SIZE; z++)
            for (int row = 0; row < SIZE; row++)
                for (int x = 0; x < SIZE; x++)
                    out.add(anchor.relative(facing.getClockWise(), x).above(row).relative(facing.getOpposite(), z));
        return out;
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(X, index % SIZE).setValue(Props.ROW, index / SIZE % SIZE).setValue(Z, index / (SIZE * SIZE));
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return pos.relative(facing.getCounterClockWise(), state.getValue(X)).below(state.getValue(Props.ROW))
                .relative(facing, state.getValue(Z));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            int spin = (state.getValue(SPIN) + (player.isShiftKeyDown() ? 3 : 1)) % 4;
            setAll(level, state, pos, member -> member.setValue(SPIN, spin));
            level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, .4f, 1.4f);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shapes.or(housingShape(state), cellShape(WINGS[state.getValue(SPIN)], state));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // The stepped hand-operated rotor can turn through a player. Only the fixed assembly blocks movement.
        return housingShape(state);
    }

    private VoxelShape housingShape(BlockState state) {
        return housingShapes.computeIfAbsent(state.setValue(SPIN, 0), cell -> cellShape(HOUSING, cell));
    }

    private static VoxelShape cellShape(double[][] boxes, BlockState state) {
        return Shape.clipped(boxes, state.getValue(FACING), 16 * state.getValue(X),
                16 * state.getValue(Props.ROW), 16 * state.getValue(Z));
    }

    private static double[][] housingBoxes() {
        var boxes = new ArrayList<double[]>();
        disc(boxes, 23.45, 0, .36);
        disc(boxes, 23.45, 43.61, 47.4);
        boxes.add(Shape.b(22.78, .36, 22.78, 25.22, 43.61, 25.22));
        boxes.add(Shape.b(22.42, .36, 22.42, 25.58, 1.54, 25.58));
        double radius = 22.72;
        double half = radius * Math.tan(Math.PI / 16);
        for (int side : new int[]{0, 180}) {
            for (int panel = -2; panel <= 2; panel++) {
                double angle = Math.toRadians(side + 22.5 * panel);
                double x = 24 + radius * Math.cos(angle), z = 24 - radius * Math.sin(angle);
                double tx = -half * Math.sin(angle), tz = -half * Math.cos(angle);
                strip(boxes, x - tx, z - tz, x + tx, z + tz, .39, .36, 43.61, 2);
            }
            for (int joint = -5; joint <= 5; joint += 2) {
                double angle = Math.toRadians(side + 11.25 * joint);
                double vertex = radius / Math.cos(Math.PI / 16);
                double x = 24 + vertex * Math.cos(angle), z = 24 - vertex * Math.sin(angle);
                double halfWidth = Math.abs(joint) == 5 ? .64 : .4;
                boxes.add(Shape.b(x - halfWidth, .36, z - halfWidth, x + halfWidth, 43.64, z + halfWidth));
            }
        }
        return boxes.toArray(double[][]::new);
    }

    private static void disc(List<double[]> boxes, double radius, double y0, double y1) {
        double step = radius / 4;
        for (int i = 0; i < 4; i++) {
            double edge = Math.sqrt(radius * radius - Math.pow((i + .5) * step, 2));
            double inner = i * step, outer = (i + 1) * step;
            boxes.add(Shape.b(24 - edge, y0, 24 + inner, 24 + edge, y1, 24 + outer));
            boxes.add(Shape.b(24 - edge, y0, 24 - outer, 24 + edge, y1, 24 - inner));
        }
    }

    private static double[][] wingBoxes(int spin) {
        var boxes = new ArrayList<double[]>();
        for (int wing = 0; wing < 4; wing++) {
            double angle = Math.toRadians(45 + 22.5 * spin + 90 * wing);
            double x = Math.cos(angle), z = -Math.sin(angle);
            strip(boxes, 24 + x * 1.2, 24 + z * 1.2, 24 + x * 22.24, 24 + z * 22.24, .44, 1.23, 42.96, 6);
        }
        return boxes.toArray(double[][]::new);
    }

    private static void strip(List<double[]> boxes, double x0, double z0, double x1, double z1,
            double pad, double y0, double y1, int segments) {
        double dx = (x1 - x0) / segments, dz = (z1 - z0) / segments;
        for (int i = 0; i < segments; i++) {
            double x = x0 + i * dx, z = z0 + i * dz;
            boxes.add(Shape.b(Math.min(x, x + dx) - pad, y0, Math.min(z, z + dz) - pad,
                    Math.max(x, x + dx) + pad, y1, Math.max(z, z + dz) + pad));
        }
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? out : out.setValue(X, SIZE - 1 - state.getValue(X));
    }

    public static String model(String base, BlockState state) {
        int x = state.getValue(X), z = state.getValue(Z);
        return base + "_c" + x + "_z" + z + (x == 1 && z == 1 ? "_s" + state.getValue(SPIN) : "") + "_r" + state.getValue(Props.ROW);
    }
}
