package com.l1ght.samidare.client.terminal;

import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.terminal.Terminals;
import com.l1ght.samidare.urban.StreetKit;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;

final class TerminalCatalog {
    record Category(Component title, int icon) {}
    record Entry(int category, String id, ResourceLocation itemId, ResourceLocation blockId,
                 ItemStack stack, Props.Goods goods, Component title, String index) {
        ResourceLocation displayId() {
            return blockId == null ? itemId : blockId;
        }
    }

    private static final List<String> ICONS = List.of("building_materials", "structure_exterior", "interior_finishes",
            "housing", "furniture", "kitchen_bath_appliances", "electronics", "lighting_electrical", "roads_traffic",
            "rail_trams", "municipal", "parks_sports", "industrial", "commerce", "schools", "medical_safety",
            "signage", "heisei_futurism");
    static final int ALL_ICON = ICONS.size();
    private record Context(RegistryAccess registries, FeatureFlagSet flags, boolean operator, Language language) {}
    private static Context context;
    private static TerminalCatalog cached;
    private static Map<String, String> names = Map.of();

    final List<Category> categories = new ArrayList<>();
    final List<Entry> items = new ArrayList<>();

    static TerminalCatalog get(Minecraft mc) {
        var current = new Context(mc.level.registryAccess(), mc.level.enabledFeatures(), mc.player.canUseGameMasterBlocks(), Language.getInstance());
        if (!current.equals(context)) {
            cached = new TerminalCatalog(current);
            context = current;
        }
        return cached;
    }

    static void clear() {
        cached = null;
        context = null;
    }

    private TerminalCatalog(Context current) {
        CreativeModeTabs.tryRebuildTabContents(current.flags, current.operator, current.registries);
        for (var registered : SamidareContent.TABS.getEntries()) {
            var tab = registered.get();
            int category = categories.size();
            int icon = ICONS.indexOf(registered.getId().getPath().substring("tab_".length()));
            categories.add(new Category(tab.getDisplayName(), icon < 0 ? ALL_ICON : icon));
            for (ItemStack stack : tab.getDisplayItems()) {
                var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                var blockId = stack.getItem() instanceof BlockItem item ? BuiltInRegistries.BLOCK.getKey(item.getBlock()) : null;
                String id = itemId.getPath();
                // The catalogue also explains creative-only items such as coins and fortune results.
                // Checkout still requires an explicit price.
                var goods = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(Props.GOODS);
                Component title = goods == null ? stack.getHoverName() : stack.getHoverName().copy().append(" · ")
                        .append(Component.translatable("terminal.samidare.stock." + goods.getSerializedName()));
                String all = String.join(" ", itemId.toString(), blockId == null ? "" : blockId.toString(),
                        id.replace('_', ' '), title.getString(), goods == null ? "" : goods.getSerializedName(),
                        names.getOrDefault(stack.getDescriptionId(), ""), tab.getDisplayName().getString());
                if (id.startsWith("park_access_ramp") || id.equals("park_entrance_steps")) all += " 缓坡 坡道 斜坡 扶手 手すり slope ramp railing";
                items.add(new Entry(category, id, itemId, blockId, stack.copy(), goods, title, normalize(all)));
            }
        }
    }

    static final class Languages extends SimplePreparableReloadListener<Map<String, String>> implements net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener {
        @Override public net.minecraft.resources.ResourceLocation getFabricId() { return Terminals.id("terminal_index"); }
        @Override protected Map<String, String> prepare(ResourceManager resources, ProfilerFiller profiler) {
            return translations(resources);
        }

        @Override protected void apply(Map<String, String> prepared, ResourceManager resources, ProfilerFiller profiler) {
            names = prepared;
            clear();
            if (Minecraft.getInstance().screen instanceof TerminalScreen screen) screen.resourcesChanged();
        }
    }

    private static Map<String, String> translations(ResourceManager resources) {
        Map<String, String> result = new HashMap<>();
        for (String code : List.of("zh_cn", "ja_jp", "en_us")) {
            for (var source : resources.getResourceStack(Terminals.id("lang/" + code + ".json"))) {
                try (var input = source.open()) {
                    Language.loadFromJson(input, (key, text) -> result.merge(key, text, (a, b) -> a + " " + b));
                } catch (java.io.IOException | com.google.gson.JsonParseException error) {
                    com.mojang.logging.LogUtils.getLogger().warn("Cannot index Samidare terminal language {}", code, error);
                }
            }
        }
        return result;
    }

    List<Entry> find(String text, int category) {
        String raw = normalize(text).strip();
        String legacy = raw.startsWith("samidare:") ? raw.substring("samidare:".length()) : raw;
        String current = StreetKit.currentItemForOldId(legacy);
        String query = current == null ? raw : "samidare:" + current;
        var words = query.split("\\s+");
        var found = items.stream().filter(entry -> {
            if (category >= 0 && entry.category != category) return false;
            for (String word : words) if (!entry.index.contains(word)) return false;
            return true;
        });
        if (query.indexOf(':') >= 0) {
            found = found.sorted(Comparator.comparing(entry ->
                    !entry.displayId().toString().equals(query) && !entry.itemId.toString().equals(query)));
        }
        return found.toList();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }
}
