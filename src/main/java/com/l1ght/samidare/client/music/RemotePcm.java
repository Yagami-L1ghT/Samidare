package com.l1ght.samidare.client.music;

import com.l1ght.samidare.music.MusicSettings;
import com.l1ght.samidare.music.MusicTrack;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.sound.sampled.spi.AudioFileReader;
import javax.sound.sampled.spi.FormatConversionProvider;
import net.minecraft.client.sounds.AudioStream;
import com.mojang.blaze3d.audio.OggAudioStream;
import org.apache.http.client.methods.HttpGet;

/** Bounded producer/consumer buffer: OpenAL never waits on disk, DNS or a decoder. */
final class RemotePcm implements AudioStream {
    private static final int PCM_BLOCK = 32768;
    private static final ThreadPoolExecutor WORKERS = new ThreadPoolExecutor(3, 3, 20, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(4), task -> { var worker = new Thread(task, "Samidare audio"); worker.setDaemon(true); return worker; });
    private static final String NETMUSIC = "com.github.tartaricacid.netmusic.client.audio.";
    private final ArrayBlockingQueue<ByteBuffer> pcm = new ArrayBlockingQueue<>(64);
    private final CompletableFuture<AudioStream> ready = new CompletableFuture<>();
    private volatile boolean closed;
    private volatile boolean eof;
    private volatile java.util.concurrent.Future<?> worker;
    private volatile HttpGet request;
    private AudioFormat format;
    private ByteBuffer current;

    private RemotePcm() {}

    static RemotePcm start(MusicTrack track, boolean personalMp3, int offsetTicks) {
        var stream = new RemotePcm();
        try {
            stream.worker = WORKERS.submit(() -> stream.produce(track, personalMp3, offsetTicks));
        } catch (RejectedExecutionException busy) {
            stream.ready.completeExceptionally(new IOException("Too many active online tracks"));
        }
        return stream;
    }

    CompletableFuture<AudioStream> ready() { return ready; }

    private InputStream openTrack(MusicTrack track, boolean personalMp3) throws IOException {
        if (closed || !MusicSettings.clientExternal()) throw new IOException("External playback is no longer allowed");
        var uri = ClientMusicSources.stream(track, personalMp3);
        if (closed || !MusicSettings.clientExternal()) throw new IOException("External playback is no longer allowed");
        return MediaHttp.open(uri, 72 * 1024 * 1024, opened -> {
            request = opened;
            if (closed) opened.abort();
        }, Long.MAX_VALUE);
    }

