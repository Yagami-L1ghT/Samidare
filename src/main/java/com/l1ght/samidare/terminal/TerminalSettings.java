package com.l1ght.samidare.terminal;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/** The integrated server uses the save's own settings, just like a dedicated server. */
public final class TerminalSettings {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final LevelResource FILE = new LevelResource("serverconfig/samidare-terminals.toml");
    private static final String SWITCH = "copperExchange";
    private static MinecraftServer activeServer;
    private static boolean copper;

    private TerminalSettings() {}

    public static void load(ServerAboutToStartEvent event) {
        activeServer = event.getServer();
        copper = false;
        var file = activeServer.getWorldPath(FILE);
        try {
            Files.createDirectories(file.getParent());
            if (Files.notExists(file)) {
                Files.writeString(file, "# Allow any Samidare terminal to exchange 1 copper ingot for 16 coins.\n"
                        + "# Applies to this world. Reload the world (or restart the server) after editing.\n"
                        + SWITCH + " = false\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            }
            try (var config = CommentedFileConfig.builder(file).sync().build()) {
                config.load();
                copper = Boolean.TRUE.equals(config.get(SWITCH));
            }
        } catch (java.io.IOException | RuntimeException error) {
            LOGGER.warn("Could not load terminal settings from {}; copper exchange is disabled", file, error);
        }
    }

    public static void unload(ServerStoppedEvent event) {
        if (event.getServer() == activeServer) {
            activeServer = null;
            copper = false;
        }
    }

    static boolean copperEnabled(MinecraftServer server) {
        return server == activeServer && copper;
    }
}
