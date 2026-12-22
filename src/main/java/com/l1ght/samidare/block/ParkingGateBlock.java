package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class ParkingGateBlock extends FacingBlock implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public ParkingGateBlock(Properties properties, double[]... boxes) {
        super(properties, boxes);
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(RoadSignalBlock.WIRED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN, RoadSignalBlock.WIRED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                boolean wired = !state.getValue(RoadSignalBlock.WIRED);
                state = state.setValue(RoadSignalBlock.WIRED, wired);
                level.setBlock(pos, state, UPDATE_CLIENTS);
                if (wired) setOpen(state, level, pos, level.hasNeighborSignal(pos));
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.samidare.parking_control."
                        + (wired ? "wired" : "manual")));
            } else if (!state.getValue(RoadSignalBlock.WIRED)) setOpen(state, level, pos, !state.getValue(OPEN));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation orientation, boolean moved) {
        if (!level.isClientSide() && state.getValue(RoadSignalBlock.WIRED)) {
            setOpen(state, level, pos, level.hasNeighborSignal(pos));
        }
    }

    private void setOpen(BlockState state, Level level, BlockPos pos, boolean open) {
        if (state.getValue(OPEN) != open && level.setBlock(pos, state.setValue(OPEN, open), UPDATE_ALL)) {
            if (level.getBlockEntity(pos) instanceof Entity be) {
                be.changed = level.getGameTime();
                be.setChanged();
                level.sendBlockUpdated(pos, be.getBlockState(), state, 3);
            }
            level.playSound(null, pos, open ? net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN
                    : net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
        }
    }

    public static float raised(boolean open, long changed, long time, float tick) {
        float p = net.minecraft.util.Mth.clamp((time - changed + tick) / 20f, 0, 1);
        return open ? p : 1 - p;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    public static final class Entity extends BlockEntity {
        public long changed;

        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.PARKING_GATE_BE.get(), pos, state);
        }

        @Override
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            tag.putLong("changed", changed);
        storage261.store(tag);
    }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            changed = tag.getLongOr("changed", 0L);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("changed", changed);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
