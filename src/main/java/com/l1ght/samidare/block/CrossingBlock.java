package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class CrossingBlock extends FacingBlock implements EntityBlock {
    public static final int ARM_BLOCKS = 5;
    private static final int TRAVEL = 30;
    private static final int WARNING_START = 120;
    private static final int ARM_START = 150;
    private static final int ARM_RETURN = 260;
    private static final int WARNING_END = ARM_RETURN + TRAVEL;
    private static final int CYCLE = 340;
    public final boolean barrier;

    public CrossingBlock(Properties properties, boolean barrier, double[]... boxes) {
        super(properties, boxes);
        this.barrier = barrier;
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide() && !oldState.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        syncCycle(state, level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation orientation, boolean moved) {
        if (!level.isClientSide()) syncCycle(state, level, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Entity crossing) {
            crossing.automatic = !crossing.automatic;
            crossing.setChanged();
            syncCycle(state, level, pos);
            player.sendOverlayMessage(Component.translatable("message.samidare.crossing."
                    + (crossing.automatic ? "automatic" : "redstone")));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private void syncCycle(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Entity crossing)) return;
        boolean powered = level.hasNeighborSignal(pos);
        long time = level.getGameTime();
        if (crossing.automatic && !powered) {
            int start = barrier ? ARM_START : WARNING_START;
            int end = barrier ? ARM_RETURN : WARNING_END;
            int phase = Math.floorMod(time, CYCLE);
            powered = phase >= start && phase < end;
            int next = phase < start ? start : phase < end ? end : CYCLE + start;
            level.scheduleTick(pos, this, next - phase);
        }
        if (powered == state.getValue(POWERED)) return;
        crossing.from = crossing.armDown(time, 0);
        crossing.start = time;
        crossing.setChanged();
        level.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    public static final class Entity extends BlockEntity {
        private float from;
        private long start;
        private boolean automatic = true;

        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.CROSSING_BE.get(), pos, state);
        }

        public float armDown(long now, float tick) {
            float target = getBlockState().getValue(POWERED) ? 1 : 0;
            float progress = Math.clamp((now - start + tick) / TRAVEL, 0, 1);
            return from + (target - from) * progress * progress * (3 - 2 * progress);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level != null && !level.isClientSide()) level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }

        @Override
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            tag.putFloat("from", from);
            tag.putLong("start", start);
            tag.putBoolean("automatic", automatic);
        storage261.store(tag);
    }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            from = tag.getFloatOr("from", 0f);
            start = tag.getLongOr("start", 0L);
            automatic = !tag.contains("automatic") || tag.getBooleanOr("automatic", false);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
