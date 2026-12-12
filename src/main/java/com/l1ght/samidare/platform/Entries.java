package com.l1ght.samidare.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

/** Build the catalogue first, then publish blocks before their items and block entities. */
public final class Entries<T> {
    private final Registry<T> registry;
    private final List<Ref<? extends T>> entries = new ArrayList<>();

    public Entries(Registry<T> registry) { this.registry = registry; }

    public <R extends T> Ref<R> register(String path, Supplier<R> factory) {
        var entry = new Ref<>(ResourceLocation.fromNamespaceAndPath("samidare", path), factory);
        entries.add(entry);
        return entry;
    }

    public List<Ref<? extends T>> getEntries() { return List.copyOf(entries); }

    public void publish() {
        for (var entry : entries) entry.publish(registry);
    }

    public static final class Ref<T> implements Supplier<T> {
        private final ResourceLocation id;
        private Supplier<T> factory;
        private T value;

        private Ref(ResourceLocation id, Supplier<T> factory) {
            this.id = id;
            this.factory = factory;
        }

        private void publish(Registry<? super T> registry) {
            value = Objects.requireNonNull(factory.get(), id::toString);
            Registry.register(registry, id, value);
            factory = null;
        }

        public ResourceLocation getId() { return id; }
        public T get() { return Objects.requireNonNull(value, id::toString); }
    }
}
