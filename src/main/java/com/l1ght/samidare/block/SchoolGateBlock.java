package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class SchoolGateBlock extends ConnBlock {
    private static final double[][] OPEN = {Shape.b(0, 0, 6.6, 16, 2.5, 9.4)};

    public SchoolGateBlock(Properties properties) {
        super(properties, Shape.b(0, 0, 6.2, 16, 14.3, 9.4));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.OPEN);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return state.getValue(BlockStateProperties.OPEN) ? OPEN : super.boxes(state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || player.isSpectator()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            boolean open = !state.getValue(BlockStateProperties.OPEN);
            Direction facing = state.getValue(FACING);
            List<BlockPos> group = new ArrayList<>();
            group.add(pos);
            for (Direction along : List.of(facing.getClockWise(), facing.getCounterClockWise())) {
                BlockPos part = pos.relative(along);
                while (level.hasChunkAt(part)) {
                    BlockState member = level.getBlockState(part);
                    if (!member.is(this) || member.getValue(FACING) != facing) break;
                    group.add(part);
                    part = part.relative(along);
                }
            }
            for (BlockPos member : group) {
                if (!level.mayInteract(player, member)
                        || !player.mayUseItemAt(member, hit.getDirection(), player.getMainHandItem())) return InteractionResult.FAIL;
                if (!open && !level.isUnobstructed(level.getBlockState(member).setValue(BlockStateProperties.OPEN, false),
                        member, net.minecraft.world.phys.shapes.CollisionContext.empty())) return InteractionResult.FAIL;
            }
            for (BlockPos member : group) {
                level.setBlock(member, level.getBlockState(member).setValue(BlockStateProperties.OPEN, open), UPDATE_CLIENTS);
            }
            level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, .55f, 1.06f);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
