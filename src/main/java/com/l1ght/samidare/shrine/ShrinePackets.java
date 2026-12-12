package com.l1ght.samidare.shrine;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.ShrineNoteScreen;
import com.l1ght.samidare.registry.ShrineContent;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ShrinePackets {
    public enum Mode { EDIT_WISH, READ_WISH, READ_FORTUNE }
    private static final UUID NO_TOKEN = new UUID(0, 0);
    private record Writing(UUID token, InteractionHand hand, ItemStack stack) {}
    private static final Map<ServerPlayer, Writing> WRITING = new WeakHashMap<>();

    public record Open(Mode mode, UUID token, String detail, String text) implements CustomPacketPayload {
        private static final Type<Open> TYPE = new Type<>(id("shrine_note_open"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> buf
                        .writeEnum(value.mode).writeUUID(value.token).writeUtf(value.detail, 64).writeUtf(value.text, ShrineItems.WISH_LIMIT),
                buf -> new Open(buf.readEnum(Mode.class), buf.readUUID(), buf.readUtf(64), buf.readUtf(ShrineItems.WISH_LIMIT)));
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Write(UUID token, String text) implements CustomPacketPayload {
        private static final Type<Write> TYPE = new Type<>(id("shrine_ema_write"));
        private static final StreamCodec<FriendlyByteBuf, Write> CODEC = StreamCodec.of(
                (buf, value) -> buf.writeUUID(value.token).writeUtf(value.text, ShrineItems.WISH_LIMIT),
                buf -> new Write(buf.readUUID(), buf.readUtf(ShrineItems.WISH_LIMIT)));
        @Override public Type<Write> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (value, context) -> {
            if (FMLEnvironment.dist.isClient()) ShrineNoteScreen.open(value);
        });
        registrar.playToServer(Write.TYPE, Write.CODEC, (value, context) -> {
            if (context.player() instanceof ServerPlayer player) write(player, value);
        });
    }

    public static void editHeld(ServerPlayer player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isSpectator() || !held.is(ShrineContent.EMA.get())) return;
        var wish = held.get(ShrineContent.WISH.get());
        UUID token = UUID.randomUUID();
        synchronized (WRITING) {
            WRITING.put(player, new Writing(token, hand, held));
        }
        PacketDistributor.sendToPlayer(player, new Open(Mode.EDIT_WISH, token, "", wish == null ? "" : wish.text()));
    }

    public static void readWish(ServerPlayer player, ShrineItems.Wish wish) {
        PacketDistributor.sendToPlayer(player, new Open(Mode.READ_WISH, NO_TOKEN, wish.author(), wish.text()));
    }

    public static void readFortune(ServerPlayer player, ShrineItems.Grade grade) {
        PacketDistributor.sendToPlayer(player, new Open(Mode.READ_FORTUNE, NO_TOKEN, grade.id(), ""));
    }

    private static void write(ServerPlayer player, Write payload) {
        Writing edit;
        synchronized (WRITING) {
            edit = WRITING.get(player);
            if (edit == null || !edit.token().equals(payload.token())) return;
            WRITING.remove(player);
        }
        ItemStack held = player.getItemInHand(edit.hand());
        if (player.isSpectator() || held != edit.stack() || !held.is(ShrineContent.EMA.get())) return;
        String text = payload.text().strip();
        if (text.isBlank() || text.chars().filter(c -> c == '\n').count() > 5
                || text.codePoints().anyMatch(c -> c == '§' || c != '\n' && (Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE))) {
            player.displayClientMessage(Component.translatable("message.samidare.ema.invalid"), true);
            return;
        }
        held.set(ShrineContent.WISH.get(), new ShrineItems.Wish(player.getUUID(), player.getGameProfile().getName(), text));
        player.getInventory().setChanged();
        player.displayClientMessage(Component.translatable("message.samidare.ema.written"), true);
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, path); }

    private ShrinePackets() {}
}
