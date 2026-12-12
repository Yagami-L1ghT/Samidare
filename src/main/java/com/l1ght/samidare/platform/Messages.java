package com.l1ght.samidare.platform;

import java.util.function.BiConsumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Messages {
    public record Context(Player player) {}
    private static final String VERSION = "015.1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("samidare", "main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private int index;

    private <T extends Message> void register(Class<T> type, StreamCodec<FriendlyByteBuf,T> codec,
            NetworkDirection direction, BiConsumer<T,Context> handler) {
        CHANNEL.messageBuilder(type, index++, direction)
                .encoder((payload, buffer) -> codec.encode(buffer, payload))
                .decoder(codec::decode)
                .consumerMainThread((data, ctx) -> handler.accept(data, new Context(ctx.get().getSender())))
                .add();
    }
    public <T extends Message> void playToClient(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        register(type, codec, NetworkDirection.PLAY_TO_CLIENT, handler);
    }
    public <T extends Message> void playToServer(Message.Type<T> id, Class<T> type, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        register(type, codec, NetworkDirection.PLAY_TO_SERVER, handler);
    }
    public static void sendToPlayer(ServerPlayer player, Message message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
    public static void sendToServer(Message message) { CHANNEL.sendToServer(message); }
}
