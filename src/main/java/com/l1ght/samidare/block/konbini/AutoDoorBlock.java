package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class AutoDoorBlock extends DoorBlock implements EntityBlock {
    public enum Pair implements Props.Named {
        SINGLE(0), NEGATIVE(-1), POSITIVE(1);

        public final int slide;

        Pair(int slide) {
            this.slide = slide;
        }

        public String suffix() {
            return this == SINGLE ? "" : "_pair_" + getSerializedName();
        }
    }

    public static final BooleanProperty MOVING = BooleanProperty.create("moving");
    public static final EnumProperty<Pair> PAIR = EnumProperty.create("pair", Pair.class);
    private static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final double[][] FRAME = {Shape.b(0, 0, 7.25, .75, 32, 8.75),
            Shape.b(15.25, 0, 7.25, 16, 32, 8.75)};
    private static final double[][] NEGATIVE_FRAME = {FRAME[0]};
    private static final double[][] POSITIVE_FRAME = {FRAME[1]};
    private static final Map<ServerLevel, Map<Long, Set<BlockPos>>> DOORS = new WeakHashMap<>();

    public AutoDoorBlock(Properties properties) {
        super(properties, Kind.AUTO);
        registerDefaultState(defaultBlockState().setValue(MOVING, false).setValue(PAIR, Pair.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOVING, PAIR);
    }

    public static int slideDirection(BlockState state) {
        Pair pair = state.getValue(PAIR);
        if (pair != Pair.SINGLE) return pair.slide;
        return state.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.LEFT ? 1 : -1;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : withPair(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        BlockState updated = super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
        return updated.is(this) ? withPair(updated, level, pos) : updated;
    }

    private BlockState withPair(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Direction positive = facing.getClockWise();
        BlockPos anchor = anchorPos(state, pos);
        boolean previous = completeFacing(level, anchor.relative(positive.getOpposite()), facing);
        boolean next = completeFacing(level, anchor.relative(positive), facing);
        Pair pair = Pair.SINGLE;
        if (next && !previous
                && !completeFacing(level, anchor.relative(positive, 2), facing)) {
            pair = Pair.NEGATIVE;
        } else if (previous && !next
                && !completeFacing(level, anchor.relative(positive.getOpposite(), 2), facing)) {
            pair = Pair.POSITIVE;
        }
        return state.setValue(PAIR, pair);
    }

    private boolean completeFacing(net.minecraft.world.level.LevelReader level, BlockPos pos, Direction facing) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState lower = level.getBlockState(pos);
        return lower.is(this) && anchor(lower) && lower.getValue(FACING) == facing
                && memberMatches(level.getBlockState(pos.above()), lower, pos.above(), pos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return anchor(state) ? new AutoDoorBlockEntity(pos, state) : null;
    }

    @Override
    protected double[][] boxes(BlockState state) {
        if (!state.getValue(OPEN)) return super.boxes(state);
        return switch (state.getValue(PAIR)) {
            case SINGLE -> FRAME;
            case NEGATIVE -> NEGATIVE_FRAME;
            case POSITIVE -> POSITIVE_FRAME;
        };
    }

    @SubscribeEvent
    public static void detectPlayers(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                || (player.tickCount & 3) != 0) return;
        ServerLevel level = player.level();
        var doors = DOORS.get(level);
        if (doors == null || doors.isEmpty()) return;
        BlockPos feet = player.blockPosition();
        AABB body = player.getBoundingBox();
        Set<BlockPos> opened = null;
        for (int x = (feet.getX() - 3) >> 4; x <= (feet.getX() + 3) >> 4; x++) {
            for (int z = (feet.getZ() - 3) >> 4; z <= (feet.getZ() + 3) >> 4; z++) {
                var chunk = doors.get(ChunkPos.pack(x, z));
                if (chunk == null || level.getChunkSource().getChunkNow(x, z) == null) continue;
                for (var pos : chunk) {
                    if (Math.abs(pos.getX() - feet.getX()) > 3 || Math.abs(pos.getZ() - feet.getZ()) > 3
                            || pos.getY() < feet.getY() - 2 || pos.getY() > feet.getY() + 1
                            || opened != null && opened.contains(pos)) continue;
                    var state = level.getBlockState(pos);
                    if (state.getBlock() instanceof ResidentialAutoDoorBlock residential && anchor(state)) {
                        residential.detect(level, pos, state, body);
                    } else if (state.getBlock() instanceof AutoDoorBlock door && anchor(state)) {
                        boolean northSouth = state.getValue(FACING).getAxis() == Direction.Axis.Z;
                        if (!body.intersects(new AABB(pos).expandTowards(0, 1, 0)
                                .inflate(northSouth ? .2 : 1.75, .1, northSouth ? 1.75 : .2))) continue;
                        BlockPos partner = door.activate(level, pos, state);
                        if (partner != null) {
                            if (opened == null) opened = new HashSet<>();
                            opened.add(partner);
                        }
                    }
                }
            }
        }
    }

    static void register(ServerLevel level, BlockPos pos) {
        DOORS.computeIfAbsent(level, n -> new HashMap<>()).computeIfAbsent(ChunkPos.containing(pos).pack(), n -> new HashSet<>())
                .add(pos.immutable());
    }

    static void unregister(ServerLevel level, BlockPos pos) {
        var columns = DOORS.get(level);
        if (columns == null) return;
        long key = ChunkPos.containing(pos).pack();
        var doors = columns.get(key);
        if (doors != null && doors.remove(pos) && doors.isEmpty()) columns.remove(key);
    }

    @SubscribeEvent
    public static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var cols = DOORS.get(level);
        if (cols != null) cols.remove(event.getChunk().getPos().pack());
    }

    private BlockPos activate(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isComplete(level, state, pos)) return null;
        state = refreshPair(level, pos, state);
        BlockPos partner = partnerPos(state, pos);
        activateLeaf(level, pos, state);
        if (partner != null) {
            BlockState other = refreshPair(level, partner, level.getBlockState(partner));
            activateLeaf(level, partner, other);
        }
        return partner;
    }

    private BlockState refreshPair(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState updated = withPair(state, level, pos);
        Pair pair = updated.getValue(PAIR);
        if (state != updated || level.getBlockState(pos.above()).getValue(PAIR) != pair) {
            setAll(level, state, pos, member -> member.setValue(PAIR, pair));
        }
        return updated;
    }

    private static BlockPos partnerPos(BlockState state, BlockPos pos) {
        Pair pair = state.getValue(PAIR);
        return pair == Pair.SINGLE ? null : pos.relative(state.getValue(FACING).getClockWise(), -pair.slide);
    }

    private void activateLeaf(ServerLevel level, BlockPos pos, BlockState state) {
        var chunk = level.getChunkAt(pos);
        if (!(chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE) instanceof AutoDoorBlockEntity door)) return;
        door.holdOpen(level.getGameTime());
        if (!state.getValue(OPEN) || (state.getValue(MOVING) && !door.opening())) {
            begin(level, pos, state, door, true);
        }
    }

    private void begin(ServerLevel level, BlockPos pos, BlockState state, AutoDoorBlockEntity door, boolean open) {
        door.start(level.getGameTime(), state.getValue(MOVING), open);
        setAll(level, state, pos, member -> member.setValue(MOVING, true).setValue(OPEN, true));
        BlockState updated = level.getBlockState(pos);
        level.sendBlockUpdated(pos, updated, updated, UPDATE_CLIENTS);
        level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.BLOCKS, .45f, 1.2f);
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
        if (hold > 0) {
            level.scheduleTick(pos, this, hold);
        } else if (occupied(level, pos, state)) {
            level.scheduleTick(pos, this, 4);
        } else {
            begin(level, pos, level.getBlockState(pos), door, false);
        }
    }

    private static boolean occupied(ServerLevel level, BlockPos pos, BlockState state) {
        AABB portal = new AABB(pos).expandTowards(0, 1, 0);
        BlockPos partner = partnerPos(state, pos);
        if (partner != null) portal = portal.minmax(new AABB(partner).expandTowards(0, 1, 0));
        return !level.getEntitiesOfClass(LivingEntity.class, portal, entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }
}