    private void produce(MusicTrack track, boolean personalMp3, int ticks) {
        try (var network = openTrack(track, personalMp3); var input = new BufferedInputStream(network, 65536)) {
            input.mark(8);
            byte[] head = input.readNBytes(4);
            input.reset();
            try (AudioStream decoder = head.length == 4 && head[0] == 'O' && head[1] == 'g'
                    && head[2] == 'g' && head[3] == 'S' ? new OggAudioStream(input) : javaSound(input)) {
                var source = decoder.getFormat();
                if (source.getSampleSizeInBits() != 16 || source.getChannels() < 1 || source.getChannels() > 2
                        || !Float.isFinite(source.getSampleRate()) || source.getSampleRate() < 8000 || source.getSampleRate() > 96000) {
                    throw new IOException("Unsupported PCM format");
                }
                int channels = personalMp3 ? source.getChannels() : 1;
                format = new AudioFormat(source.getSampleRate(), 16, channels, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
                long skip = Math.round(ticks * (source.getSampleRate() / 20.0)) * source.getFrameSize();
                int buffered = 0;
                while (!closed && skip > 0) {
                    var data = decoder.read((int) Math.min(skip, PCM_BLOCK));
                    if (!data.hasRemaining()) break;
                    skip -= data.remaining();
                    // A frame decoder may return more than the requested amount.
                    if (skip < 0) {
                        data.position((int) (data.limit() + skip));
                        var tail = convert(data, source, channels);
                        buffered += tail.remaining();
                        pcm.add(tail);
                    }
                }
                int priming = (int) Math.ceil(format.getSampleRate() * format.getFrameSize() * 4);
                while (buffered < priming && !closed) {
                    var data = decoder.read(PCM_BLOCK);
                    if (!data.hasRemaining()) { eof = true; break; }
                    var block = convert(data, source, channels);
                    buffered += block.remaining();
                    pcm.add(block);
                }
                if (pcm.isEmpty() || closed) throw new IOException("No playable audio");
                ready.complete(this);
                while (!closed && !eof) {
                    var data = decoder.read(PCM_BLOCK);
                    if (!data.hasRemaining()) break;
                    var decoded = convert(data, source, channels);
                    while (!closed && !pcm.offer(decoded, 300, TimeUnit.MILLISECONDS)) {
                        // A paused source deliberately stops consuming queued PCM.
                    }
                }
            }
        } catch (Exception | LinkageError error) {
            if (!closed) ready.completeExceptionally(error);
            if (error instanceof InterruptedException) Thread.currentThread().interrupt();
        } finally {
            eof = true;
            request = null;
        }
    }

    private static ByteBuffer convert(ByteBuffer data, AudioFormat source, int channels) {
        data.order(source.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        int frames = data.remaining() / source.getFrameSize();
        var out = ByteBuffer.allocate(frames * 2 * channels).order(ByteOrder.nativeOrder());
        for (int i = 0; i < frames; ++i) {
            short left = data.getShort();
            short right = source.getChannels() == 1 ? left : data.getShort();
            if (channels == 2) out.putShort(left).putShort(right);
            else out.putShort((short) ((left + right) / 2));
        }
        return out.flip();
    }

    private static AudioStream javaSound(BufferedInputStream input) throws IOException, UnsupportedAudioFileException {
        AudioInputStream encoded = null;
        FormatConversionProvider provider = null;
        input.mark(512 * 1024);
        try {
            encoded = AudioSystem.getAudioInputStream(input);
        } catch (UnsupportedAudioFileException missing) {
            input.reset();
            for (var kind : new String[] {"Mpeg", "Flac", "AAC"}) {
                try {
                    var reader = (AudioFileReader) Class.forName(NETMUSIC + "reader." + kind + "AudioFileReader").getConstructor().newInstance();
                    if (!kind.equals("AAC")) provider = (FormatConversionProvider)
                            Class.forName(NETMUSIC + "provider." + kind + "FormatConversionProvider").getConstructor().newInstance();
                    encoded = reader.getAudioInputStream(input);
                    break;
                } catch (ReflectiveOperationException | UnsupportedAudioFileException error) {
                    provider = null;
                    input.reset();
                }
            }
            if (encoded == null) throw missing;
        }
        var original = encoded.getFormat();
        var target = new AudioFormat(original.getSampleRate(), 16, original.getChannels(), true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
        AudioInputStream decoded;
        if (target.matches(original)) decoded = encoded;
        else if (provider != null && provider.isConversionSupported(target, original)) decoded = provider.getAudioInputStream(target, encoded);
        else decoded = AudioSystem.getAudioInputStream(target, encoded);
        return new AudioStream() {
            @Override public AudioFormat getFormat() { return decoded.getFormat(); }
            @Override public ByteBuffer read(int bytes) throws IOException {
                int limit = bytes - bytes % getFormat().getFrameSize();
                return ByteBuffer.wrap(decoded.readNBytes(limit));
            }
            @Override public void close() throws IOException { decoded.close(); }
        };
    }

    @Override public AudioFormat getFormat() { return format; }

    @Override public ByteBuffer read(int size) {
        if (closed) return ByteBuffer.allocateDirect(0);
        var out = ByteBuffer.allocateDirect(size);
        while (out.hasRemaining()) {
            if (current == null || !current.hasRemaining()) current = pcm.poll();
            if (current == null) {
                if (!eof) {
                    // Temporary underrun; don't block the game's audio executor.
                    while (out.hasRemaining()) out.put((byte) 0);
                }
                break;
            }
            int n = Math.min(out.remaining(), current.remaining());
            int end = current.limit();
            current.limit(current.position()+n);
            out.put(current);
            current.limit(end);
        }
        return out.flip();
    }

    @Override public void close() {
        closed = true;
        ready.cancel(false);
        var openRequest = request;
        if (openRequest != null) openRequest.abort();
        if (worker != null) {
            worker.cancel(true);
            if (worker instanceof Runnable pendingTask) WORKERS.remove(pendingTask);
        }
        pcm.clear();
    }
}
