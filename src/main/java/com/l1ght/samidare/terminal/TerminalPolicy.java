package com.l1ght.samidare.terminal;

import net.minecraft.network.FriendlyByteBuf;
import com.l1ght.samidare.platform.StreamCodec;
import com.l1ght.samidare.platform.Message;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.event.entity.player.PermissionsChangedEvent;
import com.l1ght.samidare.platform.Messages;

/** A client can only request a desired value. World, sender, permission and revision are server-owned. */
public final class TerminalPolicy {
    private TerminalPolicy() {}

    public record Request(long expectedRevision, boolean enabled) implements Message {
        static final Type<Request> TYPE = new Type<>(Terminals.id("exchange_request"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeLong(r.expectedRevision).writeBoolean(r.enabled), b -> new Request(b.readLong(), b.readBoolean()));
        public static Request query() { return new Request(-1, false); }
        @Override public Type<Request> type() { return TYPE; }
    }

    public record State(long revision, boolean enabled, boolean editable, boolean saveFailed) implements Message {
        static final Type<State> TYPE = new Type<>(Terminals.id("exchange_state"));
        static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.of(
                (b, s) -> b.writeLong(s.revision).writeBoolean(s.enabled).writeBoolean(s.editable).writeBoolean(s.saveFailed),
                b -> new State(b.readLong(), b.readBoolean(), b.readBoolean(), b.readBoolean()));
        @Override public Type<State> type() { return TYPE; }
    }

    public static void register(Messages event) {
        var r = event;
        r.playToClient(State.TYPE, State.class, State.CODEC, (state, ctx) -> {
            if (FMLEnvironment.dist.isClient()) com.l1ght.samidare.client.settings.SamidareConfigScreen.receive(state);
        });
        r.playToServer(Request.TYPE, Request.class, Request.CODEC, (request, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (request.expectedRevision < 0) {
                send(player, false);
                return;
            }
            var server = player.serverLevel().getServer();
            long before = TerminalSettings.revision(server);
            var result = TerminalSettings.change(player, request.expectedRevision, request.enabled);
            if (result == TerminalSettings.Result.OK && before != TerminalSettings.revision(server)) broadcast(server);
            else send(player, result == TerminalSettings.Result.SAVE_FAILED);
        });
    }

    public static void permissionChanged(PermissionsChangedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // The event fires before PlayerList changes, and another listener may cancel it.
        var server = player.serverLevel().getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) send(player, false);
        }));
    }

    static void broadcast(MinecraftServer server) {
        for (var player : server.getPlayerList().getPlayers()) send(player, false);
    }

    private static void send(ServerPlayer player, boolean failed) {
        var server = player.serverLevel().getServer();
        Messages.sendToPlayer(player, new State(TerminalSettings.revision(server), TerminalSettings.copperEnabled(server),
                TerminalSettings.canManage(player), failed));
    }
}
