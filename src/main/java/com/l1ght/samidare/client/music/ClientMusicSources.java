package com.l1ght.samidare.client.music;

import com.l1ght.samidare.music.MusicSources;
import com.l1ght.samidare.music.MusicTrack;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/** Optional client add-ons only. There are no built-in accounts, credentials, or registered players. */
public final class ClientMusicSources {
    private static final AtomicReference<NetEaseAccess> NETEASE = new AtomicReference<>();
    private static final ConcurrentHashMap<MusicSources.Kind, OfficialPlayer> OFFICIAL = new ConcurrentHashMap<>();

    private ClientMusicSources() {}

    @FunctionalInterface
    public interface CookieProvider {
        /** Audio worker, after local opt-in. Return a fresh caller-owned array; Samidare clears it after resolution. */
        Optional<char[]> forPlayback() throws IOException, InterruptedException;
    }

    @FunctionalInterface
    public interface NetEaseResolver {
        /** Use only the authorized NetEase HTTPS service; honor timeouts and interruption.
         * Return an authorized HTTPS audio URL or empty for anonymous playback. Do not retain the cookie. */
        Optional<URI> resolve(String songId, char[] cookie) throws IOException, InterruptedException;
    }

    private record NetEaseAccess(CookieProvider cookies, NetEaseResolver resolver) {}

    /** Register the provider and resolver together from the same trusted client add-on. Never receives server data as a cookie. */
    public static void registerNetEase(CookieProvider cookies, NetEaseResolver resolver) {
        if (!NETEASE.compareAndSet(null, new NetEaseAccess(Objects.requireNonNull(cookies), Objects.requireNonNull(resolver)))) {
            throw new IllegalStateException("A NetEase client resolver is already registered");
        }
    }

    @FunctionalInterface
    public interface OfficialPlayer {
        /** Hand off to the service's official app or licensed player. This does not supply Minecraft audio bytes. */
        void open(URI officialLink);
    }

    public static void registerOfficialPlayer(MusicSources.Kind kind, OfficialPlayer player) {
        if (kind != MusicSources.Kind.APPLE_MUSIC && kind != MusicSources.Kind.SPOTIFY) {
            throw new IllegalArgumentException("No official player handoff for this source");
        }
        if (OFFICIAL.putIfAbsent(kind, Objects.requireNonNull(player)) != null) {
            throw new IllegalStateException("An official player is already registered for " + kind);
        }
    }

    /** Call from an explicit user action. Discovery, disc insertion, and playback do not call this. */
    public static boolean openOfficial(MusicSources.Kind kind, URI link) {
        var checked = MusicSources.officialLink(kind, link);
        if (checked.isEmpty()) return false;
        var player = OFFICIAL.get(kind);
        if (player == null) return false;
        player.open(checked.get());
        return true;
    }

    static URI stream(MusicTrack track, boolean personalMp3) {
        URI anonymous = track.remote();
        var access = NETEASE.get();
        if (!personalMp3 || access == null || Thread.currentThread().isInterrupted()) return anonymous;
        var id = track.netEaseSongId();
        if (id == null) return anonymous;

        char[] cookie = null;
        try {
            cookie = access.cookies().forPlayback().orElse(null);
            if (cookie == null || cookie.length == 0 || Thread.currentThread().isInterrupted()) return anonymous;
            return access.resolver().resolve(id, cookie).flatMap(uri -> MusicTrack.streamUri(uri.toASCIIString()))
                    .filter(uri -> "https".equalsIgnoreCase(uri.getScheme())).orElse(anonymous);
        } catch (InterruptedException canceled) {
            Thread.currentThread().interrupt();
            return anonymous;
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            // Do not log add-on errors: some HTTP libraries include credentials in exception messages.
            return anonymous;
        } finally {
            if (cookie != null) Arrays.fill(cookie, '\0');
        }
    }
}
