package com.l1ght.samidare.screen;

import com.l1ght.samidare.Samidare;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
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

public final class ScreenPackets {
    public static final int UP_CHUNK = 30000, DOWN_CHUNK = 512 * 1024;

    public record Open(BlockPos pos, String image, int precision, int fit, boolean lit, int width, int height, boolean complete) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "screen_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.image, 64).writeVarInt(value.precision).writeVarInt(value.fit).writeBoolean(value.lit)
                .writeVarInt(value.width).writeVarInt(value.height).writeBoolean(value.complete),
                buf -> new Open(buf.readBlockPos(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                        buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Apply(BlockPos pos, String image, int precision, int fit, boolean lit) implements CustomPacketPayload {
        public static final Type<Apply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "screen_apply"));
        public static final StreamCodec<FriendlyByteBuf, Apply> CODEC = StreamCodec.of((buf, value) -> buf.writeBlockPos(value.pos)
                .writeUtf(value.image, 64).writeVarInt(value.precision).writeVarInt(value.fit).writeBoolean(value.lit),
                buf -> new Apply(buf.readBlockPos(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        @Override public Type<Apply> type() { return TYPE; }
    }

    public record Chunk(String hash, int total, int index, byte[] data) implements CustomPacketPayload {
        public static final Type<Chunk> UP = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "screen_upload"));
        static StreamCodec<FriendlyByteBuf, Chunk> codec(int limit) {
            return StreamCodec.of((buf, value) -> buf.writeUtf(value.hash, 64).writeVarInt(value.total).writeVarInt(value.index).writeByteArray(value.data),
                    buf -> new Chunk(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(limit)));
        }
        @Override public Type<Chunk> type() { return UP; }
    }

    public record Down(Chunk chunk) implements CustomPacketPayload {
        public static final StreamCodec<FriendlyByteBuf, Down> CODEC = StreamCodec.of((buf, value) -> Chunk.codec(DOWN_CHUNK).encode(buf, value.chunk),
                buf -> new Down(Chunk.codec(DOWN_CHUNK).decode(buf)));
        @Override public Type<Down> type() { return DOWN_TYPE; }
    }

    public static final CustomPacketPayload.Type<Down> DOWN_TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "screen_download"));

    public record Request(String hash) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "screen_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((buf, value) -> buf.writeUtf(value.hash, 64),
                buf -> new Request(buf.readUtf(64)));
        @Override public Type<Request> type() { return TYPE; }
    }

    private static final class Upload {
        final String hash;
        final byte[] data;
        final boolean[] got;
        int left;

        Upload(String hash, int total) {
            this.hash = hash;
            data = new byte[total];
            got = new boolean[(total + UP_CHUNK - 1) / UP_CHUNK];
            left = got.length;
        }
    }

    private static final Map<UUID, Upload> UPLOADS = new ConcurrentHashMap<>();
    private static final Map<UUID, long[]> REQUESTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_UPLOAD = new ConcurrentHashMap<>();
    private record Save(String hash, CompletableFuture<Boolean> ready) {}
    private static final Map<UUID, Save> SAVES = new ConcurrentHashMap<>();
    private static final Map<UUID, Object> EDITS = new ConcurrentHashMap<>();
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(1, 2, 30, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(24), work -> {
                var thread = new Thread(work, "Samidare screen IO");
                thread.setDaemon(true);
                return thread;
            });

    static {
        IO.allowCoreThreadTimeOut(true);
    }

    private static <T> CompletableFuture<T> io(Supplier<T> operation, T fallback) {
        try {
            return CompletableFuture.supplyAsync(operation, IO).exceptionally(error -> fallback);
        } catch (RejectedExecutionException busy) {
            return CompletableFuture.completedFuture(fallback);
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) ScreenClient.open(payload);
        });
        registrar.playToClient(DOWN_TYPE, Down.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) ScreenClient.receive(payload.chunk);
        });
        registrar.playToServer(Chunk.UP, Chunk.codec(UP_CHUNK), (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) upload(player, payload);
        });
        registrar.playToServer(Apply.TYPE, Apply.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, payload);
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) request(player, payload.hash);
        });
    }

    public static void open(ServerPlayer player, BlockPos pos) {
        if (!allowed(player, pos)) return;
        var level = player.serverLevel();
        if (level.getBlockState(pos).getBlock() instanceof BillboardBlock board) {
            var anchor = board.anchorPos(level.getBlockState(pos), pos);
            if (!(level.getBlockEntity(anchor) instanceof ScreenBlockEntity screen)) return;
            PacketDistributor.sendToPlayer(player, new Open(pos, screen.image, screen.precision, screen.fit,
                    level.getBlockState(anchor).getValue(ScreenBlock.LIT), board.w, board.h, board.isComplete(level, level.getBlockState(anchor), anchor)));
            return;
        }
        var block = (ScreenBlock) level.getBlockState(pos).getBlock();
        var layout = block.layout(level, pos);
        var source = block.source(level, layout);
        if (source == null) return;
        PacketDistributor.sendToPlayer(player, new Open(pos, source.image, source.precision, source.fit,
                level.getBlockState(source.getBlockPos()).getValue(ScreenBlock.LIT), layout.width(), layout.height(), layout.complete()));
    }

    private static boolean allowed(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return player.mayBuild() && !player.isSpectator() && level.hasChunkAt(pos) && level.mayInteract(player, pos)
                && player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= 64 && (level.getBlockState(pos).getBlock() instanceof ScreenBlock || level.getBlockState(pos).getBlock() instanceof BillboardBlock);
    }

    private static void upload(ServerPlayer player, Chunk chunk) {
        UUID id = player.getUUID();
        if (chunk.index == 0) {
            long now = player.serverLevel().getGameTime();
            Long last = LAST_UPLOAD.get(id);
            if (last != null && now - last >= 0 && now - last < 100 || chunk.total <= 0 || chunk.total > ScreenImages.LIMIT
                    || !ScreenBlockEntity.validImage(chunk.hash) || chunk.hash.length() != 64 || !player.mayBuild()
                    || SAVES.containsKey(id) && !SAVES.get(id).ready().isDone()) {
                UPLOADS.remove(id);
                return;
            }
            LAST_UPLOAD.put(id, now);
            UPLOADS.put(id, new Upload(chunk.hash, chunk.total));
        }
        Upload upload = UPLOADS.get(id);
        if (upload == null || !upload.hash.equals(chunk.hash) || upload.data.length != chunk.total
                || chunk.index < 0 || chunk.index >= upload.got.length || upload.got[chunk.index]) return;
        int offset = chunk.index * UP_CHUNK;
        if (chunk.data.length != Math.min(UP_CHUNK, upload.data.length - offset)) {
            UPLOADS.remove(id);
            return;
        }
        System.arraycopy(chunk.data, 0, upload.data, offset, chunk.data.length);
        upload.got[chunk.index] = true;
        if (--upload.left > 0) return;
        UPLOADS.remove(id);
        var path = ScreenImages.file(player.server, upload.hash);
        var pending = io(() -> {
            if (!ScreenImages.hash(upload.data).equals(upload.hash) || !ScreenImages.valid(upload.data)) return false;
            try {
                ScreenImages.save(path, upload.data);
                return true;
            } catch (IOException exception) {
                com.mojang.logging.LogUtils.getLogger().warn("Could not save Samidare screen image {}", upload.hash, exception);
                return false;
            }
        }, false);
        SAVES.put(id, new Save(upload.hash, pending));
    }

    private static void apply(ServerPlayer player, Apply payload) {
        if (!allowed(player, payload.pos) || !ScreenBlockEntity.validImage(payload.image)
                || !ScreenBlockEntity.validPrecision(payload.precision) || payload.fit < 0 || payload.fit > 2) return;
        UUID id = player.getUUID();
        if (payload.image.isEmpty() || ScreenBlockEntity.preset(payload.image) >= 0) {
            EDITS.remove(id);
            applyReady(player, payload);
            return;
        }
        var level = player.serverLevel();
        var clicked = level.getBlockEntity(payload.pos);
        var token = new Object();
        EDITS.put(id, token);
        var save = SAVES.get(id);
        var path = ScreenImages.file(player.server, payload.image);
        var ready = save != null && save.hash().equals(payload.image) ? save.ready()
                : io(() -> Files.isRegularFile(path), false);
        ready.thenAccept(valid -> player.server.execute(() -> {
            if (!EDITS.remove(id, token) || player.server.getPlayerList().getPlayer(id) != player
                    || player.serverLevel() != level || !allowed(player, payload.pos)
                    || level.getBlockEntity(payload.pos) != clicked) return;
            if (valid) applyReady(player, payload);
            else player.displayClientMessage(Component.translatable("message.samidare.screen_bad_image"), true);
        }));
    }

    private static void applyReady(ServerPlayer player, Apply payload) {
        var level = player.serverLevel();
        if (level.getBlockState(payload.pos).getBlock() instanceof BillboardBlock board) {
            var state = level.getBlockState(payload.pos);
            var anchor = board.anchorPos(state, payload.pos);
            if (!(level.getBlockEntity(anchor) instanceof ScreenBlockEntity screen)) return;
            for (BlockPos cell : board.cells(state, anchor)) if (!level.mayInteract(player, cell)) return;
            screen.set(payload.image, payload.precision, payload.fit, 0, 0, 1, 1);
            board.setAll(level, state, payload.pos, member -> member.setValue(ScreenBlock.LIT, payload.lit));
            return;
        }
        var block = (ScreenBlock) level.getBlockState(payload.pos).getBlock();
        var layout = block.layout(level, payload.pos);
        if (layout.cells().size() > ScreenBlock.MAX_CELLS) return;
        for (BlockPos cell : layout.cells().keySet()) if (!level.mayInteract(player, cell)) return;
        block.apply(level, layout, payload.image, payload.precision, payload.fit, payload.lit);
    }

    private static void request(ServerPlayer player, String hash) {
        if (hash.length() != 64 || !ScreenBlockEntity.validImage(hash)) return;
        long now = player.serverLevel().getGameTime();
        long[] window = REQUESTS.computeIfAbsent(player.getUUID(), key -> new long[]{now, 0});
        if (now - window[0] > 200 || now < window[0]) {
            window[0] = now;
            window[1] = 0;
        }
        if (++window[1] > 16) return;
        var path = ScreenImages.file(player.server, hash);
        io(() -> ScreenImages.load(path), null).thenAccept(data -> {
            if (data != null) player.server.execute(() -> {
                if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) deliver(player, hash, data);
            });
        });
    }

    private static void deliver(ServerPlayer player, String hash, byte[] data) {
        if (data == null) return;
        int count = (data.length + DOWN_CHUNK - 1) / DOWN_CHUNK;
        for (int i = 0; i < count; i++) {
            int offset = i * DOWN_CHUNK;
            byte[] part = java.util.Arrays.copyOfRange(data, offset, Math.min(data.length, offset + DOWN_CHUNK));
            PacketDistributor.sendToPlayer(player, new Down(new Chunk(hash, -data.length, i, part)));
        }
    }

    public static void forget(UUID id) {
        UPLOADS.remove(id);
        REQUESTS.remove(id);
        LAST_UPLOAD.remove(id);
        SAVES.remove(id);
        EDITS.remove(id);
    }

    private ScreenPackets() {}
}
