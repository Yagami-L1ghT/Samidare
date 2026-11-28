package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ParasolBlock extends MultiBlock {
    public enum Color implements Props.Named {
        RED(""), GREEN("_green"), NAVY("_navy");

        private final String suffix;

        Color(String suffix) {
            this.suffix = suffix;
        }

        public String suffix() {
            return suffix;
        }
    }

    public static final EnumProperty<Color> COLOR = EnumProperty.create("color", Color.class);
    private static final double[][] BASE = {
            Shape.b(1.35, 0, 1.35, 14.65, 2.2, 14.65),
            Shape.b(6.5, 2.2, 6.5, 9.5, 16, 9.5)
    };
    private static final double[][] POLE = {Shape.b(7.1, 0, 7.1, 8.9, 16, 8.9)};
    private static final double[][] CLOSED = {Shape.b(5.8, 0, 5.8, 10.2, 16, 10.2)};
    private static final double[][] CENTER = {
            Shape.b(6, 0, 6, 10, 12, 10), Shape.b(0, 7.5, 0, 16, 12.5, 16)
    };

    public ParasolBlock(Properties properties) {
        super(properties, 1, 3);
        registerDefaultState(defaultBlockState().setValue(PlanarMultiBlock.X, 1).setValue(PlanarMultiBlock.Z, 1)
                .setValue(BlockStateProperties.OPEN, false).setValue(COLOR, Color.RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Props.ROW, PlanarMultiBlock.X, PlanarMultiBlock.Z, BlockStateProperties.OPEN, COLOR);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        var parts = new ArrayList<BlockPos>(state.getValue(BlockStateProperties.OPEN) ? 11 : 3);
        parts.add(anchor);
        parts.add(anchor.above());
        parts.add(anchor.above(2));
        if (state.getValue(BlockStateProperties.OPEN)) {
            Direction facing = state.getValue(FACING);
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    if (x != 1 || z != 1) parts.add(canopyPos(anchor, facing, x, z));
                }
            }
        }
        return parts;
    }

    private static BlockPos canopyPos(BlockPos anchor, Direction facing, int x, int z) {
        return anchor.above(2).relative(facing.getClockWise(), x - 1).relative(facing.getOpposite(), z - 1);
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(Props.ROW, index);
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return pos.below(state.getValue(Props.ROW)).relative(facing.getClockWise(), 1 - state.getValue(PlanarMultiBlock.X))
                .relative(facing.getOpposite(), 1 - state.getValue(PlanarMultiBlock.Z));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return state.getValue(Props.ROW) == 0 && side == Direction.DOWN
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP, SupportType.CENTER)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        return mirror == net.minecraft.world.level.block.Mirror.NONE ? out
                : out.setValue(PlanarMultiBlock.X, 2 - state.getValue(PlanarMultiBlock.X));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (isCenter(state) || state.getValue(BlockStateProperties.OPEN)) {
            super.onRemove(state, level, pos, replacement, moved);
        }
    }

    private static boolean isCenter(BlockState state) {
        return state.getValue(PlanarMultiBlock.X) == 1 && state.getValue(PlanarMultiBlock.Z) == 1;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        int row = state.getValue(Props.ROW);
        Direction facing = state.getValue(FACING);
        if (row == 0) return Shape.of(BASE, facing, 0, 0);
        if (row == 1) return Shape.of(POLE, facing, 0, 0);
        if (isCenter(state)) {
            return Shape.of(state.getValue(BlockStateProperties.OPEN) ? CENTER : CLOSED, facing, 0, 0);
        }
        int x = state.getValue(PlanarMultiBlock.X), z = state.getValue(PlanarMultiBlock.Z);
        return Shape.of(new double[][]{Shape.b(x == 0 ? 2 : 0, 0, z == 0 ? 2 : 0,
                x == 2 ? 14 : 16, x == 1 || z == 1 ? 8.5 : 7.5, z == 2 ? 14 : 16)}, facing, 0, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos anchor = anchorPos(state, pos);
        if (!isComplete(level, state, anchor)) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) {
            setAll(level, state, pos, member -> member.cycle(COLOR));
            return InteractionResult.CONSUME;
        }
        boolean open = state.getValue(BlockStateProperties.OPEN);
        if (!open && !openCanopy(level, anchor, level.getBlockState(anchor.above(2)), player, hit.getDirection())) {
            return InteractionResult.FAIL;
        }
        if (open) {
            for (BlockPos part : cells(state, anchor).subList(3, 11)) removeCanopyPiece(level, part);
        }
        for (int row = 0; row <= 2; row++) {
            BlockPos part = anchor.above(row);
            level.setBlock(part, level.getBlockState(part).setValue(BlockStateProperties.OPEN, !open), UPDATE_ALL);
        }
        return InteractionResult.CONSUME;
    }

    private boolean openCanopy(Level level, BlockPos anchor, BlockState canopy, Player player, Direction face) {
        Direction facing = canopy.getValue(FACING);
        var positions = new ArrayList<BlockPos>(8);
        var states = new ArrayList<BlockState>(8);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                if (x == 1 && z == 1) continue;
                BlockPos pos = canopyPos(anchor, facing, x, z);
                BlockState piece = canopy.setValue(PlanarMultiBlock.X, x).setValue(PlanarMultiBlock.Z, z);
                if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, ItemStack.EMPTY)
                        || !level.isEmptyBlock(pos) || !level.isUnobstructed(piece, pos, CollisionContext.empty())) return false;
                positions.add(pos);
                states.add(piece);
            }
        }
        for (int i = 0; i < positions.size(); i++) {
            if (!level.setBlock(positions.get(i), states.get(i), UPDATE_CLIENTS)) {
                for (int j = 0; j < i; j++) level.setBlock(positions.get(j), Blocks.AIR.defaultBlockState(), UPDATE_CLIENTS);
                return false;
            }
        }
        for (int i = 0; i < positions.size(); i++) {
            level.setBlock(positions.get(i), states.get(i).setValue(BlockStateProperties.OPEN, true), UPDATE_ALL);
        }
        return true;
    }

    private void removeCanopyPiece(Level level, BlockPos pos) {
        level.setBlock(pos, level.getBlockState(pos).setValue(BlockStateProperties.OPEN, false), UPDATE_CLIENTS);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
    }

    public static String model(BlockState state) {
        int row = state.getValue(Props.ROW);
        boolean open = state.getValue(BlockStateProperties.OPEN);
        if (state.getValue(PlanarMultiBlock.X) == 3 || state.getValue(PlanarMultiBlock.Z) == 3) return null;
        if (!isCenter(state) && (row < 2 || !open)) return null;
        String part = switch (row) {
            case 0 -> "base";
            case 1 -> "pole";
            default -> open ? "canopy_c" + state.getValue(PlanarMultiBlock.X) + "_z" + state.getValue(PlanarMultiBlock.Z)
                    : "canopy_closed";
        };
        return "outdoor_parasol_" + part + state.getValue(COLOR).suffix();
    }
}
