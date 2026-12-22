package com.l1ght.samidare.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** Build the catalogue first, then publish blocks before their items and block entities. */
public final class Entries<T> {
    // Ref.publish executes synchronously. Scope keys to this factory, including nested item construction.
    private static final ThreadLocal<Identifier> ACTIVE = new ThreadLocal<>();
    public static net.minecraft.world.item.Item.Properties item() {
        return new net.minecraft.world.item.Item.Properties().setId(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.ITEM, Objects.requireNonNull(ACTIVE.get())));
    }
    public static net.minecraft.world.level.block.state.BlockBehaviour.Properties block() {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().setId(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.BLOCK, Objects.requireNonNull(ACTIVE.get())));
    }
    private final Registry<T> registry;
    private final List<Ref<? extends T>> entries = new ArrayList<>();

    public Entries(Registry<T> registry) { this.registry = registry; }

    public <R extends T> Ref<R> register(String path, Supplier<R> factory) {
        var entry = new Ref<>(Identifier.fromNamespaceAndPath("samidare", path), factory);
        entries.add(entry);
        return entry;
    }

    public List<Ref<? extends T>> getEntries() { return List.copyOf(entries); }

    public void publish() {
        for (var entry : entries) entry.publish(registry);
    }

    public static final class Ref<T> implements Supplier<T> {
        private final Identifier id;
        private Supplier<T> factory;
        private T value;

        private Ref(Identifier id, Supplier<T> factory) {
            this.id = id;
            this.factory = factory;
        }

        private void publish(Registry<? super T> registry) {
            var previous = ACTIVE.get();
            ACTIVE.set(id);
            try { value = Objects.requireNonNull(factory.get(), id::toString); }
            finally { if (previous == null) ACTIVE.remove(); else ACTIVE.set(previous); }
            Registry.register(registry, id, value);
            factory = null;
        }

        public Identifier getId() { return id; }
        public T get() { return Objects.requireNonNull(value, id::toString); }
    }
}
