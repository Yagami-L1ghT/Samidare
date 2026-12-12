package com.l1ght.samidare.client.music;

import java.io.IOException;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;

/** Keep the track attached to its actual asynchronous decoder rather than a global pending sound. */
public record PlaybackStream(AudioStream decoder, MusicSound owner) implements AudioStream {
    @Override public AudioFormat getFormat() { return decoder.getFormat(); }
    @Override public ByteBuffer read(int size) throws IOException { return decoder.read(size); }
    @Override public void close() throws IOException { decoder.close(); }
}
