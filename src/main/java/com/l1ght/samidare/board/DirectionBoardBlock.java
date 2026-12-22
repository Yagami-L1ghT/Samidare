package com.l1ght.samidare.board;

import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.urban.StreetBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

public final class DirectionBoardBlock extends MultiBlock implements EntityBlock {
    public static final double FACE_DEPTH = 12;
    private static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);

    public DirectionBoardBlock(Properties properties, int width, int height) {
        super(properties, width, height, new Property<?>[]{MOUNT},
                Shape.b(16.5 - width * 16, .5, FACE_DEPTH, 15.5, height * 16 - .5, 14));
        registerDefaultState(defaultBlockState().setValue(MOUNT, Mount.WALL));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = context.getClickedFace();
        if (!front.getAxis().isHorizontal()) return null;
        BlockPos backing = context.getClickedPos().relative(front.getOpposite());
        return defaultBlockState().setValue(FACING, front)
                .setValue(MOUNT, mount(context.getLevel().getBlockState(backing), front));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, BlockState state) {
        Direction front = state.getValue(FACING);
        BlockPos backing = anchor.relative(front.getOpposite());
        return supports(level, backing, state) && supports(level, backing.relative(west(front), w - 1), state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (rowOf(state) != 0 || colOf(state) > 0 && colOf(state) < w - 1) return true;
        BlockPos backing = pos.relative(state.getValue(FACING).getOpposite());
        return !level.hasChunkAt(backing) || supports(level, backing, state);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return side == state.getValue(FACING).getOpposite() && level.hasChunkAt(neighborPos)
                && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    private static boolean supports(LevelReader level, BlockPos backing, BlockState state) {
        Direction front = state.getValue(FACING);
        return StreetBlock.supportsDirectionBoard(level, backing, front)
                && mount(level.getBlockState(backing), front) == state.getValue(MOUNT);
    }

    private static Mount mount(BlockState backing, Direction front) {
        return switch (StreetBlock.directionBoardBracket(backing, front)) {
            case "gantry_front" -> Mount.GANTRY_FRONT;
            case "gantry_back" -> Mount.GANTRY_BACK;
            case "signal_arm" -> Mount.SIGNAL_ARM;
            default -> Mount.WALL;
        };
    }

    public void refreshAssembly(Level level, BlockPos pos, BlockState state) {
        BlockPos anchor = anchorPos(state, pos);
        for (BlockPos cell : cells(state, anchor)) {
            if (level.hasChunkAt(cell) && !memberMatches(level.getBlockState(cell), state, cell, anchor)) {
                level.removeBlock(pos, false);
                return;
            }
        }
        if (!canSurvive(state, level, pos)) level.destroyBlock(pos, true);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return anchor(state) ? new Entity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) DirectionBoardPackets.open(server, pos);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private enum Mount implements StringRepresentable {
        WALL("wall"), GANTRY_FRONT("gantry_front"), GANTRY_BACK("gantry_back"), SIGNAL_ARM("signal_arm");

        private final String name;

        Mount(String name) { this.name = name; }

        @Override public String getSerializedName() { return name; }
    }

    public enum Arrow {
        NONE("none", ""), FORWARD("forward", "↑"), FORWARD_RIGHT("forward_right", "↗"),
        RIGHT("right", "→"), BACK_RIGHT("back_right", "↘"), BACK("back", "↓"),
        BACK_LEFT("back_left", "↙"), LEFT("left", "←"), FORWARD_LEFT("forward_left", "↖");

        public final String id;
        public final String symbol;

        Arrow(String id, String symbol) {
            this.id = id;
            this.symbol = symbol;
        }
    }

    public boolean supportsSecondLine() { return h >= 2; }

    public record Text(String primary, String secondary, String english, Arrow arrow, float size, BoardStyle style) {
        public Text(String primary, String secondary, String english, Arrow arrow) {
            this(primary, secondary, english, arrow, 1f, BoardStyle.DEFAULT);
        }
        public static final int PRIMARY_LIMIT = 96;
        public static final int ENGLISH_LIMIT = 128;
        static final Text EMPTY = new Text("", "", "", Arrow.NONE);
    }

    public static final class Entity extends BlockEntity {
        private Text text = Text.EMPTY;
        private UUID revision = UUID.randomUUID();

        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.DIRECTION_BOARD_BE.get(), pos, state);
        }

        public Text text() { return text; }
        UUID revision() { return revision; }

        void setText(Text text) {
            this.text = text;
            revision = UUID.randomUUID();
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            tag.putString("primary", text.primary());
            if (!text.secondary().isEmpty()) tag.putString("secondary", text.secondary());
            tag.putString("english", text.english());
            tag.putString("arrow", text.arrow().id);
            if (text.size() != 1f) tag.putFloat("size", text.size());
            text.style().save(tag);
        storage261.store(tag);
    }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            String arrowId = tag.getStringOr("arrow", "");
            Arrow arrow = Arrow.NONE;
            for (Arrow candidate : Arrow.values()) {
                if (candidate.id.equals(arrowId)) {
                    arrow = candidate;
                    break;
                }
            }
            String secondary = getBlockState().getBlock() instanceof DirectionBoardBlock board && board.supportsSecondLine()
                    ? DirectionBoardPackets.clean(tag.getStringOr("secondary", ""), Text.PRIMARY_LIMIT) : "";
            text = new Text(DirectionBoardPackets.clean(tag.getStringOr("primary", ""), Text.PRIMARY_LIMIT), secondary,
                    DirectionBoardPackets.clean(tag.getStringOr("english", ""), Text.ENGLISH_LIMIT), arrow,
                    BoardStyle.size(tag, 1f), BoardStyle.load(tag));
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
