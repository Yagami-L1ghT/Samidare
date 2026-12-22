package com.l1ght.samidare.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class AeroAquariumBlock extends FacingBlock {
    private enum Contents implements Props.Named {
        FISH, WATER, EMPTY
    }

    private static final EnumProperty<Contents> CONTENTS = EnumProperty.create("contents", Contents.class);

    public AeroAquariumBlock(Properties properties) {
        super(properties, Shape.b(.75, 0, 2.5, 15.25, 12.25, 13.5),
                Shape.b(10.75, 10.6, 12.4, 13.12, 12.95, 14));
        registerDefaultState(defaultBlockState().setValue(CONTENTS, Contents.FISH));
    }

    @Override
    protected MapCodec<AeroAquariumBlock> codec() {
        return simpleCodec(AeroAquariumBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONTENTS);
    }

    public String model(BlockState state) {
        Contents contents = state.getValue(CONTENTS);
        return contents == Contents.FISH ? "aero_aquarium" : "aero_aquarium_" + contents.getSerializedName();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) level.setBlock(pos, state.cycle(CONTENTS), UPDATE_CLIENTS);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
