package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class GardenPlanterBlock extends FacingBlock {
    private enum Contents implements Props.Named { EMPTY, SOIL, PLANTED }

    private static final EnumProperty<Contents> CONTENTS = EnumProperty.create("contents", Contents.class);
    private final double soilHeight;

    public GardenPlanterBlock(Properties properties, double[][] boxes, double soilHeight) {
        super(properties, boxes);
        this.soilHeight = soilHeight;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(properties -> new GardenPlanterBlock(properties, boxes, soilHeight));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONTENTS);
    }

    public String modelSuffix(BlockState state) {
        return "_" + state.getValue(CONTENTS).getSerializedName();
    }

    double plantOffset(BlockState state) {
        return state.getValue(CONTENTS) == Contents.SOIL ? soilHeight / 16 - 1 : 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(CONTENTS), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
