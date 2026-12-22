package com.l1ght.samidare.music;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class MusicPlayers {
    public static final String MP3_ID = "portable_mp3";
    public static final String DECK_ID = "vinyl_turntable";
    public static DeferredItem<Item> mp3;
    public static DeferredBlock<TurntableBlock> deck;
    public static DeferredHolder<BlockEntityType<?>, BlockEntityType<TurntableBlock.Deck>> deckType;

    private MusicPlayers() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Samidare.MOD_ID, path);
    }

    public static void register() {
        mp3 = SamidareContent.ITEMS.register(MP3_ID, () -> new Item(com.l1ght.samidare.port.RegistryKeys.item().stacksTo(1)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flags) {
                for (int n = 1; n <= 3; ++n) lines.accept(Component.translatable("samidare.music.mp3.tip." + n).withStyle(ChatFormatting.GRAY));
            }
        });
        SamidareContent.ITEMS_BY_ID.put(MP3_ID, mp3);
        SamidareContent.TAB_ITEMS.get("electronics").add(mp3);
        deck = SamidareContent.registerBlock(DECK_ID, () -> new TurntableBlock(com.l1ght.samidare.port.RegistryKeys.block()
                .strength(.85f).noOcclusion().sound(SoundType.METAL)), "electronics");
        deckType = SamidareContent.BLOCK_ENTITY_TYPES.register(DECK_ID,
                () -> new BlockEntityType<>(TurntableBlock.Deck::new, deck.get()));
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        try (var input = new java.io.InputStreamReader(java.util.Objects.requireNonNull(
                MusicPlayers.class.getResourceAsStream("/assets/samidare/music/strings.json")), java.nio.charset.StandardCharsets.UTF_8)) {
            com.google.gson.JsonParser.parseReader(input).getAsJsonObject().asMap().forEach(
                    (key, values) -> add.accept(key, values.getAsJsonArray().get(language).getAsString()));
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Cannot read music player translations", error);
        }
    }
}
