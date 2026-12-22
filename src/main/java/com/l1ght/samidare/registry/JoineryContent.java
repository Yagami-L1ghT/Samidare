package com.l1ght.samidare.registry;

import com.google.gson.Gson;
import com.l1ght.samidare.block.JoineryDoorBlock;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class JoineryContent {
    public record Spec(String id, int width, String tab, ParkAssets.Label name, ParkAssets.Label detail,
                       String traditional, String traditionalDetail, double[][][] closed, double[][][] open) {}

    public static final String FOLDER = "joinery";
    public static final List<Spec> ALL = load();

    public static void register() {
        for (var spec : ALL) {
            SamidareContent.registerBlock(spec.id(), () -> new JoineryDoorBlock(com.l1ght.samidare.port.RegistryKeys.block()
                    .mapColor(MapColor.WOOD).sound(SoundType.WOOD).strength(1.5f, 6)
                    .noOcclusion().isViewBlocking((state, level, pos) -> false), spec), spec.tab());
        }
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        for (var spec : ALL) {
            add.accept("block.samidare." + spec.id(), language == 3 ? spec.traditional() : spec.name().localized(language));
            add.accept("tooltip.samidare.joinery." + spec.id(),
                    language == 3 ? spec.traditionalDetail() : spec.detail().localized(language));
        }
        add.accept("tooltip.samidare.joinery.use", switch (language) {
            case 0 -> "空手右键：开／关";
            case 1 -> "素手で右クリック：開閉";
            case 3 -> "空手右鍵：開／關";
            default -> "Right-click with an empty hand to open/close.";
        });
    }

    private static List<Spec> load() {
        var resource = JoineryContent.class.getResourceAsStream("/assets/samidare/joinery.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(resource, "joinery.json"), StandardCharsets.UTF_8)) {
            List<Spec> specs = List.of(new Gson().fromJson(reader, Spec[].class));
            for (var spec : specs) {
                if (spec.width() < 2 || spec.width() > 3 || spec.open().length != spec.width() * 2
                        || spec.closed().length != spec.open().length) {
                    throw new IllegalStateException("Invalid joinery part grid for " + spec.id());
                }
            }
            return specs;
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read joinery fixture sizes", failure);
        }
    }

    private JoineryContent() {}
}
