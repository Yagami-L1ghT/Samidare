package com.l1ght.samidare.board;

import com.l1ght.samidare.Samidare;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class SignTextPackets {
    public static final int LIMIT = BoardStyle.PRINT_LIMIT;

    public record Edit(BlockPos pos, String text, int color, boolean glowing, float size, BoardStyle style) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "sign_text_edit"));
        public static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.text, LIMIT).writeInt(value.color).writeBoolean(value.glowing).writeFloat(value.size).writeInt(value.style.bits()),
                buf -> new Edit(buf.readBlockPos(), buf.readUtf(LIMIT), buf.readInt(), buf.readBoolean(), buf.readFloat(), new BoardStyle(buf.readInt())));
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Open(BlockPos pos, String text, int color, boolean glowing, float size, BoardStyle style) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "sign_text_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.text, LIMIT).writeInt(value.color).writeBoolean(value.glowing).writeFloat(value.size).writeInt(value.style.bits()),
                buf -> new Open(buf.readBlockPos(), buf.readUtf(LIMIT), buf.readInt(), buf.readBoolean(), buf.readFloat(), new BoardStyle(buf.readInt())));
        @Override public Type<Open> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, payload);
        });
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) SignTextClient.open(payload);
        });
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        WritableSignBlockEntity sign = target(player, pos);
        if (sign == null) return;
        String text = sign.text;
        if (sign.getBlockState().getBlock() instanceof WritableSignBlock block && block.isTofu()) {
            if (text.isEmpty()) text = WritableSignBlock.HOUSE_PRINT;
            else if (!text.contains("\n") && text.length() + WritableSignBlock.HOUSE_CAPTION.length() + 1 <= LIMIT)
                text = WritableSignBlock.HOUSE_CAPTION + "\n" + text;
        }
        PacketDistributor.sendToPlayer(player, new Open(pos, text, sign.color, sign.glowing, sign.size, sign.style));
    }

    static String clip(String text) {
        return BoardStyle.clean(text, LIMIT, true);
    }

    private static final java.util.Map<java.util.UUID, Long> LAST_EDIT = new java.util.concurrent.ConcurrentHashMap<>();

    private static void apply(ServerPlayer player, Edit payload) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST_EDIT.put(player.getUUID(), now);
        if (last != null && now - last >= 0 && now - last < 10) return;
        WritableSignBlockEntity sign = target(player, payload.pos);
        if (sign == null) return;
        String text = payload.text;
        if (!BoardStyle.validText(text, LIMIT) || !BoardStyle.validSize(payload.size) || !payload.style.valid()
                || sign.getBlockState().getBlock() instanceof MenuNorenBlock curtain
                && (!MenuNorenBlock.valid(text) || payload.color != curtain.ink || payload.glowing
                || payload.size != 1 || !payload.style.equals(BoardStyle.DEFAULT.typeface(payload.style.typeface())))
                || Arrays.stream(Board.PALETTE).noneMatch(color -> color == payload.color)) {
            player.displayClientMessage(Component.translatable("samidare.board.invalid"), true);
            return;
        }
        var level = player.serverLevel();
        var state = sign.getBlockState();
        var block = (WritableSignBlock) state.getBlock();
        var root = sign.getBlockPos();
        var along = block.forward(state);
        int length = block.length(level, root, state);
        for (int i = 0; i < length; i++) {
            if (!level.mayInteract(player, root.relative(along, i))) return;
        }
        // An unprinted module must remain compatible with an existing custom run.
        if (block.isTofu() && (WritableSignBlock.HOUSE_PRINT.equals(text) || WritableSignBlock.HOUSE_NAME.equals(text)) && payload.style.equals(BoardStyle.DEFAULT)
                && payload.color == block.ink && !payload.glowing && payload.size == .8f) text = "";
        sign.text = text;
        sign.color = payload.color;
        sign.glowing = payload.glowing;
        sign.size = payload.size;
        sign.style = payload.style;
        sign.update();
        if (block.run != WritableSignBlock.Run.NONE) block.applyContent(level, root, state, length, sign);
    }

    private static WritableSignBlockEntity target(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.mayBuild() || player.isSpectator() || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 64) return null;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WritableSignBlock block)) return null;
        BlockPos anchor = block.anchor(level, pos, state);
        if (!level.mayInteract(player, anchor)) return null;
        return level.getBlockEntity(anchor) instanceof WritableSignBlockEntity sign ? sign : null;
    }

    private SignTextPackets() {}
}
