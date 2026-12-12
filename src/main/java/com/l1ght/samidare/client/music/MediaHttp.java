package com.l1ght.samidare.client.music;

import com.l1ght.samidare.music.MusicTrack;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.function.Consumer;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;

/** Media is fetched intentionally on the client. Resolve once and use the same address set for the connection. */
final class MediaHttp {
    private static final RequestConfig TIMEOUTS = RequestConfig.custom().setConnectTimeout(5000)
            .setConnectionRequestTimeout(5000).setSocketTimeout(7000).build();

    private MediaHttp() {}

    static InputStream open(URI source, int limit) throws IOException {
        return open(source, limit, request -> {}, System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(16));
    }

    static InputStream open(URI source, int limit, Consumer<HttpGet> onRequest, long deadline) throws IOException {
        for (int redirects = 0; redirects <= 5; ++redirects) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Canceled media request");
            URI uri = MusicTrack.streamUri(source.toString()).orElseThrow(() -> new IOException("Unsupported media URL"));
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (host.endsWith(".local") || host.endsWith(".localhost") || host.endsWith(".internal") || host.endsWith(".onion")) {
                throw new IOException("Nonpublic media host");
            }
            var addresses = InetAddress.getAllByName(host);
            for (var address : addresses) if (!publicAddress(address)) throw new IOException("Nonpublic media address");
            CloseableHttpClient client = HttpClients.custom().setDefaultRequestConfig(TIMEOUTS)
                    .disableRedirectHandling().disableAutomaticRetries().disableCookieManagement().disableContentCompression()
                    .setUserAgent("Samidare-Music/0.1.5").setDnsResolver(requestHost -> {
                        if (!host.equalsIgnoreCase(requestHost)) throw new UnknownHostException(requestHost);
                        return addresses.clone();
                    }).build();
            CloseableHttpResponse response = null;
            boolean owned = false;
            try {
                checkDeadline(deadline);
                var request = new HttpGet(uri);
                onRequest.accept(request);
                response = client.execute(request);
                int status = response.getStatusLine().getStatusCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    var location = response.getFirstHeader("Location");
                    if (location == null) throw new IOException("Missing media redirect");
                    source = uri.resolve(location.getValue());
                    continue;
                }
                var entity = response.getEntity();
                if (status != 200 || entity == null || entity.getContentLength() > limit) {
                    throw new IOException("Media unavailable or too large");
                }
                var result = new Body(entity.getContent(), response, client, limit, deadline);
                owned = true;
                return result;
            } catch (IllegalArgumentException malformed) {
                throw new IOException("Invalid media redirect", malformed);
            } finally {
                if (!owned) {
                    try { if (response != null) response.close(); }
                    finally { client.close(); }
                }
            }
        }
        throw new IOException("Too many media redirects");
    }

    private static void checkDeadline(long deadline) throws IOException {
        if (deadline != Long.MAX_VALUE && System.nanoTime()-deadline >= 0) throw new IOException("Media request timed out");
    }

    static boolean publicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] ip = address.getAddress();
        int a = ip[0] & 255, b = ip[1] & 255, c = ip[2] & 255, d = ip[3] & 255;
        if (ip.length == 16) {
            return (a & 0xe0) == 0x20 && !(a == 0x20 && b == 0x01 && (c < 2 || c == 0x0d && d == 0xb8))
                    && !(a == 0x20 && b == 0x02) && !(a == 0x3f && b >= 0xf0);
        }
        return a > 0 && a < 224 && a != 127 && a != 10
                && !(a == 100 && b >= 64 && b <= 127)
                && !(a == 169 && b == 254) && !(a == 172 && b >= 16 && b <= 31)
                && !(a == 192 && (b == 168 || b == 0 && (c == 0 || c == 2) || b == 88 && c == 99))
                && !(a == 198 && (b == 18 || b == 19 || b == 51 && c == 100))
                && !(a == 203 && b == 0 && c == 113);
    }

    private static final class Body extends FilterInputStream {
        private final CloseableHttpResponse response;
        private final CloseableHttpClient client;
        private int left;
        private final long deadline;
        private boolean closed;

        Body(InputStream stream, CloseableHttpResponse response, CloseableHttpClient client, int limit, long deadline) {
            super(stream);
            this.response = response;
            this.client = client;
            this.left = limit;
            this.deadline = deadline;
        }

        @Override public int read() throws IOException {
            checkDeadline(deadline);
            if (left == 0) throw new IOException("Media byte limit");
            int length = in.read();
            if (length >= 0) --left;
            return length;
        }

        @Override public int read(byte[] bytes, int offset, int size) throws IOException {
            if (size == 0) return 0;
            checkDeadline(deadline);
            if (left == 0) throw new IOException("Media byte limit");
            int n = in.read(bytes, offset, Math.min(left, size));
            if (n >= 0) left -= n;
            return n;
        }

        @Override public long skip(long n) throws IOException {
            if (n <= 0) return 0;
            checkDeadline(deadline);
            if (left == 0) throw new IOException("Media byte limit");
            long size = in.skip(Math.min(n, left));
            left -= (int) size;
            return size;
        }

        @Override public void close() throws IOException {
            if (closed) return;
            closed = true;
            // Close the connection rather than waiting to drain the rest of a discarded track.
            try { response.close(); }
            finally { client.close(); }
        }
    }
}
