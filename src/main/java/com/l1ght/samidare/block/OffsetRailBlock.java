package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class OffsetRailBlock extends FacingBlock {
    protected OffsetRailBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Props.OFFSET, Props.Offset.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.OFFSET);
    }

    public static double offset(Props.Offset offset) {
        return switch (offset) {
            case LEFT -> 0;
            case CENTER -> 5.75;
            case RIGHT -> 11.5;
        };
    }

    public static String offsetModel(String name, Props.Offset offset) {
        return offset == Props.Offset.LEFT ? name : name + "_" + offset.getSerializedName();
    }

    protected static VoxelShape shift(VoxelShape shape, Direction facing, Props.Offset offset) {
        double distance = offset(offset) / 16;
        return distance == 0 ? shape : shape.move(facing.getOpposite().getStepX() * distance, 0,
                facing.getOpposite().getStepZ() * distance);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            BlockState shifted = state.setValue(Props.OFFSET, state.getValue(Props.OFFSET).next());
            level.setBlock(pos, updateOffset(shifted, level, pos), UPDATE_ALL);
            level.playSound(null, pos, getSoundType(state, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    protected abstract BlockState updateOffset(BlockState state, Level level, BlockPos pos);
}
