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
    public static final int LIMIT = 128;

    public record Edit(BlockPos pos, String text, int color, boolean glowing, float size) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "sign_text_edit"));
        public static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.text, LIMIT).writeInt(value.color).writeBoolean(value.glowing).writeFloat(value.size),
                buf -> new Edit(buf.readBlockPos(), buf.readUtf(LIMIT), buf.readInt(), buf.readBoolean(), buf.readFloat()));
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Open(BlockPos pos, String text, int color, boolean glowing, float size) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "sign_text_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.text, LIMIT).writeInt(value.color).writeBoolean(value.glowing).writeFloat(value.size),
                buf -> new Open(buf.readBlockPos(), buf.readUtf(LIMIT), buf.readInt(), buf.readBoolean(), buf.readFloat()));
        @Override public Type<Open> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, payload);
        });
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) SignTextClient.open(payload);
        });
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        WritableSignBlockEntity sign = target(player, pos);
        if (sign != null) PacketDistributor.sendToPlayer(player, new Open(sign.getBlockPos(), sign.text, sign.color, sign.glowing, sign.size));
    }

    static String clip(String text) {
        if (text.length() <= LIMIT) return text;
        return text.substring(0, Character.isHighSurrogate(text.charAt(LIMIT - 1)) ? LIMIT - 1 : LIMIT);
    }

    private static final java.util.Map<java.util.UUID, Long> LAST_EDIT = new java.util.concurrent.ConcurrentHashMap<>();

    private static void apply(ServerPlayer player, Edit payload) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST_EDIT.put(player.getUUID(), now);
        if (last != null && now - last >= 0 && now - last < 10) return;
        WritableSignBlockEntity sign = target(player, payload.pos);
        if (sign == null) return;
        String text = payload.text;
        if (text.codePoints().anyMatch(code -> code == '§' || Character.getType(code) == Character.FORMAT
                || Character.isISOControl(code) && code != '\n') || text.chars().filter(c -> c == '\n').count() > 7
                || !Float.isFinite(payload.size) || payload.size < .3f || payload.size > 1f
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
        sign.text = text;
        sign.color = payload.color;
        sign.glowing = payload.glowing;
        sign.size = payload.size;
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
