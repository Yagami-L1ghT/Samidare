package com.l1ght.samidare.platform;

import java.util.function.BiConsumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.IPayloadRegistrar;

public final class Messages {
    public record Context(Player player) {}
    private final IPayloadRegistrar bus;
    private static final Map<Message.Type<?>,StreamCodec<FriendlyByteBuf,?>> CODECS = new HashMap<>();

    public Messages(IPayloadRegistrar bus) { this.bus = bus; }
    private record Wire<T extends Message>(T data) implements CustomPacketPayload {
        @Override public ResourceLocation id() { return data.type().id(); }
        @Override @SuppressWarnings("unchecked") public void write(FriendlyByteBuf buf) {
            ((StreamCodec<FriendlyByteBuf,T>) CODECS.get(data.type())).encode(buf, data);
        }
    }
    public <T extends Message> void playToClient(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        CODECS.put(id, codec);
        bus.<Wire<T>>play(id.id(), buf -> new Wire<>(codec.decode(buf)), routes -> routes.client((packet, ctx) ->
                ctx.workHandler().execute(() -> handler.accept(packet.data(), new Context(ctx.player().orElse(null))))));
    }
    public <T extends Message> void playToServer(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        CODECS.put(id, codec);
        bus.<Wire<T>>play(id.id(), buf -> new Wire<>(codec.decode(buf)), routes -> routes.server((packet, ctx) ->
                ctx.workHandler().execute(() -> handler.accept(packet.data(), new Context(ctx.player().orElse(null))))));
    }
    public static void sendToPlayer(ServerPlayer player, Message message) {
        PacketDistributor.PLAYER.with(player).send(new Wire<>(message));
    }
    public static void sendToServer(Message message) { PacketDistributor.SERVER.noArg().send(new Wire<>(message)); }
}
