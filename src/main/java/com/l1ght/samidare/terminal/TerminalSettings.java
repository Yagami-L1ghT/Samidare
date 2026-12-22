package com.l1ght.samidare.terminal;

import com.l1ght.samidare.platform.LocalSettings;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** World authority. Only the logical server thread reads/writes the file or commits a change. */
public final class TerminalSettings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FILE = "serverconfig/samidare-terminals.toml";
    private static final String SWITCH = "copperExchange";
    private static final String HELP = " Allow 1 copper ingot for 16 coins. Changes apply to this world without restarting.";
    private static TerminalSettings active;

    private final MinecraftServer server;
    private final Path file;
    private boolean copper;
    private long revision;
    private Stamp seen;
    private boolean failed;

    private record Stamp(FileTime time, long size) {}
    enum Result { OK, DENIED, STALE, SAVE_FAILED }

    private TerminalSettings(MinecraftServer server) {
        this.server = server;
        this.file = server.getWorldPath(LevelResource.ROOT).resolve(FILE);
    }

    public static void load(MinecraftServer server) {
        active = new TerminalSettings(server);
        active.refresh();
    }

    public static void unload(MinecraftServer server) {
        if (active != null && active.server == server) active = null;
    }

    public static void tick(MinecraftServer server) {
        if (active != null && active.server == server && server.getTickCount() % 40 == 0) {
            if (active.refresh()) TerminalPolicy.broadcast(server);
        }
    }

    static boolean copperEnabled(MinecraftServer server) {
        return active != null && active.server == server && active.copper;
    }

    static long revision(MinecraftServer server) {
        return active != null && active.server == server ? active.revision : -1;
    }

    static boolean canManage(ServerPlayer player) {
        var server = player.level().getServer();
        if (active == null || active.server != server) return false;
        var profile = player.getGameProfile();
        // LAN's "allow commands for everyone" must not confer ownership of the economy.
        var owner = server.getSingleplayerProfile();
        return (!server.isDedicatedServer() && owner != null && player.getUUID().equals(owner.id()))
                || server.getPlayerList().getOps().get(new net.minecraft.server.players.NameAndId(profile)) != null;
    }

    static Result change(ServerPlayer player, long expected, boolean next) {
        if (!canManage(player)) return Result.DENIED;
        var settings = active;
        if (settings.refresh()) TerminalPolicy.broadcast(settings.server);
        if (settings.failed) return Result.SAVE_FAILED;
        if (expected != settings.revision) return Result.STALE;
        if (settings.copper == next) return Result.OK;
        try {
            if (read(settings.file)!=settings.copper) return Result.STALE;
            LocalSettings.update(settings.file,java.util.Map.of(SWITCH,String.valueOf(next)));
        } catch (IOException | RuntimeException error) {
            LOGGER.warn("Could not persist Samidare exchange policy to {}; keeping previous state", settings.file, error);
            return Result.SAVE_FAILED;
        }
        settings.seen = null;
        settings.commit(next);
        LOGGER.info("Samidare copper exchange set to {} by {}", next, player.getGameProfile().name());
        return Result.OK;
    }

    private static boolean read(Path file) throws IOException {
        String entry=LocalSettings.read(file).getOrDefault(SWITCH,"false");
        if (!entry.equals("true") && !entry.equals("false")) throw new IOException("Invalid copperExchange");
        return Boolean.parseBoolean(entry);
    }
    private boolean commit(boolean value) {
        if (value == copper) return false;
        copper = value;
        revision++;
        return true;
    }

    // External edits are optional. Only parse a changed file. Never overwrite malformed user TOML.
    private boolean refresh() {
        try {
            if (Files.notExists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, "#" + HELP + "\n" + SWITCH + " = false\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            }
            var attrs = Files.readAttributes(file, BasicFileAttributes.class);
            var stamp = new Stamp(attrs.lastModifiedTime(), attrs.size());
            if (stamp.equals(seen) && !failed) return false;
            boolean value=read(file);
            failed=false;
            seen=stamp;
            return commit(value);
        } catch (IOException | RuntimeException error) {
            if (!failed) LOGGER.warn("Could not read {}; keeping last valid exchange policy (default off)", file, error);
            failed = true;
            return false;
        }
    }
}
