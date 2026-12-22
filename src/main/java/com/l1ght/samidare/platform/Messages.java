package com.l1ght.samidare.platform;

import java.util.function.BiConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class Messages {
    public record Context(Player player) {}
    public static boolean client() { return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT; }

    public <T extends CustomPacketPayload> void playToServer(CustomPacketPayload.Type<T> id, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        PayloadTypeRegistry.serverboundPlay().register(id, codec);
        ServerPlayNetworking.registerGlobalReceiver(id, (data, ctx) -> handler.accept(data, new Context(ctx.player())));
    }
    public <T extends CustomPacketPayload> void playToClient(CustomPacketPayload.Type<T> id, StreamCodec<FriendlyByteBuf,T> codec, BiConsumer<T,Context> handler) {
        PayloadTypeRegistry.clientboundPlay().register(id, codec);
        if (client()) Client.receive(id, handler);
    }
    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload message) { ServerPlayNetworking.send(player, message); }
    public static void sendToServer(CustomPacketPayload message) { Client.send(message); }

    private static final class Client {
        static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> id, BiConsumer<T,Context> handler) {
            ClientPlayNetworking.registerGlobalReceiver(id, (data, ctx) -> handler.accept(data, new Context(ctx.player())));
        }
        static void send(CustomPacketPayload message) { ClientPlayNetworking.send(message); }
    }
}
