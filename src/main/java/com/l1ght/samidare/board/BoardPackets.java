package com.l1ght.samidare.board;

import com.l1ght.samidare.Samidare;
import java.util.Arrays;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.fml.loading.FMLEnvironment;

public final class BoardPackets {
    public record Edit(BlockPos pos, String text, int color, boolean bg, boolean glowing, float size, BoardStyle style,
                       long revision, boolean replaceInk, byte[] ink) implements CustomPacketPayload {
        private static final byte[] NONE = new byte[0];
        public Edit(BlockPos pos, String text, int color, boolean bg, boolean glowing, float size, BoardStyle style) {
            this(pos, text, color, bg, glowing, size, style, 0, false, NONE);
        }
        public static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "board_edit"));
        public static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((buf, value) -> {
            buf.writeBlockPos(value.pos).writeUtf(value.text, BoardStyle.BOARD_LIMIT).writeInt(value.color).writeBoolean(value.bg)
                    .writeBoolean(value.glowing).writeFloat(value.size).writeInt(value.style.bits()).writeLong(value.revision).writeBoolean(value.replaceInk);
            if (value.replaceInk) buf.writeByteArray(value.ink);
        }, buf -> readEdit(buf));
        private static Edit readEdit(FriendlyByteBuf buf) {
            var pos = buf.readBlockPos();
            String text = buf.readUtf(BoardStyle.BOARD_LIMIT);
            int color = buf.readInt();
            boolean bg = buf.readBoolean(), glowing = buf.readBoolean();
            float size = buf.readFloat();
            var style = new BoardStyle(buf.readInt());
            long stamp = buf.readLong();
            boolean replace = buf.readBoolean();
            return new Edit(pos, text, color, bg, glowing, size, style, stamp, replace, replace ? buf.readByteArray(BoardDrawing.MAX_BYTES) : NONE);
        }
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Open(BlockPos pos, Board.Kind kind, int w, int h, String text, int color, boolean bg, boolean glowing, float size, BoardStyle style,
                       long revision, byte[] ink) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "board_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> {
            buf.writeBlockPos(value.pos).writeEnum(value.kind).writeVarInt(value.w).writeVarInt(value.h)
                    .writeUtf(value.text, BoardStyle.BOARD_LIMIT).writeInt(value.color).writeBoolean(value.bg).writeBoolean(value.glowing).writeFloat(value.size).writeInt(value.style.bits()).writeLong(value.revision).writeByteArray(value.ink);
        }, buf -> new Open(buf.readBlockPos(), buf.readEnum(Board.Kind.class), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(BoardStyle.BOARD_LIMIT), buf.readInt(), buf.readBoolean(), buf.readBoolean(), buf.readFloat(), new BoardStyle(buf.readInt()), buf.readLong(), buf.readByteArray(BoardDrawing.MAX_BYTES)));
        @Override public Type<Open> type() { return TYPE; }
    }

    private record Target(Board.Kind kind, Board.Rect rect, BoardBlockEntity entity) {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("4");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, payload);
        });
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) BoardClient.open(payload);
        });
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        Target target = target(player, pos);
        if (target == null) return;
        String error = Board.validate(target.kind, target.rect, "");
        if (error != null) {
            tell(player, error);
            return;
        }
        BoardBlockEntity entity = target.entity;
        String text = entity.text;
        if (target.kind == Board.Kind.STATION) {
            text = String.join("\n", StationNames.fields(text, entity.getBlockState().getValue(ClassroomBoardBlock.EDITED)));
        }
        var surface = BoardDrawing.surface(entity, target.rect);
        if (surface != null && surface.revision == 0) return;
        PacketDistributor.sendToPlayer(player, new Open(pos, target.kind, target.rect.w(), target.rect.h(),
                clip(text), entity.color, entity.bg, entity.glowing, entity.size, entity.style,
                surface == null ? 0 : surface.revision, surface == null ? new byte[0] : surface.read().bytes()));
    }

    static String clip(String text) {
        return BoardStyle.clean(text, BoardStyle.BOARD_LIMIT, true);
    }

    private static final java.util.Map<java.util.UUID, Long> LAST_EDIT = new java.util.concurrent.ConcurrentHashMap<>();

    private static void apply(ServerPlayer player, Edit payload) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST_EDIT.put(player.getUUID(), now);
        if (last != null && now - last >= 0 && now - last < 10) return;
        Target target = target(player, payload.pos);
        if (target == null) return;
        String text = payload.text;
        if (!BoardStyle.validText(text, BoardStyle.BOARD_LIMIT) || !BoardStyle.validSize(payload.size)
                || !payload.style.valid() || target.kind == Board.Kind.SIGN && payload.style.flatOnly()
                || target.kind == Board.Kind.STATION && (payload.size < .3f || !payload.style.equals(BoardStyle.DEFAULT))
                || target.kind == Board.Kind.SIGN && Arrays.stream(Board.PALETTE).noneMatch(color -> color == payload.color)) {
            tell(player, "samidare.board.invalid");
            return;
        }
        String error = Board.validate(target.kind, target.rect, text);
        if (error != null) {
            tell(player, error);
            return;
        }
        BoardBlockEntity entity = target.entity;
        var surface = BoardDrawing.surface(entity, target.rect);
        if (surface == null ? payload.replaceInk || payload.revision != 0
                : surface.revision == 0 || surface.revision != payload.revision) {
            tell(player, "screen.samidare.layout.changed");
            return;
        }
        if (payload.replaceInk) {
            var image = BoardDrawing.decode(payload.ink, surface.grid.width(), surface.grid.height());
            if (image == null) {
                tell(player, "samidare.board.invalid");
                return;
            }
            surface.write(image);
        }
        entity.text = text;
        entity.color = target.kind == Board.Kind.SIGN ? payload.color : target.kind.ink;
        entity.bg = target.kind == Board.Kind.SIGN && payload.bg;
        entity.glowing = target.kind == Board.Kind.SIGN && payload.glowing;
        entity.size = payload.size;
        entity.style = payload.style;
        entity.w = target.rect.w();
        entity.h = target.rect.h();
        if (entity.getBlockState().getBlock() instanceof BoardBlock) {
            Board.syncArtwork(player.serverLevel(), target.rect, entity);
        }
        if (target.kind == Board.Kind.SIGN) Board.syncSign(player.serverLevel(), target.rect, entity);
        if (entity.getBlockState().getBlock() instanceof ClassroomBoardBlock classroom) {
            classroom.setAll(player.serverLevel(), entity.getBlockState(), entity.getBlockPos(),
                    member -> member.setValue(ClassroomBoardBlock.EDITED, true));
        }
        if (entity.getBlockState().getBlock() instanceof StationSignBlock station) {
            station.setAll(player.serverLevel(), entity.getBlockState(), entity.getBlockPos(),
                    member -> member.setValue(ClassroomBoardBlock.EDITED, !text.isBlank()));
        }
        entity.update();
    }

    private static Target target(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.mayBuild() || player.isSpectator() || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 64) return null;
        var state = level.getBlockState(pos);
        Board.Kind kind;
        Board.Rect rect;
        if (state.getBlock() instanceof StationSignBlock station) {
            kind = Board.Kind.STATION;
            BlockPos anchor = station.anchorPos(state, pos);
            if (!station.isComplete(level, state, anchor)) return null;
            rect = new Board.Rect(anchor, 2, 2, true, Set.copyOf(station.cells(state, anchor)));
        } else if (state.getBlock() instanceof ClassroomBoardBlock classroom) {
            kind = Board.Kind.BLACK;
            BlockPos anchor = classroom.anchorPos(state, pos);
            if (!classroom.isComplete(level, state, anchor)) {
                tell(player, "samidare.board.not_rect");
                return null;
            }
            rect = new Board.Rect(anchor, 3, 2, true,
                    Set.copyOf(classroom.cells(state.getValue(ClassroomBoardBlock.FACING), anchor)));
        } else if (state.getBlock() instanceof StandingBoardBlock standing) {
            kind = standing.kind;
            BlockPos anchor = standing.anchorPos(state, pos);
            if (!standing.isComplete(level, state, anchor)) {
                tell(player, "samidare.board.not_rect");
                return null;
            }
            rect = new Board.Rect(anchor, 3, 2, true,
                    Set.copyOf(standing.cells(state.getValue(StandingBoardBlock.FACING), anchor)));
        } else if (state.getBlock() instanceof BoardBlock wall) {
            kind = wall.kind;
            rect = Board.find(level, pos, kind);
            if (!rect.full()) {
                tell(player, "samidare.board.not_rect");
                return null;
            }
        } else return null;
        if (rect.cells().stream().anyMatch(cell -> !level.mayInteract(player, cell))) return null;
        if (state.getBlock() instanceof BoardBlock) rect = Board.refresh(level, pos, kind);
        return level.getBlockEntity(rect.topLeft()) instanceof BoardBlockEntity board ? new Target(kind, rect, board) : null;
    }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    private BoardPackets() {}
}
