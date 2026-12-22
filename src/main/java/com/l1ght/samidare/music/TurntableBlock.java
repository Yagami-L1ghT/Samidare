package com.l1ght.samidare.music;

import com.l1ght.samidare.tabletop.Tabletop;
import com.l1ght.samidare.tabletop.SurfaceDevices;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class TurntableBlock extends FacingBlock implements EntityBlock, com.l1ght.samidare.port.Removal {
    private static Consumer<Deck> observe = deck -> {};
    public static double localX(Direction facing, Vec3 local) {
        return switch (facing) {
            case NORTH -> 1 - local.x;
            case EAST -> 1 - local.z;
            case WEST -> local.z;
            default -> local.x;
        };
    }

    public static double localZ(Direction facing, Vec3 local) {
        return switch (facing) {
            case NORTH -> 1 - local.z;
            case EAST -> local.x;
            case WEST -> 1 - local.x;
            default -> local.z;
        };
    }

    public static boolean cueZone(Direction facing, Vec3 local) {
        return local.y >= 3.4 / 16 && localX(facing, local) >= 11.5 / 16 && localZ(facing, local) <= 10.7 / 16;
    }

    /** Turntable artwork has its control edge on SOUTH; FacingBlock's boxes normally start at NORTH. */
    public static int modelRotation(Direction facing) { return Shape.rotY(facing.getOpposite()); }

    public static void observeClient(Consumer<Deck> callback) { observe = callback; }

    public TurntableBlock(Properties props) {
        super(props.dynamicShape(), Shape.b(.5, .5, .5, 15.5, 3.5, 15.5), Shape.b(1.5, 0, 1.5, 14.5, .5, 14.5),
                Shape.b(1.7, 3.5, 3.75, 11.3, 5.485, 13.25), Shape.b(12.5, 3.5, 2, 14.75, 7, 10.75));
    }

    @Override
    protected MapCodec<TurntableBlock> codec() { return simpleCodec(TurntableBlock::new); }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shape.of(boxes, state.getValue(FACING).getOpposite(), 0, 0);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation turn) { return state.setValue(FACING, turn.rotate(state.getValue(FACING))); }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) { return rotate(state, mirror.getRotation(state.getValue(FACING))); }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var below = pos.below();
        if (Tabletop.isTable(level.getBlockState(below))) return SurfaceDevices.height(state,level.getBlockState(below)) > 0;
        var surface = level.getBlockState(below).getCollisionShape(level, below);
        for (double x : new double[] {.15625, .84375}) {
            for (double z : new double[] {.15625, .84375}) {
                boolean held = false;
                for (var box : surface.toAabbs()) {
                    if (box.maxY == 1 && x >= box.minX && x <= box.maxX && z >= box.minZ && z <= box.maxZ) {
                        held = true;
                        break;
                    }
                }
                if (!held) return false;
            }
        }
        return true;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = super.getStateForPlacement(ctx);
        return canSurvive(state, ctx.getLevel(), ctx.getClickedPos()) ? state : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighbor, BlockState other, net.minecraft.util.RandomSource random) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, neighbor, other, random);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Deck(pos, state); }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(pos) instanceof Deck deck) || !deck.disc.isEmpty()) return InteractionResult.PASS;
        var track = MusicTrack.from(level, stack);
        if (track.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            deck.disc = stack.copyWithCount(1);
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            deck.clearClock();
            deck.changed();
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof Deck deck) || deck.disc.isEmpty()) {
            return InteractionResult.PASS;
        }
        boolean cue = player.isSecondaryUseActive() || cueZone(state.getValue(FACING), hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)).subtract(0,SurfaceDevices.offset(state,level,pos),0));
        if (!level.isClientSide()) {
            if (cue) {
                if (!deck.cue()) player.sendOverlayMessage(Component.translatable("samidare.music.unavailable"));
            } else {
                if (deck.lowered) {
                    if (MusicTrack.from(level, deck.disc).filter(MusicTrack::online).isEmpty()) {
                        player.sendOverlayMessage(Component.translatable("samidare.music.lift_first"));
                    }
                    return InteractionResult.CONSUME;
                }
                var disc = deck.take();
                if (!player.addItem(disc)) player.drop(disc, false);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Deck deck) deck.finishOrSchedule();
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof Deck deck && !deck.disc.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), deck.disc);
        }
    }

    public static void appendDeckTips(ItemStack stack, Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
        for (int n = 1; n <= 3; ++n) lines.accept(Component.translatable("samidare.music.deck.tip." + n).withStyle(ChatFormatting.GRAY));
    }

    public static final class Deck extends BlockEntity {
        private ItemStack disc = ItemStack.EMPTY;
        private boolean lowered;
        private long downSince;
        private int checkpoint;
        private int duration;
        private int revision;
        private int discRevision;

        public Deck(BlockPos pos, BlockState state) { super(MusicPlayers.deckType.get(), pos, state); }
        public ItemStack disc() { return disc; }
        public boolean lowered() { return lowered; }
        public int revision() { return revision; }
        public int discRevision() { return discRevision; }
        public int duration() { return duration; }

        public int elapsed() {
            long time = level != null && lowered ? Math.max(0, level.getGameTime() - downSince) : 0;
            return (int) Math.min(duration, checkpoint + time);
        }

        private void clearClock() {
            lowered = false;
            downSince = 0;
            checkpoint = 0;
            duration = 0;
            revision++;
            discRevision++;
        }

        private ItemStack take() {
            var prev = disc;
            disc = ItemStack.EMPTY;
            clearClock();
            changed();
            return prev;
        }

        private boolean cue() {
            if (level == null || disc.isEmpty()) return false;
            if (lowered) {
                checkpoint = elapsed();
                lowered = false;
            } else {
                var track = MusicTrack.from(level, disc);
                if (track.isEmpty()) return false;
                duration = track.get().length();
                if (checkpoint >= duration) {
                    checkpoint = 0;
                    revision++;
                }
                downSince = level.getGameTime();
                lowered = true;
                level.scheduleTick(worldPosition, getBlockState().getBlock(), Math.max(1, duration - checkpoint));
            }
            changed();
            return true;
        }

        private void finishOrSchedule() {
            if (level == null || !lowered) return;
            int left = duration - elapsed();
            if (left <= 0) {
                lowered = false;
                checkpoint = duration;
                changed();
            } else {
                level.scheduleTick(worldPosition, getBlockState().getBlock(), left);
            }
        }

        private void changed() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level != null && level.isClientSide()) observe.accept(this);
            else if (level != null && lowered) level.scheduleTick(worldPosition, getBlockState().getBlock(), Math.max(1, duration - elapsed()));
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null && level.isClientSide()) observe.accept(this);
        }

        @Override
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            if (!disc.isEmpty()) storage261.store("Disc", ItemStack.CODEC, disc);
            tag.putBoolean("NeedleDown", lowered);
            tag.putLong("DownSince", downSince);
            tag.putInt("Checkpoint", checkpoint);
            tag.putInt("Length", duration);
            tag.putInt("Revision", revision);
            tag.putInt("DiscRevision", discRevision);
        storage261.store(tag);
    }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        var registries = storage261.lookup();
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            disc = tag.read("Disc", ItemStack.CODEC, registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE)).orElse(ItemStack.EMPTY);
            if (!disc.isEmpty()) disc.setCount(1);
            duration = Math.clamp(tag.getIntOr("Length", 0), 0, MusicTrack.MAX_TRACK_TICKS);
            lowered = !disc.isEmpty() && duration > 0 && tag.getBooleanOr("NeedleDown", false);
            downSince = Math.max(0, tag.getLongOr("DownSince", 0L));
            checkpoint = Math.clamp(tag.getIntOr("Checkpoint", 0), 0, duration);
            revision = tag.getIntOr("Revision", 0);
            discRevision = tag.getIntOr("DiscRevision", 0);
            if (level != null && level.isClientSide()) observe.accept(this);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    }
}
