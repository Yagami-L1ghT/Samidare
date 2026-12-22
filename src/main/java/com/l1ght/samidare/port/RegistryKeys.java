package com.l1ght.samidare.port;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

/** Supply 26.1 registry keys to nested catalogue factories before Block/Item constructors run. */
public final class RegistryKeys {
    private static final ScopedValue<ResourceKey<Block>> BLOCK = ScopedValue.newInstance();
    private static final ScopedValue<ResourceKey<Item>> ITEM = ScopedValue.newInstance();

    public static BlockBehaviour.Properties block() {
        return BlockBehaviour.Properties.of().setId(BLOCK.get());
    }

    public static Item.Properties item() {
        return new Item.Properties().setId(ITEM.get());
    }

    public static final class Blocks extends DeferredRegister.Blocks {
        public Blocks(String namespace) { super(namespace); }
        @Override
        public <B extends Block> DeferredBlock<B> register(String name, Supplier<? extends B> supplier) {
            return super.register(name, id -> ScopedValue.where(BLOCK, ResourceKey.create(Registries.BLOCK, id))
                    .call(supplier::get));
        }
    }

    public static final class Items extends DeferredRegister.Items {
        public Items(String namespace) { super(namespace); }
        @Override
        public <I extends Item> DeferredItem<I> register(String name, Supplier<? extends I> supplier) {
            return super.register(name, id -> ScopedValue.where(ITEM, ResourceKey.create(Registries.ITEM, id))
                    .call(supplier::get));
        }
    }
}
