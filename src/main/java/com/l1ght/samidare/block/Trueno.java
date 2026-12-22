package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A parked car, not a vehicle entity. Only the front left cell owns the hinges. */
public final class Trueno extends MultiBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 15);
    private static final double[][] BODY = {
        {2,3,6,30,12,15}, {2,3,15,30,14,26}, {2,3,26,30,14,73}, {3,12,24,29,17,30},
        {4,14,30,28,21,59}, {4,14,59,28,17,64},
        {2,0,14,6,8,24}, {26,0,14,30,8,24}, {2,0,54,6,8,64}, {26,0,54,30,8,64}
    };
    public Trueno(Properties properties) {
        super(properties, 1, 1);
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, CELL);
    }
    private static int z(int i) { return i < 10 ? i / 2 : (i - 8) / 2; }
    @Override public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        var cells = new ArrayList<BlockPos>(16);
        for (int i = 0; i < 16; i++) cells.add(anchor.relative(facing.getClockWise(), i % 2)
                .relative(facing.getOpposite(), z(i)).above(i / 10));
        return cells;
    }
    @Override public BlockState memberAt(BlockState state, int index) { return state.setValue(CELL, index); }
    @Override public BlockPos anchorPos(BlockState state, BlockPos pos) {
        int i = state.getValue(CELL);
        var facing = state.getValue(FACING);
        return pos.relative(facing.getCounterClockWise(), i % 2).relative(facing, z(i)).below(i / 10);
    }
    @Override public boolean hasSupport(Level level, BlockPos anchor, Direction facing) { return true; }
    @Override protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos other, BlockState next, net.minecraft.util.RandomSource random) { return state; }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).setValue(CELL, state.getValue(CELL) ^ 1);
    }
    @Override protected VoxelShape computeShape(BlockState state) {
        int i = state.getValue(CELL);
        return Shape.clipped(BODY, state.getValue(FACING), 16 * (i % 2), 16 * (i / 10), 16 * z(i));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) == 0 ? new Hinges(pos, state) : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var root = anchorPos(state, pos);
        if (!level.hasChunkAt(root) || !(level.getBlockEntity(root) instanceof Hinges hinges)) return InteractionResult.PASS;
        var front = state.getValue(FACING);
        var right = front.getClockWise();
        Vec3 p = hit.getLocation().subtract(Vec3.atBottomCenterOf(root));
        double x = 8 + 16 * (p.x * right.getStepX() + p.z * right.getStepZ());
        double depth = 8 - 16 * (p.x * front.getStepX() + p.z * front.getStepZ());
        int side = x >= 16 ? 1 : 0;
        if (depth >= 27 && depth < 59 && (player.isShiftKeyDown() || depth >= 47)) {
            boolean rear = depth >= 47;
            var seat = root.relative(right, side).relative(front.getOpposite(), rear ? 3 : 2);
            if (!level.hasChunkAt(seat) || !memberMatches(level.getBlockState(seat), state, seat, root)) return InteractionResult.FAIL;
            Vec3 location = Vec3.atBottomCenterOf(seat).add(0, .34, 0).relative(front, rear ? .36 : .12);
            return FurnitureSeat.sitAt(level, seat, player, front, side + (rear ? 2 : 0), location);
        }
        if (!player.mayBuild() || !level.mayInteract(player, root)) return InteractionResult.FAIL;
        int part = depth < 13 ? 4 : depth < 27 ? 2 : depth >= 59 ? 3 : side;
        if (!level.isClientSide()) hinges.toggle(part);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
    static boolean clearSeat(Level level, BlockPos support, net.minecraft.world.phys.AABB body) {
        var state = level.getBlockState(support);
        var car = (Trueno) state.getBlock();
        var anchor = car.anchorPos(state, support);
        for (var at : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            if (!level.hasChunkAt(at)) return false;
            var other = level.getBlockState(at);
            if (!car.memberMatches(other, state, at, anchor) && !other.getCollisionShape(level, at).isEmpty()) return false;
        }
        return true;
    }
    public static final class Hinges extends BlockEntity {
        private int mask;
        private final long[] starts = new long[5];
        private final float[] from = new float[5];
        private boolean initialized;
        public Hinges(BlockPos pos, BlockState state) { super(SamidareContent.TRUENO_BE.get(), pos, state); }
        public boolean open(int i) { return (mask & 1 << i) != 0; }
        public float progress(int i, long now, float partial) {
            float t = Math.clamp((now - starts[i] + partial) / (i == 4 ? 5f : 9f), 0f, 1f);
            return from[i] + ((open(i) ? 1 : 0) - from[i]) * t * t * (3 - 2 * t);
        }
        void toggle(int i) {
            mask ^= 1 << i;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), UPDATE_CLIENTS);
            level.playSound(null, worldPosition, open(i) ? net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN :
                    net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, .35f, .85f);
        }
        @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            tag.putByte("hinges", (byte)mask);
        storage261.store(tag);
    }
        @Override protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            int next = tag.getByteOr("hinges", (byte) 0) & 31;
            long now = level == null ? 0 : level.getGameTime();
            for (int i = 0; i < 5; i++) {
                if (!initialized) from[i] = (next >> i) & 1;
                else if (((next ^ mask) & 1 << i) != 0) {
                    from[i] = progress(i, now, 0);
                    starts[i] = now;
                }
            }
            initialized = true;
            mask = next;
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }
}
