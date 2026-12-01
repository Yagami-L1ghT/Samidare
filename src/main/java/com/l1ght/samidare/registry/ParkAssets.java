package com.l1ght.samidare.registry;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.l1ght.samidare.Samidare;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public final class ParkAssets {
    public enum Rail { NONE, LOWER, UPPER, TILED, MESH_STRAIGHT, MESH_CORNER, MESH_BRACE }

    public record Label(String zh, String ja, String en) {
        public String localized(int language) {
            return switch (language) {
                case 0 -> zh;
                case 1 -> ja;
                default -> en;
            };
        }
    }

    public record Part(int x, int y, int z, String model, double[][] boxes) {
        public BlockPos offset(Direction facing) {
            Direction right = facing.getClockWise();
            return new BlockPos(x * right.getStepX() - z * facing.getStepX(), y,
                    x * right.getStepZ() - z * facing.getStepZ());
        }
    }

    public record Form(int anchorY, Rail rail, boolean tip, String item, List<Part> parts) {}

    public record Assembly(String id, Label name, String folder, int module, boolean grounded, List<Form> forms) {
        public String inventoryModel() {
            return forms.getFirst().item();
        }

        public boolean column() {
            return id.endsWith("_plinth") || id.endsWith("_pillar") || id.endsWith("_nuki_cross") || id.endsWith("_pillar_top");
        }
    }

    public record Fitting(String id, Label name, boolean planter, double[][] boxes) {}

    private static final String[][] TORII = {
            {"plinth", "柱脚", "柱脚", "Plinth"},
            {"pillar", "直柱", "柱身", "Pillar"},
            {"nuki_cross", "十字连接柱", "貫付き柱", "Cross Post"},
            {"nuki_tip", "外挑小角", "貫の端", "Nuki End"},
            {"beam", "横梁直段", "横木の直線部", "Straight Beam"},
            {"kasagi", "普通上梁", "笠木（瓦なし）", "Plain Upper Lintel"},
            {"pillar_top", "T字柱顶", "笠木付き柱頭", "Lintel and Post"},
            {"upswept_tip", "反翘大角", "反り上がり端", "Upswept End"},
            {"roof_kasagi", "覆瓦上梁", "瓦屋根の笠木", "Tiled Lintel"},
            {"roof_pillar_top", "覆瓦T字柱顶", "瓦屋根の柱頭", "Tiled Lintel and Post"},
            {"roof_upswept_tip", "覆瓦反翘大角", "瓦屋根の反り端", "Tiled Upswept End"},
            {"plaque_nuki", "匾额下贯", "額束付き貫", "Plaque Support Beam"},
            {"plaque_kasagi", "匾额上梁", "額付き笠木", "Plaque Lintel"}
    };

    public static final List<Assembly> ASSEMBLIES = loadAssemblies();
    public static final List<Fitting> FITTINGS = loadFittings();

    private static List<Assembly> loadAssemblies() {
        Map<String, Form> models = load("park_assemblies.json", new TypeToken<>() {});
        List<Assembly> out = new ArrayList<>();
        for (int size : new int[]{1, 3}) {
            for (boolean stone : new boolean[]{false, true}) {
                String prefix = "torii_" + (size == 1 ? "small_" : "large_") + (stone ? "stone_" : "");
                String zh = (size == 1 ? "小型" : "大型") + (stone ? "石造鸟居" : "朱红鸟居");
                String ja = (size == 1 ? "小型" : "大型") + (stone ? "石鳥居" : "朱鳥居");
                String en = (size == 1 ? "Small " : "Large ") + (stone ? "Stone Torii " : "Vermilion Torii ");
                for (String[] part : TORII) {
                    String id = prefix + part[0];
                    List<Form> forms = part[0].equals("beam") ? List.of(form(models, prefix + "nuki"), form(models, prefix + "kasagi"))
                            : List.of(form(models, id));
                    out.add(new Assembly(id, new Label(zh + "·" + part[1], ja + "・" + part[2], en + part[3]),
                            "torii", size, false, forms));
                }
            }
        }
        for (String[] entry : new String[][]{
                {"safety", "橙黄黑施工网栏", "黄橙・黒の工事フェンス", "Safety Construction Fence"},
                {"green", "纯绿施工网栏", "緑の工事フェンス", "Green Construction Fence"},
                {"corner", "橙黄黑施工网栏转角", "黄橙・黒の工事フェンス角", "Safety Construction Fence Corner"},
                {"green_corner", "纯绿施工网栏转角", "緑の工事フェンス角", "Green Construction Fence Corner"},
                {"end_brace", "橙黄黑施工网栏端撑", "黄橙・黒の工事フェンス控え", "Safety Construction Fence Brace"},
                {"green_end_brace", "纯绿施工网栏端撑", "緑の工事フェンス控え", "Green Construction Fence Brace"}}) {
            String id = "construction_mesh_" + entry[0];
            out.add(new Assembly(id, new Label(entry[1], entry[2], entry[3]), "construction_mesh", 1, true,
                    List.of(form(models, id))));
        }
        return List.copyOf(out);
    }

    private static Form form(Map<String, Form> forms, String id) {
        return Objects.requireNonNull(forms.get(id), "Missing park model layout " + id);
    }

    private static List<Fitting> loadFittings() {
        Map<String, double[][]> shapes = load("park_fitting_shapes.json", new TypeToken<>() {});
        List<Fitting> out = new ArrayList<>();
        for (String[] material : new String[][]{{"concrete", "清水混凝土", "打放しコンクリート", "Fair-Faced Concrete"},
                {"sleeper", "防腐木枕", "木枕木", "Timber Sleeper"}, {"granite", "灰御影石", "御影石", "Granite"}}) {
            for (String[] shape : new String[][]{{"straight", "直段", "直線", "Straight"}, {"inner", "内角", "入隅", "Inner Corner"},
                    {"outer", "外角", "出隅", "Outer Corner"}, {"end_left", "左端", "左端", "Left End"}, {"end", "右端", "右端", "Right End"}}) {
                String id = "garden_edging_" + material[0] + "_" + shape[0];
                out.add(fitting(shapes, id, new Label(material[1] + "花坛边（" + shape[1] + "）", material[2] + "の花壇縁（"
                        + shape[2] + "）", material[3] + " Planter Edging (" + shape[3] + ")"), false));
            }
        }
        for (String[] material : new String[][]{{"concrete", "清水混凝土", "打放しコンクリート", "Fair-Faced Concrete"},
                {"aggregate", "洗出石", "洗い出し", "Exposed Aggregate"}}) {
            for (String[] shape : new String[][]{{"trough", "长花槽", "長角プランター", "Planter Trough"},
                    {"pot", "八角花钵", "八角植木鉢", "Octagonal Planter"}}) {
                String id = "garden_" + shape[0] + "_" + material[0];
                out.add(fitting(shapes, id, new Label(material[1] + shape[1], material[2] + "の" + shape[2],
                        material[3] + " " + shape[3]), true));
            }
        }
        for (String[] entry : new String[][]{{"planting_soil", "花坛种植土", "花壇の植栽土", "Planter Soil"},
                {"tree_pit_open", "开口树池", "開口のある植樹桝", "Open Tree Pit"},
                {"tree_support_double_stake", "双木柱托树架", "二脚鳥居型支柱", "Double Tree Stake"},
                {"tree_support_bamboo", "竹制托树架", "竹の樹木支柱", "Bamboo Tree Support"}}) {
            out.add(fitting(shapes, "garden_" + entry[0], new Label(entry[1], entry[2], entry[3]), false));
        }
        return List.copyOf(out);
    }

    private static Fitting fitting(Map<String, double[][]> layouts, String id, Label name, boolean planter) {
        return new Fitting(id, name, planter, Objects.requireNonNull(layouts.get(id), "Missing garden shape " + id));
    }

    private static <T> T load(String name, TypeToken<T> type) {
        var source = Objects.requireNonNull(Samidare.class.getResourceAsStream("/assets/samidare/" + name), name);
        try (var reader = new InputStreamReader(source, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, type);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read " + name, failure);
        }
    }

    private ParkAssets() {}
}
