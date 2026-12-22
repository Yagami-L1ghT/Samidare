package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.BuildingDoorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import static com.l1ght.samidare.block.konbini.AutoDoorBlock.MOVING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

public final class ResidentialAutoDoorBlock extends BuildingDoorBlock implements EntityBlock {
    public static final float MAIN_TRAVEL = 9.81f;
    public static final float SECONDARY_TRAVEL = 5.08f;

    public ResidentialAutoDoorBlock(Properties properties) {
        super(properties, 2, Kind.AUTOMATIC);
        registerDefaultState(defaultBlockState().setValue(MOVING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOVING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return anchor(state) ? new AutoDoorBlockEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            BlockPos anchor = anchorPos(state, pos);
            activate(server, anchor, server.getBlockState(anchor));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    void detect(ServerLevel level, BlockPos pos, BlockState state, AABB player) {
        AABB doorway = doorway(pos, state);
        boolean northSouth = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        if (player.intersects(doorway.inflate(northSouth ? .15 : 1.75, .1, northSouth ? 1.75 : .15))) {
            activate(level, pos.immutable(), state);
        }
    }

    private AABB doorway(BlockPos pos, BlockState state) {
        return new AABB(pos).minmax(new AABB(pos.relative(state.getValue(FACING).getClockWise()))).expandTowards(0, 1, 0);
    }

    private void activate(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(this) || !isComplete(level, state, pos)
                || !(level.getChunkAt(pos).getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE)
                instanceof AutoDoorBlockEntity door)) return;
        door.holdOpen(level.getGameTime());
        if (!state.getValue(OPEN) || state.getValue(MOVING) && !door.opening()) {
            move(level, pos, state, door, true);
        } else {
            // An old save can already contain an open door without any scheduled tick.
            level.scheduleTick(pos, this, AutoDoorBlockEntity.TRAVEL_TICKS);
        }
    }

    private void move(ServerLevel level, BlockPos pos, BlockState state, AutoDoorBlockEntity door, boolean open) {
        door.start(level.getGameTime(), state.getValue(MOVING), open);
        setAll(level, state, pos, member -> member.setValue(OPEN, true).setValue(MOVING, true));
        BlockState next = level.getBlockState(pos);
        level.sendBlockUpdated(pos, next, next, UPDATE_CLIENTS);
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.BLOCKS, .42f, 1.15f);
        level.scheduleTick(pos, this, AutoDoorBlockEntity.TRAVEL_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof AutoDoorBlockEntity door) || !isComplete(level, state, pos)) return;
        long now = level.getGameTime();
        if (state.getValue(MOVING)) {
            int travel = door.ticksLeft(now);
            if (travel > 0) {
                level.scheduleTick(pos, this, travel);
                return;
            }
            if (!door.opening() && occupied(level, pos, state)) {
                activate(level, pos, state);
                return;
            }
            setAll(level, state, pos, member -> member.setValue(MOVING, false).setValue(OPEN, door.opening()));
            if (!door.opening()) return;
        }
        if (!state.getValue(OPEN)) return;
        int hold = door.holdLeft(now);
        if (hold > 0 || occupied(level, pos, state)) {
            level.scheduleTick(pos, this, Math.max(4, hold));
        } else {
            move(level, pos, level.getBlockState(pos), door, false);
        }
    }

    private boolean occupied(ServerLevel level, BlockPos pos, BlockState state) {
        return !level.getEntitiesOfClass(LivingEntity.class, doorway(pos, state),
                entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }
}
