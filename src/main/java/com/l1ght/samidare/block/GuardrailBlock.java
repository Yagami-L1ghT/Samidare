package com.l1ght.samidare.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class GuardrailBlock extends FacingBlock {
    public static final double STEP = 5.75;
    public static final IntegerProperty NX = IntegerProperty.create("nx", 0, 2);
    public static final IntegerProperty NZ = IntegerProperty.create("nz", 0, 2);
    public static final BooleanProperty POST = BooleanProperty.create("post");
    public static final Map<Direction, BooleanProperty> ARMS = Map.of(Direction.NORTH, BlockStateProperties.NORTH,
            Direction.EAST, BlockStateProperties.EAST, Direction.SOUTH, BlockStateProperties.SOUTH,
            Direction.WEST, BlockStateProperties.WEST);

    public GuardrailBlock(Properties p) {
        super(p);
        BlockState s = defaultBlockState().setValue(NX, 1).setValue(NZ, 1).setValue(POST, false);
        for (BooleanProperty arm : ARMS.values()) s = s.setValue(arm, false);
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(NX, NZ, POST, BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return connect(super.getStateForPlacement(c), c.getLevel(), c.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
        return d.getAxis().isHorizontal() ? connect(s, l, p) : s;
    }

    private boolean linked(BlockState s, BlockState n, Direction d) {
        IntegerProperty cross = d.getAxis() == Direction.Axis.Z ? NX : NZ;
        return n.is(this) && n.getValue(cross).equals(s.getValue(cross));
    }

    private BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        int count = 0;
        for (var e : ARMS.entrySet()) {
            boolean on = linked(s, l.getBlockState(p.relative(e.getKey())), e.getKey());
            s = s.setValue(e.getValue(), on);
            if (on) count++;
        }
        boolean ns = s.getValue(BlockStateProperties.NORTH) && s.getValue(BlockStateProperties.SOUTH);
        boolean ew = s.getValue(BlockStateProperties.EAST) && s.getValue(BlockStateProperties.WEST);
        boolean straight = count == 2 && (ns || ew);
        return s.setValue(POST, count > 0 && (!straight || Math.floorMod(p.getX() + p.getZ(), 2) == 0));
    }

    public static BlockState rotateArms(BlockState s, Map<Direction, BooleanProperty> arms, Rotation r) {
        BlockState out = s;
        for (var e : arms.entrySet()) out = out.setValue(arms.get(r.rotate(e.getKey())), s.getValue(e.getValue()));
        return out;
    }

    public static BlockState mirrorArms(BlockState s, Map<Direction, BooleanProperty> arms, Mirror m) {
        BlockState out = s;
        for (var e : arms.entrySet()) out = out.setValue(arms.get(m.mirror(e.getKey())), s.getValue(e.getValue()));
        return out;
    }

    public static BlockState mirrorFacingArms(BlockState state, Mirror mirror) {
        // These connection flags use world directions, not directions relative to FACING.
        return mirrorArms(state.setValue(FACING, mirror.mirror(state.getValue(FACING))), ARMS, mirror);
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        int x = s.getValue(NX), z = s.getValue(NZ);
        BlockState out = rotateArms(super.rotate(s, r), ARMS, r);
        return switch (r) {
            case CLOCKWISE_90 -> out.setValue(NX, 2 - z).setValue(NZ, x);
            case COUNTERCLOCKWISE_90 -> out.setValue(NX, z).setValue(NZ, 2 - x);
            case CLOCKWISE_180 -> out.setValue(NX, 2 - x).setValue(NZ, 2 - z);
            case NONE -> out;
        };
    }

    @Override
    protected BlockState mirror(BlockState s, Mirror m) {
        BlockState out = mirrorFacingArms(s, m);
        return switch (m) {
            case LEFT_RIGHT -> out.setValue(NZ, 2 - s.getValue(NZ));
            case FRONT_BACK -> out.setValue(NX, 2 - s.getValue(NX));
            case NONE -> out;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!pl.isShiftKeyDown()) return InteractionResult.PASS;
        if (!l.isClientSide()) {
            Direction left = pl.getDirection().getCounterClockWise();
            boolean ns = s.getValue(BlockStateProperties.NORTH) || s.getValue(BlockStateProperties.SOUTH);
            boolean ew = s.getValue(BlockStateProperties.EAST) || s.getValue(BlockStateProperties.WEST);
            Direction.Axis shift;
            if (!ns && !ew) shift = s.getValue(FACING).getAxis();
            else if (ns && ew) shift = left.getAxis();
            else shift = ns ? Direction.Axis.X : Direction.Axis.Z;
            Direction first = left.getAxis() == shift ? left : pl.getDirection();
            IntegerProperty axis = shift == Direction.Axis.X ? NX : NZ;
            int step = first.getAxisDirection().getStep(), v = s.getValue(axis) - 1;
            int next = v == 0 ? step : v == step ? -step : 0;
            l.setBlock(p, connect(s.setValue(axis, next + 1), l, p), 3);
            l.playSound(null, p, getSoundType(s, l, p, pl).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        BlockState key = state.setValue(FACING, Direction.NORTH);
        return ARMS.values().stream().noneMatch(state::getValue) ? key.setValue(POST, false) : key;
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        double cx = 8 + (s.getValue(NX) - 1) * STEP, cz = 8 + (s.getValue(NZ) - 1) * STEP;
        if (ARMS.values().stream().noneMatch(s::getValue)) {
            return Block.box(cx - 1.2, 0, cz - 1.2, cx + 1.2, 15, cz + 1.2);
        }
        VoxelShape shape = s.getValue(POST) ? Block.box(cx - 1.2, 0, cz - 1.2, cx + 1.2, 16, cz + 1.2) : Shapes.empty();
        if (s.getValue(BlockStateProperties.NORTH)) shape = Shapes.or(shape, Block.box(cx - 1, 0, 0, cx + 1, 16, cz));
        if (s.getValue(BlockStateProperties.SOUTH)) shape = Shapes.or(shape, Block.box(cx - 1, 0, cz, cx + 1, 16, 16));
        if (s.getValue(BlockStateProperties.WEST)) shape = Shapes.or(shape, Block.box(0, 0, cz - 1, cx, 16, cz + 1));
        if (s.getValue(BlockStateProperties.EAST)) shape = Shapes.or(shape, Block.box(cx, 0, cz - 1, 16, 16, cz + 1));
        return shape.optimize();
    }
}
