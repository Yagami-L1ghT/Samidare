package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.ParkEntrance;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A one-cell segment of the 1:3 park ramp, with independently mounted handrails. */
public final class ParkRampBlock extends FacingBlock implements com.l1ght.samidare.port.Removal {
    public static final BooleanProperty LEFT_RAIL = BooleanProperty.create("left_rail");
    public static final BooleanProperty RIGHT_RAIL = BooleanProperty.create("right_rail");
    private static final double LOWER_GRIP = 9.7;
    private static final double UPPER_GRIP = 13.1;
    private static final double GRIP_RADIUS = .53;
    private static final double PITCH = Math.toDegrees(Math.atan(1.0 / 3));
    private static final double GRIP_LENGTH = Math.hypot(16, 16.0 / 3);
    private final int rise;

    public ParkRampBlock(Properties properties, int rise) {
        super(properties);
        this.rise = rise;
        registerDefaultState(defaultBlockState().setValue(LEFT_RAIL, false).setValue(RIGHT_RAIL, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(properties -> new ParkRampBlock(properties, rise));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LEFT_RAIL, RIGHT_RAIL);
    }

    public int rise() {
        return rise;
    }

    static BooleanProperty railSide(BlockState state, BlockPos pos, Vec3 hit) {
        Direction right = state.getValue(FACING).getClockWise();
        double cross = (hit.x - pos.getX() - .5) * right.getStepX() + (hit.z - pos.getZ() - .5) * right.getStepZ();
        return cross >= 0 ? RIGHT_RAIL : LEFT_RAIL;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState rotated = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? rotated : rotated.setValue(LEFT_RAIL, state.getValue(RIGHT_RAIL))
                .setValue(RIGHT_RAIL, state.getValue(LEFT_RAIL));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return rampShape(state, true);
    }

    private VoxelShape rampShape(BlockState state, boolean barriers) {
        var boxes = new ArrayList<double[]>();
        for (int i = 0; i < 8; i++) {
            double start = i * 2;
            double height = rise * 16.0 / 3 + (start + 2) / 3;
            boxes.add(Shape.b(0, 0, start, 16, height, start + 2));
            for (BooleanProperty side : new BooleanProperty[]{LEFT_RAIL, RIGHT_RAIL}) {
                if (!barriers || !state.getValue(side)) continue;
                double center = side == LEFT_RAIL ? ParkAccessRailBlock.INSET : 16 - ParkAccessRailBlock.INSET;
                double floor = height - 2.0 / 3;
                boxes.add(Shape.b(center - GRIP_RADIUS, floor, start, center + GRIP_RADIUS,
                        height + ParkAccessRailBlock.RAIL_HEIGHT, start + 2));
            }
        }
        return Shape.unclipped(boxes.toArray(double[][]::new), state.getValue(FACING));
    }

    private VoxelShape outline(BlockState state) {
        var facing = state.getValue(FACING);
        var deck = rampShape(state, false);
        var rails = new ArrayList<OrientedOutline.Piece>();
        for (var side : new BooleanProperty[]{LEFT_RAIL, RIGHT_RAIL}) {
            if (!state.getValue(side)) continue;
            double x = side == LEFT_RAIL ? ParkAccessRailBlock.INSET : 16 - ParkAccessRailBlock.INSET;
            double base = (rise * 16.0 + 8) / 3;
            for (double grip : new double[]{LOWER_GRIP, UPPER_GRIP}) {
                double y = base + grip;
                double[] bounds = Shape.b(x - GRIP_RADIUS, y - GRIP_RADIUS, 8 - GRIP_LENGTH / 2,
                        x + GRIP_RADIUS, y + GRIP_RADIUS, 8 + GRIP_LENGTH / 2);
                rails.add(new OrientedOutline.Piece(bounds, Direction.Axis.X, PITCH, x, y, 8));
            }
            double[] post = Shape.b(x - .52, base, 7.48, x + .52, base + 13, 8.52);
            rails.add(new OrientedOutline.Piece(post, Direction.Axis.X, 0, x, base, 8));
        }
        return rails.isEmpty() ? deck : new OrientedOutline(deck, rails, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return outlines.computeIfAbsent(state, this::outline);
    }

    private final java.util.Map<BlockState,VoxelShape> outlines = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    protected VoxelShape getCollisionShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return super.getShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        BooleanProperty side = railSide(state, pos, hit.getLocation());
        if (!state.getValue(side)) return InteractionResult.PASS;
        if (!level.isClientSide() && level.setBlock(pos, state.setValue(side, false), UPDATE_ALL)) {
            if (!player.isCreative()) popResource(level, pos, new ItemStack(ParkEntrance.HANDRAIL.get()));
            ParkAccessRailBlock.refresh(level, pos);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) ParkAccessRailBlock.refresh(level, pos);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!replacement.is(this)) ParkAccessRailBlock.refresh(level, pos);
    }
}
