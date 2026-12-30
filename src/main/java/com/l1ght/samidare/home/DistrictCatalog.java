package com.l1ght.samidare.home;

import com.google.gson.Gson;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.tabletop.Tabletop;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiConsumer;

/** Server and client share the small layout contract, never the render assets. */
public final class DistrictCatalog {
    public record Entry(
            HomeCatalog.Spec spec, int light, String link, double[] surface, String action) {
        int maxX() {
            int x = 0;
            for (var c : spec.modes()[0].cells()) x = Math.max(x, c[0]);
            return x;
        }

        void verify() {
            var modes = spec.modes();
            if (!spec.id().startsWith("district_")
                    || spec.names().length != 4
                    || light < 0
                    || light > 15
                    || modes.length != (switch (action) {
                        case "fixed" -> 1;
                        case "hooks" -> ToolRail.MODES;
                        case "fridge" -> 3;
                        default -> 2;
                    })
                    || spec.table() != (surface != null))
                throw new IllegalArgumentException(spec.id());
            // One immutable footprint: changing an appearance can never insert or delete a block.
            var base = modes[0].cells();
            for (var m : modes) {
                if (m.cells().length != base.length) throw new IllegalArgumentException(spec.id());
                for (int i = 0; i < base.length; i++) {
                    var c = m.cells()[i];
                    if (c.length != 4
                            || !Arrays.equals(c, 0, 3, base[i], 0, 3)
                            || c[3] < 0
                            || c[3] >= spec.shapes().length)
                        throw new IllegalArgumentException(spec.id() + ":" + i);
                }
            }
        }
    }

    public static final Map<String, Entry> ALL;

    static {
        var entries = new LinkedHashMap<String, Entry>();
        for (String file : List.of("district", "kitchen")) try (var in =
                        Objects.requireNonNull(
                                DistrictCatalog.class.getResourceAsStream(
                                        "/assets/samidare/" + file + ".json"));
                var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var e : new Gson().fromJson(reader, Entry[].class)) {
                e.verify();
                if (entries.put(e.spec().id(), e) != null)
                    throw new IllegalArgumentException(e.spec().id());
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        ALL = Collections.unmodifiableMap(entries);
    }

    public static void register() {
        ALL.forEach((id, e) -> SamidareContent.registerBlock(id, e.spec()::make, e.spec().tab()));
        Tabletop.registerDistrictProps();
        BrothKettle.register();
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        add.accept("block.samidare.broth_kettle", new String[]{"超大汤桶", "寸胴鍋", "Stock Kettle", "超大湯桶"}[language]);
        add.accept("item.samidare.ramen_stock", new String[]{"高汤", "スープ", "Soup Stock", "高湯"}[language]);
        ALL.forEach((id, e) -> add.accept("block.samidare." + id, e.spec().names()[language]));
        add.accept("home.samidare.district.switch", new String[] {"空手右键切换状态", "素手で右クリックして切り替え", "Right-click with an empty hand to toggle.", "空手右鍵切換狀態"}[language]);
        add.accept("home.samidare.district.transom", new String[] {"空手右键开关气窗，潜行右键切换整组位置：居中 → 靠外 → 靠内", "素手で右クリックして欄間窓を開閉。スニークしながら右クリックで窓枠の位置を中央 → 外側 → 内側に切り替えます。", "Right-click with an empty hand to open or close. Sneak + right-click to move the frame: center → outside → inside.", "空手右鍵開關氣窗，潛行右鍵切換整組位置：居中 → 靠外 → 靠內"}[language]);
        add.accept("home.samidare.district.linked", new String[] {"空手右键切换，潜行时联动相邻同组设备", "素手で右クリック。スニーク中は隣接する同系統の設備も連動", "Right-click empty-handed. Sneak to toggle linked neighbors.", "空手右鍵切換，潛行時連動相鄰同組設備"}[language]);
        add.accept("home.samidare.district.seat", new String[] {"空手右键入座，潜行右键切换座椅状态", "素手で右クリックして座る。スニーク中は座席を切り替え", "Right-click empty-handed to sit. Sneak to change the seat.", "空手右鍵入座，潛行右鍵切換座椅狀態"}[language]);
        add.accept("home.samidare.district.travel", new String[] {"空手右键切换整段扶梯：上行、下行、停止", "素手で右クリック：上り・下り・停止を切り替え", "Right-click empty-handed to cycle up, down and stop.", "空手右鍵切換整段扶梯：上行、下行、停止"}[language]);
        add.accept("home.samidare.district.fridge", new String[] {"空手右键单独开关一扇门，门前需留空", "素手で右クリックすると扉を一枚ずつ開閉。手前に空間が必要です。", "Right-click one door with an empty hand. Leave room for it to open.", "空手右鍵單獨開關一扇門，門前需留空"}[language]);
        add.accept("home.samidare.district.hooks", new String[] {"对准挂钩右键挂锅铲或大汤勺，空手右键取下", "フックにフライ返しやお玉を右クリックで掛け、素手で外せます。", "Right-click a hook with a spatula or ladle. Empty hand to take it back.", "對準掛鉤右鍵掛鍋鏟或大湯勺，空手右鍵取下"}[language]);
        add.accept("home.samidare.district.range", new String[] {"【专用灶位】仅限一口平底锅或炒锅", "【専用コンロ】フライパンか中華鍋を一つだけ置けます", "Burner: one frying pan or wok only.", "【專用爐位】僅限一口平底鍋或炒鍋"}[language]);
        add.accept("home.samidare.district.stock", new String[] {"加一桶水，放入生鸡肉、生猪肉或生牛肉", "水を入れ、生の鶏肉・豚肉・牛肉のいずれかを加える", "Add a water bucket, then raw chicken, pork or beef.", "加一桶水，放入生雞肉、生豬肉或生牛肉"}[language]);
        add.accept("home.samidare.district.servings", new String[] {"空碗右键盛汤，每锅三碗", "空のボウルで右クリック。一鍋で三杯分", "Right-click with a bowl. Three servings per pot.", "空碗右鍵盛湯，每鍋三碗"}[language]);
        add.accept("home.samidare.escalator.up", new String[] {"扶梯 · 上行", "エスカレーター · 上り", "Escalator · Up", "扶梯 · 上行"}[language]);
        add.accept("home.samidare.escalator.down", new String[] {"扶梯 · 下行", "エスカレーター · 下り", "Escalator · Down", "扶梯 · 下行"}[language]);
        add.accept("home.samidare.escalator.stopped", new String[] {"扶梯 · 停止", "エスカレーター · 停止", "Escalator · Stopped", "扶梯 · 停止"}[language]);
        add.accept("home.samidare.escalator.incomplete", new String[] {"请检查扶梯是否完整、已加载，且不超过 64 段", "全区間が揃い、読み込まれているか確認してください（最大64区間）", "Check that all sections are in place and loaded (maximum 64).", "請檢查扶梯是否完整、已載入，且不超過 64 段"}[language]);
    }

    private DistrictCatalog() {}
}
