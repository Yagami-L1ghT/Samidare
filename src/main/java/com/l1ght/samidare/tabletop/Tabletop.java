package com.l1ght.samidare.tabletop;

import com.google.gson.Gson;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.SamidareContent;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Registry entries represent finishes, not combinations, page numbers or contents. */
public final class Tabletop {
    public static final TagKey<Block> SUPPORTS = TagKey.create(Registries.BLOCK, key("surface_supports"));
    public static final TagKey<Block> PLACEABLES = TagKey.create(Registries.BLOCK, key("surface_placeables"));
    public record View(String model, double[][] bounds) {
        public String modelPath() { return model.contains("/") ? model : "tabletop/"+model; }
    }
    public record Family(String id, String kind, String[] names, double top, List<View> views) {
        public boolean furniture() { return top > 0; }
        public boolean sign() { return kind.equals("table_number"); }
        private boolean school() { return view(0).model().startsWith("school/"); }
        public View view(int index) { return views.get(index); }
    }
    public static final Map<String, Family> FAMILIES;
    /** These accept only specific hangers / inserts, not arbitrary table decorations. */
    public static final Set<String> MOUNTS = Set.of("school_wall_hook","balcony_clothes_rack","towel_rail","toilet_roll_holder",
            "picture_rail","mop_bucket","induction_hob","glazed_cupboard","microwave_hutch");
    public static final Set<String> TABLES, PROPS;
    // These stay real blocks, retaining their original interaction, inventory, BE and light.
    public static final Set<String> DEVICES;
    private static final Set<String> LEGACY_DEVICES = Set.of("aero_aquarium", "aero_jellyfish_lamp", "desk_lamp", "fan_desk",
            "monitor", "television", "build_laptop", "vinyl_turntable", "konbini_register", "konbini_hot_case",
            "konbini_oden", "konbini_payment_terminal", "konbini_coffee_machine", "cafe_coffee_grinder",
            "cafe_pastry_case", "yakitori_charcoal_grill", "yakitori_sample_tray", "cafe_espresso_machine", "restaurant_food_display");
    public static final String SODA = "aero_soda_glass";
    static {
        var tables = new LinkedHashSet<>(List.of("coffee_table", "coffee_table_display", "kotatsu_table", "dining_table",
                "folding_table", "round_table", "office_desk", "meeting_table", "school_student_desk", "school_student_desk_storage",
                "school_lab_bench", "konbini_counter", "restaurant_bar_counter", "koban_reception_counter", "kitchen_base_cabinet",
                "genkan_shoe_cabinet", "park_table", "park_picnic_table", "laundry_folding_table", "aero_bar", "aero_bar_corner"));
        var devices = new TreeSet<>(LEGACY_DEVICES);
        com.l1ght.samidare.home.HomeCatalog.ALL.forEach((id, spec) -> {
            if (spec.table() && !MOUNTS.contains(id)) tables.add(id);
            if (spec.device()) devices.add(id);
        });
        com.l1ght.samidare.home.DistrictCatalog.ALL.forEach((id, entry) -> {
            if (entry.spec().table()) tables.add(id);
        });
        DEVICES = Collections.unmodifiableSet(devices);
        var props = new LinkedHashSet<>(devices);
        props.add(SODA);
        var families = new LinkedHashMap<String,Family>();
        tables.addAll(com.l1ght.samidare.school.SchoolCatalog.SURFACES);

        var gson = new Gson();
        for (String file : List.of("tabletop", "school_props", "home_props", "home_mounts", "district_props", "kitchen_props")) {
            try (var input = Objects.requireNonNull(Tabletop.class.getResourceAsStream("/assets/samidare/"+file+".json"));
                 var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                for (Family family : gson.fromJson(reader, Family[].class)) {
                    if (family.names.length != 4 || family.views.isEmpty() || families.put(family.id, family) != null)
                        throw new IllegalStateException("Bad tabletop family: " + family.id);
                    if (!family.kind.equals("mount_only")) (family.furniture() ? tables : props).add(family.id);
                }
            } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
        }
        FAMILIES = Collections.unmodifiableMap(families);
        TABLES = Collections.unmodifiableSet(tables);
        PROPS = Collections.unmodifiableSet(props);
    }
    public static ResourceLocation key(String path) { return ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, path); }
    public static String id(BlockState state) {
        var name = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return name.getNamespace().equals(Samidare.MOD_ID) ? name.getPath() : "";
    }
    public static boolean isTable(BlockState state) {
        if (!state.is(SUPPORTS)) return false;
        var id = id(state);
        return TABLES.contains(id) || MOUNTS.contains(id);
    }
    public static boolean isDevice(BlockState state) { return state.is(PLACEABLES) && DEVICES.contains(id(state)); }
    public static boolean isSmall(String id) { return PROPS.contains(id) && !DEVICES.contains(id); }
    public static boolean managed(String id) { return TABLES.contains(id) || PROPS.contains(id) || MOUNTS.contains(id); }
    public static void register() {
        for (var family : FAMILIES.values()) {
            if (!family.school() && !family.kind.equals("district") && !family.kind.equals("home") && !family.kind.equals("mount_only"))
                SamidareContent.registerBlock(family.id, () -> TableFurniture.make(family), "furniture");
        }
    }
    public static void registerDistrictProps() {
        for (var f : FAMILIES.values()) if (f.kind.equals("district"))
            SamidareContent.registerBlock(f.id, () -> TableFurniture.make(f), "commerce");
    }
    public static void registerHomeProps() {
        for (var f : FAMILIES.values()) if (f.kind.equals("home"))
            SamidareContent.registerBlock(f.id, () -> TableFurniture.make(f), "furniture");
    }
    public static void registerSchoolProps() {
        for (var family : FAMILIES.values()) if (family.school() && !family.kind.equals("mount_only"))
            SamidareContent.registerBlock(family.id, () -> TableFurniture.make(family), "schools");
    }
    public static void translations(int lang, BiConsumer<String,String> add) {
        for (var family : FAMILIES.values()) if (!family.kind.equals("mount_only")) add.accept("block.samidare."+family.id, family.names[lang]);
        String[][] text = {
                {"support", "【可作台面】在台面空位右键摆放", "【天板】空いた場所を右クリックして置く", "[Surface] Right-click a free spot to place décor", "【可作臺面】在臺面空位按右鍵擺放"},
                {"prop", "【可作摆件】可放在合适的台面上", "【卓上】対応する天板に置けます", "[Tabletop] Fits compatible surfaces", "【可作擺件】可放在合適的臺面上"},
                {"take", "左键单独取下，潜行空手右键旋转", "左クリックで回収、スニーク＋素手で右クリックで回転", "Left-click to pick up. Sneak + empty-hand use to rotate.", "左鍵單獨取下，潛行空手按右鍵旋轉"},
                {"toggle", "空手右键切换陈列", "素手で右クリックして表示を変更", "Use with an empty hand to change display.", "空手按右鍵切換陳列"},
                {"pages", "空手右键左侧或右侧翻页", "素手で左側・右側を右クリックしてめくる", "Use the left or right side to turn pages.", "空手按右鍵點左側或右側翻頁"},
                {"book", "点左右页翻页，点书脊合书，点封面展开", "左右でページ送り、背で閉じ、表紙で開く", "Use pages to flip, the spine to close, or the cover to open.", "點左右頁翻頁，點書脊合書，點封面展開"},
                {"number", "空手右键编辑桌号（1–2 位半角数字）", "素手で右クリックして番号を編集（半角数字1～2桁）", "Use with an empty hand to edit (1–2 digits, 0–9).", "空手按右鍵編輯桌號（1–2 位半形數字）"},
                {"edit", "桌号 · 只限一到两位数字 0–9", "テーブル番号 · 半角数字1～2桁", "Table number · one or two digits (0–9)", "桌號 · 只限一到兩位數字 0–9"},
                {"blocked", "这里放不下，换个位置试试", "ここには置けません", "Not enough clear space here.", "這裡放不下，換個位置試試"},
                {"drawer", "空手右键抽屉前板开合", "素手で引き出しの前面を右クリックして開閉", "Use the drawer front with an empty hand.", "空手按右鍵點抽屜前板開合"},
                {"shelf", "空手右键下层切换唱片陈列", "素手で下段を右クリックしてレコードの表示を変更", "Use the lower shelf to toggle record sleeves.", "空手按右鍵點下層切換唱片陳列"}
        };
        for (var line : text) add.accept("tooltip.samidare.tabletop."+line[0], line[lang+1]);
    }
    private Tabletop() {}
}
