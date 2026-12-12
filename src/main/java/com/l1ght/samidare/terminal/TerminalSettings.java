package com.l1ght.samidare.terminal;

import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/** The integrated server uses the save's own settings, just like a dedicated server. */
public final class TerminalSettings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FILE = "serverconfig/samidare-terminals.toml";
    private static final String SWITCH = "copperExchange";
    private static MinecraftServer activeServer;
    private static boolean copper;

    private TerminalSettings() {}

    public static void load(MinecraftServer server) {
        activeServer = server;
        copper = false;
        var file = activeServer.getWorldPath(LevelResource.ROOT).resolve(FILE);
        try {
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) {
                Files.writeString(file, "# Allow any Samidare terminal to exchange 1 copper ingot for 16 coins.\n"
                        + "# Applies to this world. Reload the world (or restart the server) after editing.\n"
                        + SWITCH + " = false\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            }
            var settings = new java.util.Properties();
            try (var reader = Files.newBufferedReader(file)) { settings.load(reader); }
            copper = Boolean.parseBoolean(settings.getProperty(SWITCH, "false").split("#", 2)[0].trim());
        } catch (java.io.IOException | RuntimeException error) {
            LOGGER.warn("Could not load terminal settings from {}; copper exchange is disabled", file, error);
        }
    }

    public static void unload(MinecraftServer server) {
        if (server == activeServer) {
            activeServer = null;
            copper = false;
        }
    }

    static boolean copperEnabled(MinecraftServer server) {
        return server == activeServer && copper;
    }
}
