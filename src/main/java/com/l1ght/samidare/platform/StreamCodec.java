package com.l1ght.samidare.platform;

import java.util.function.BiConsumer;
import java.util.function.Function;

public record StreamCodec<B, T>(BiConsumer<B, T> writer, Function<B, T> reader) {
    public static <B, T> StreamCodec<B, T> of(BiConsumer<B, T> writer, Function<B, T> reader) {
        return new StreamCodec<>(writer, reader);
    }
    public void encode(B buf, T data) { writer.accept(buf, data); }
    public T decode(B buf) { return reader.apply(buf); }
}
