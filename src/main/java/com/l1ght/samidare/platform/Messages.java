package com.l1ght.samidare.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class Messages {
    public record Context(Player player) {}
    private static final Map<Message.Type<?>,StreamCodec<FriendlyByteBuf,?>> CODECS = new HashMap<>();
    public static boolean client() { return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT; }

    public <T extends Message> void playToServer(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        CODECS.put(id, codec);
        ServerPlayNetworking.registerGlobalReceiver(id.id(), (server, player, connection, buf, response) -> {
            T data = codec.decode(buf);
            server.execute(() -> { if (!player.hasDisconnected()) handler.accept(data, new Context(player)); });
        });
    }
    public <T extends Message> void playToClient(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        CODECS.put(id, codec);
        if (client()) Client.receive(id, codec, handler);
    }
    @SuppressWarnings("unchecked")
    private static <T extends Message> FriendlyByteBuf encode(T message) {
        var buf = PacketByteBufs.create();
        ((StreamCodec<FriendlyByteBuf,T>) CODECS.get(message.type())).encode(buf, message);
        return buf;
    }
    public static void sendToPlayer(ServerPlayer player, Message message) { ServerPlayNetworking.send(player, message.type().id(), encode(message)); }
    public static void sendToServer(Message message) { Client.send(message); }

    private static final class Client {
        static <T extends Message> void receive(Message.Type<T> id, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
            ClientPlayNetworking.registerGlobalReceiver(id.id(), (client, connection, buf, response) -> {
                T data = codec.decode(buf);
                client.execute(() -> { if (client.getConnection() == connection) handler.accept(data, new Context(client.player)); });
            });
        }
        static void send(Message message) { ClientPlayNetworking.send(message.type().id(), encode(message)); }
    }
}
