package com.l1ght.samidare.music;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Common-side metadata SPI. No account, HTTP request, or client classes belong here. */
public final class MusicSources {
    public enum Kind { URL, NETEASE, APPLE_MUSIC, SPOTIFY }

    /** URL means authorized audio bytes, not a track page. Nonpositive seconds means unspecified. */
    public record Recording(Kind kind, URI location, String title, int seconds) {
        public Recording {
            Objects.requireNonNull(kind);
            Objects.requireNonNull(location);
            Objects.requireNonNull(title);
        }
    }

    @FunctionalInterface
    public interface DiscReader {
        /** Called on either side, including in the game loop. Read metadata only; no I/O or credentials. */
        Optional<Recording> read(ItemStack disc);
    }

    private static final ConcurrentHashMap<ResourceLocation, DiscReader> DISC_READERS = new ConcurrentHashMap<>();

    private MusicSources() {}

    /** Register your own item's reader on both sides during mod setup. Standard jukebox songs take precedence. */
    public static void registerDiscReader(ResourceLocation item, DiscReader reader) {
        if (DISC_READERS.putIfAbsent(Objects.requireNonNull(item), Objects.requireNonNull(reader)) != null) {
            throw new IllegalStateException("A music disc reader is already registered for " + item);
        }
    }

    static Optional<Recording> read(ResourceLocation item, ItemStack disc) {
        var reader = DISC_READERS.get(item);
        if (reader == null) return Optional.empty();
        try {
            return Objects.requireNonNull(reader.read(disc));
        } catch (RuntimeException | LinkageError unavailable) {
            return Optional.empty();
        }
    }

    /** Spotify and Apple Music may be handed off to an official player, never to the audio decoder. */
    public static Optional<URI> officialLink(Kind kind, URI location) {
        if (kind == null || location == null) return Optional.empty();
        String host = switch (kind) {
            case APPLE_MUSIC -> "music.apple.com";
            case SPOTIFY -> "open.spotify.com";
            default -> null;
        };
        if (host == null) return Optional.empty();
        return MusicTrack.webUri(location.toASCIIString()).filter(uri -> "https".equalsIgnoreCase(uri.getScheme())
                && host.equalsIgnoreCase(uri.getHost()));
    }

    static boolean isOfficialPlayerSite(String host) {
        String normalized = host.toLowerCase(Locale.ROOT);
        return onDomain(normalized, "spotify.com") || onDomain(normalized, "spotify.link")
                || onDomain(normalized, "music.apple.com") || onDomain(normalized, "itunes.apple.com");
    }

    private static boolean onDomain(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }
}
