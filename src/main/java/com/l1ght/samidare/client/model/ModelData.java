package com.l1ght.samidare.client.model;

import java.util.HashMap;
import java.util.Map;

/** Immutable per-block context. Each property is an independent typed key. */
public final class ModelData {
    public static final ModelData EMPTY = new ModelData(Map.of());
    private final Map<ModelProperty<?>, Object> values;
    private ModelData(Map<ModelProperty<?>, Object> values) { this.values = values; }
    @SuppressWarnings("unchecked") public <T> T get(ModelProperty<T> key) { return (T) values.get(key); }
    public boolean has(ModelProperty<?> key) { return values.containsKey(key); }
    public static Builder builder() { return EMPTY.derive(); }
    public Builder derive() { return new Builder(this); }
    public static final class Builder {
        private final HashMap<ModelProperty<?>, Object> values;
        private Builder(ModelData base) { values = new HashMap<>(base.values); }
        public <T> Builder with(ModelProperty<T> key, T value) {
            if (value == null) values.remove(key); else values.put(key, value);
            return this;
        }
        public ModelData build() { return new ModelData(Map.copyOf(values)); }
    }
}
