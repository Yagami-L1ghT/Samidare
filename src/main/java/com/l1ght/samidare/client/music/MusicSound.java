package com.l1ght.samidare.client.music;

import com.l1ght.samidare.client.music.mixin.SoundBridge;
import com.l1ght.samidare.music.MusicPlayers;
import com.l1ght.samidare.music.MusicTrack;
import com.mojang.blaze3d.audio.Channel;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

public final class MusicSound extends AbstractSoundInstance {
    private final MusicTrack track;
    private final int offsetTicks;
    private final boolean personalMp3;
    private volatile boolean paused;
    private volatile boolean canceled;
    private volatile boolean started;
    private volatile boolean failed;
    private volatile RemotePcm stream;

    static MusicSound forMp3(MusicTrack track) { return new MusicSound(track, null, 0, true); }

    static MusicSound forTurntable(MusicTrack track, BlockPos pos, int offsetTicks) {
        return new MusicSound(track, pos, offsetTicks, false);
    }

    private MusicSound(MusicTrack track, BlockPos pos, int offsetTicks, boolean personalMp3) {
        super(track.online() ? MusicPlayers.id("external_track") : track.sound(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.track = track;
        this.offsetTicks = offsetTicks;
        this.personalMp3 = personalMp3;
        relative = pos == null;
        attenuation = relative ? Attenuation.NONE : Attenuation.LINEAR;
        volume = relative ? .75f : 1f;
        pitch = 1f;
        if (pos != null) {
            x = pos.getX() + .5;
            y = pos.getY() + .25;
            z = pos.getZ() + .5;
        }
    }

    @Override public WeighedSoundEvents resolve(SoundManager manager) {
        if (track.online()) {
            var event = new WeighedSoundEvents(location, null);
            sound = new Sound(location.toString(), ConstantFloat.of(1f), ConstantFloat.of(1f), 1, Sound.Type.FILE, true, false, 20);
            event.addSound(sound);
            return event;
        }
        var event = super.resolve(manager);
        if (event != null && sound != SoundManager.EMPTY_SOUND && sound != SoundManager.INTENTIONALLY_EMPTY_SOUND && !sound.shouldStream()) {
            sound = new Sound(sound.getLocation().toString(), sound.getVolume(), sound.getPitch(), sound.getWeight(),
                    Sound.Type.FILE, true, false, sound.getAttenuationDistance());
        }
        return event;
    }

    @Override public boolean canStartSilent() { return true; }

    boolean online() { return track.online(); }

    @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, net.minecraft.resources.ResourceLocation path, boolean repeat) {
        return getStream(library, getSound(), repeat).thenApply(decoded -> new PlaybackStream(decoded, this));
    }

    private CompletableFuture<AudioStream> getStream(SoundBufferLibrary library, Sound sound, boolean loop) {
        if (canceled) return CompletableFuture.failedFuture(new IOException("Canceled"));
        CompletableFuture<AudioStream> result;
        if (track.online()) {
            stream = RemotePcm.start(track, personalMp3, offsetTicks);
            if (canceled) stream.close();
            result = stream.ready();
        } else {
            result = library.getStream(sound.getPath(), false);
            if (offsetTicks > 0 || !relative) {
                result = result.thenApplyAsync(decoded -> {
                    try {
                        return new LocalPlayback(decoded, offsetTicks, !relative);
                    } catch (IOException error) {
                        close(decoded);
                        throw new java.util.concurrent.CompletionException(error);
                    }
                }, net.minecraft.Util.backgroundExecutor());
            }
        }
        return result.whenComplete((source, error) -> {
            if (error != null && !canceled) failed = true;
        }).thenApply(source -> {
            if (!canceled) return source;
            close(source);
            throw new java.util.concurrent.CancellationException();
        });
    }

    /** Vanilla can return a full decoder frame when seeking. Retain its tail
     * and make a physical record player's stereo tracks spatially audible. */
    static final class LocalPlayback implements AudioStream {
        private final AudioStream decoder;
        private final AudioFormat source;
        private final AudioFormat output;
        private ByteBuffer pending = ByteBuffer.allocate(0);

        LocalPlayback(AudioStream decoder, int ticks, boolean mono) throws IOException {
            this.decoder = decoder;
            source = decoder.getFormat();
            output = mono && source.getChannels() == 2
                    ? new AudioFormat(source.getSampleRate(), 16, 1, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN) : source;
            long bytes = Math.round(ticks * (source.getSampleRate() / 20.0)) * source.getFrameSize();
            while (bytes > 0) {
                var chunk = decoder.read((int) Math.min(65536, bytes));
                if (!chunk.hasRemaining()) break;
                int take = (int) Math.min(bytes, chunk.remaining());
                chunk.position(chunk.position() + take);
                bytes -= take;
                pending = chunk;
            }
        }

        @Override public AudioFormat getFormat() { return output; }

        @Override public ByteBuffer read(int size) throws IOException {
            var buffer = ByteBuffer.allocateDirect(size - size % output.getFrameSize()).order(ByteOrder.nativeOrder());
            while (buffer.hasRemaining()) {
                if (!pending.hasRemaining()) {
                    int frames = buffer.remaining() / output.getFrameSize();
                    pending = decoder.read(frames * source.getFrameSize());
                    if (!pending.hasRemaining()) break;
                    pending.order(source.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
                }
                if (source == output) {
                    int limit = pending.limit();
                    pending.limit(pending.position() + Math.min(pending.remaining(), buffer.remaining()));
                    buffer.put(pending);
                    pending.limit(limit);
                } else {
                    pending.order(source.isBigEndian() ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
                    int frames = Math.min(pending.remaining() / 4, buffer.remaining() / 2);
                    if (frames == 0) throw new IOException("Incomplete stereo audio frame");
                    for (int i = 0; i < frames; i++) buffer.putShort((short) ((pending.getShort() + pending.getShort()) / 2));
                }
            }
            return buffer.flip();
        }

        @Override public void close() throws IOException { decoder.close(); }
    }

    private static void close(AudioStream source) {
        try { source.close(); }
        catch (IOException ignored) {}
    }

    public static void attach(SoundInstance instance, Channel channel) {
        if (instance instanceof MusicSound player) {
            player.started = true;
            if (player.canceled) channel.stop();
            else if (player.paused || Minecraft.getInstance().isPaused()) channel.pause();
        }
    }

    public boolean pausedByPlayer() { return paused; }
    boolean started() { return started; }
    boolean failed() { return failed; }

    void setPaused(boolean value) {
        if (paused == value || canceled) return;
        paused = value;
        var manager = Minecraft.getInstance().getSoundManager();
        var engine = ((SoundBridge.Manager) manager).samidare$engine();
        var handle = ((SoundBridge.Engine) engine).samidare$channels().get(this);
        if (handle != null) {
            handle.execute(channel -> {
                if (paused) channel.pause();
                else if (!Minecraft.getInstance().isPaused()) channel.unpause();
            });
        }
    }

    void dispose() {
        canceled = true;
        var current = stream;
        if (current != null) current.close();
        Minecraft.getInstance().getSoundManager().stop(this);
    }
}
