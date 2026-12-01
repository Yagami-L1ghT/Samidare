package com.l1ght.samidare.registry;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.GardenTreeBlock;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public final class GardenTrees {
    public static final List<Spec> ALL = List.of(
            new Spec("sakura_spreading", "开张山樱", "山桜", "Spreading Cherry"),
            new Spec("sakura_weeping", "枝垂樱", "枝垂桜", "Weeping Cherry"),
            new Spec("japanese_maple", "日本红枫", "イロハモミジ", "Japanese Maple"),
            new Spec("ginkgo", "庭园银杏", "庭木のイチョウ", "Garden Ginkgo"),
            new Spec("black_pine", "庭园黑松", "庭木のクロマツ", "Garden Black Pine"),
            new Spec("sakura_spreading_mature", "成龄开张樱", "大きな山桜", "Mature Spreading Cherry"),
            new Spec("ginkgo_mature", "成龄银杏", "大きなイチョウ", "Mature Ginkgo"),
            new Spec("zelkova_mature", "成龄榉树", "大きなケヤキ", "Mature Japanese Zelkova"));

    public record Spec(String name, String zh, String ja, String en) {
        public String id() {
            return "garden_tree_" + name;
        }
    }

    static Map<String, List<GardenTreeBlock.Part>> loadParts() {
        String path = "/assets/samidare/garden_tree_parts.json";
        var stream = Samidare.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("Missing " + path);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, new TypeToken<Map<String, List<GardenTreeBlock.Part>>>() {}.getType());
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read " + path, failure);
        }
    }

    private GardenTrees() {}
}
