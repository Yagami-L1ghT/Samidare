package com.l1ght.samidare.block;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FurnitureBedBlock extends PlanarMultiBlock {
    private static final double[][] HEAD = {Shape.b(0, 0, 0, 16, 9.6, 1.5), Shape.b(0, 0, 1.5, 16, 7.1, 16)};
    public FurnitureBedBlock(Properties properties, List<Cell> parts, double[] box) {
        super(properties, parts, true, box);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OCCUPIED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.OCCUPIED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        BlockPos anchor = anchorPos(state, pos);
        if (!isComplete(level, state, anchor)) return InteractionResult.FAIL;
        BlockPos head = pos.relative(state.getValue(FACING), state.getValue(Z));
        if (level.getBlockState(head).getValue(BlockStateProperties.OCCUPIED)) {
            server.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("block.minecraft.bed.occupied"));
            return InteractionResult.CONSUME;
        }
        if (!level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.BED_RULE, head).canSetSpawn(level)) {
            level.removeBlock(head, false);
            level.explode(null, level.damageSources().badRespawnPointExplosion(net.minecraft.world.phys.Vec3.atCenterOf(head)),
                    null, head.getX() + .5, head.getY() + .5, head.getZ() + .5, 5, true, Level.ExplosionInteraction.BLOCK);
            return InteractionResult.CONSUME;
        }
        server.startSleepInBed(head).ifLeft(problem -> {
            if (problem.message() != null) server.sendOverlayMessage(problem.message());
        });
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, LivingEntity entity) {
        return true;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return state.getValue(Z) == 0 ? Shape.of(HEAD, state.getValue(FACING), 0, 0) : super.computeShape(state);
    }

    @Override
    public Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(FACING);
    }

    @Override
    public void setBedOccupied(BlockState state, Level level, BlockPos pos, LivingEntity entity, boolean occupied) {
        level.setBlock(pos, state.setValue(BlockStateProperties.OCCUPIED, occupied), UPDATE_CLIENTS);
    }

    @Override
    public Optional<ServerPlayer.RespawnPosAngle> getRespawnPosition(BlockState state, EntityType<?> type,
            LevelReader level, BlockPos pos, float angle) {
        return BedBlock.findStandUpPosition(type, level, pos, state.getValue(FACING), angle)
                .map(location -> new ServerPlayer.RespawnPosAngle(location, angle, 0f));
    }
}
