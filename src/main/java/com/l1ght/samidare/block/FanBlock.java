package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class FanBlock extends UsableFurnitureBlock.Appliance implements EntityBlock {
    public final boolean outdoor;

    public FanBlock(Properties properties, boolean outdoor, double[]... boxes) {
        super(properties, "fan", boxes);
        this.outdoor = outdoor;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RotorEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (outdoor && !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) == null) level.setBlockEntity(newBlockEntity(pos, state));
        if (outdoor) return UsableFurnitureBlock.toggle(level, pos, "fan",
                () -> level.setBlock(pos, state.cycle(BlockStateProperties.LIT), UPDATE_ALL));
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public static final class RotorEntity extends BlockEntity {
        public RotorEntity(BlockPos pos, BlockState state) {
            super(SamidareContent.FAN_BE.get(), pos, state);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
