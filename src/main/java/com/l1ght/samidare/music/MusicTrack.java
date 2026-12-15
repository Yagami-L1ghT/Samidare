package com.l1ght.samidare.music;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;

/** No NetMusic dependency on the dedicated or client classpath unless the optional mod is loaded. */
public record MusicTrack(ResourceLocation disc, Component name, ResourceLocation sound, URI remote, int length,
                         MusicSources.Kind sourceKind) {
    public static final int MAX_TRACK_TICKS = 20 * 60 * 60;
    private static final String NETEASE_HOST = "music.163.com";
    private static final String NETEASE_AUDIO = "/song/media/outer/url";
    private static final Pattern SONG_ID = Pattern.compile("(?:^|&)id=([0-9]{1,17})(?:[.]mp3)?(?=&|$)");

    public MusicTrack(ResourceLocation disc, Component name, ResourceLocation sound, URI remote, int length) {
        this(disc, name, sound, remote, length, remote == null ? null : linkKind(remote));
    }

    public static Optional<MusicTrack> from(Level level, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var record = JukeboxSong.fromStack(level.registryAccess(), stack);
        if (record.isPresent()) {
            var song = record.get().value();
            return Optional.of(new MusicTrack(id, song.description(), song.soundEvent().value().getLocation(),
                    null, Math.clamp(song.lengthInTicks(), 1, MAX_TRACK_TICKS)));
        }
        if (!MusicSettings.external(level)) return Optional.empty();
        if ("netmusic".equals(id.getNamespace())) {
            return MusicSettings.netMusic(level) && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("netmusic")
                    ? NetDisc.read(id, stack) : Optional.empty();
        }
        return MusicSources.read(id, stack).flatMap(source -> {
            var uri = switch (source.kind()) {
                case URL -> streamUri(source.location().toASCIIString());
                case NETEASE -> recordingUri(source.location().toASCIIString()).filter(link -> netEaseSongId(link) != null);
                case APPLE_MUSIC, SPOTIFY -> Optional.<URI>empty();
            };
            return uri.flatMap(link -> onlineTrack(id, source.title(), link, source.seconds(), source.kind()));
        }).filter(track -> track.available(level));
    }

    public boolean online() { return remote != null; }

    public boolean available(Level level) {
        if (!online()) return true;
        boolean optionalSource = sourceKind == MusicSources.Kind.NETEASE || "netmusic".equals(disc.getNamespace());
        return MusicSettings.external(level) && (!optionalSource || MusicSettings.netMusic(level));
    }

    public String songTitle() {
        String label = name.getString();
        if (!online() && "minecraft".equals(disc.getNamespace())) {
            int divider = label.indexOf(" - ");
            if (divider >= 0 && divider + 3 < label.length()) return label.substring(divider + 3);
        }
        return label;
    }

    public boolean sameRecording(MusicTrack other) {
        return disc.equals(other.disc) && java.util.Objects.equals(sound, other.sound)
                && java.util.Objects.equals(remote, other.remote) && sourceKind == other.sourceKind && name.equals(other.name);
    }

    public static Optional<URI> webUri(String value) {
        if (value == null || value.length() > 2048) return Optional.empty();
        try {
            var uri = URI.create(value);
            boolean https = "https".equalsIgnoreCase(uri.getScheme());
            var host = uri.getHost();
            if (!(https || "http".equalsIgnoreCase(uri.getScheme())) || uri.isOpaque() || uri.getRawUserInfo() != null
                    || uri.getRawFragment() != null || host == null || host.length() > 253
                    || !host.contains(".") || host.endsWith(".") || !host.matches("[a-zA-Z0-9.-]+")
                    || host.chars().noneMatch(Character::isLetter) || uri.getPort() != -1 && uri.getPort() != (https ? 443 : 80)) {
                return Optional.empty();
            }
            return Optional.of(uri);
        } catch (IllegalArgumentException error) {
            return Optional.empty();
        }
    }

    public static Optional<URI> streamUri(String value) {
        return webUri(value).filter(uri -> !MusicSources.isOfficialPlayerSite(uri.getHost()));
    }

    /** A shared song page is never sent to an audio decoder. Translate only this known URL shape. */
    public static Optional<URI> recordingUri(String value) {
        if (value == null || value.length() > 2048) return Optional.empty();
        try {
            var uri = URI.create(value);
            if (NETEASE_HOST.equalsIgnoreCase(uri.getHost()) && uri.getRawUserInfo() == null
                    && uri.getPort() == -1 && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
                String id = null;
                String path = uri.getRawPath();
                String fragment = uri.getRawFragment();
                if ("/song".equals(path) || NETEASE_AUDIO.equals(path)) id = songId(uri.getRawQuery());
                else if (("/".equals(path) || path.isEmpty()) && fragment != null && fragment.startsWith("/song?")) {
                    id = songId(fragment.substring(6));
                }
                if (id != null) return Optional.of(URI.create("https://" + NETEASE_HOST + NETEASE_AUDIO + "?id=" + id + ".mp3"));
            }
            return streamUri(value);
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    public String netEaseSongId() {
        return sourceKind == MusicSources.Kind.NETEASE ? netEaseSongId(remote) : null;
    }

    /** Only the fixed, anonymous song endpoint generated from a numeric ID is a shared source.
     * An arbitrary URL, even one with a similar host or an extra query, still requires a click. */
    public boolean publicDeckSong() {
        String id = netEaseSongId();
        return id != null && remote.toASCIIString().equals("https://" + NETEASE_HOST + NETEASE_AUDIO + "?id=" + id + ".mp3");
    }

    private static String netEaseSongId(URI uri) {
        return uri != null && "https".equalsIgnoreCase(uri.getScheme()) && NETEASE_HOST.equalsIgnoreCase(uri.getHost())
                && uri.getRawUserInfo() == null && uri.getRawFragment() == null && (uri.getPort() == -1 || uri.getPort() == 443)
                && NETEASE_AUDIO.equals(uri.getRawPath()) ? songId(uri.getRawQuery()) : null;
    }

    private static MusicSources.Kind linkKind(URI uri) {
        return netEaseSongId(uri) == null ? MusicSources.Kind.URL : MusicSources.Kind.NETEASE;
    }

    private static String songId(String query) {
        if (query == null) return null;
        var match = SONG_ID.matcher(query);
        return match.find() ? match.group(1) : null;
    }

    private static Optional<MusicTrack> onlineTrack(ResourceLocation id, String title, URI uri, int seconds, MusicSources.Kind kind) {
        if (title == null || title.isBlank()) return Optional.empty();
        var builder = new StringBuilder();
        title.codePoints().filter(c -> !Character.isISOControl(c)).limit(120).forEach(builder::appendCodePoint);
        var name = builder.toString().strip();
        if (name.isEmpty()) return Optional.empty();
        int duration = seconds <= 0 ? MAX_TRACK_TICKS : Math.clamp(seconds, 1, MAX_TRACK_TICKS / 20) * 20;
        return Optional.of(new MusicTrack(id, Component.literal(name), null, uri, duration, kind));
    }

    private record NetDisc(Class<?> cd, Method get, Field name, Field url, Field time) {
        private static final NetDisc API = find();

        static Optional<MusicTrack> read(ResourceLocation id, ItemStack stack) {
            if (API == null || !API.cd.isInstance(stack.getItem())) return Optional.empty();
            try {
                Object info = API.get.invoke(null, stack);
                if (info == null) return Optional.empty();
                var uri = recordingUri((String) API.url.get(info));
                if (uri.isEmpty()) return Optional.empty();
                var link = uri.get();
                return onlineTrack(id, (String) API.name.get(info), link, API.time.getInt(info), linkKind(link));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                return Optional.empty();
            }
        }

        static NetDisc find() {
            try {
                var cd = Class.forName("com.github.tartaricacid.netmusic.item.ItemMusicCD");
                var get = cd.getMethod("getSongInfo", ItemStack.class);
                var info = get.getReturnType();
                return new NetDisc(cd, get, info.getField("songName"), info.getField("songUrl"), info.getField("songTime"));
            } catch (ReflectiveOperationException | LinkageError error) {
                LogUtils.getLogger().warn("This NetMusic version does not expose the supported disc metadata; local discs are unaffected.");
                return null;
            }
        }
    }
}
