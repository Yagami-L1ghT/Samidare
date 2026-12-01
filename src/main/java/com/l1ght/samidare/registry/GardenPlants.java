package com.l1ght.samidare.registry;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.GardenPlantBlock;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;

public final class GardenPlants {
    public enum Kind { CLUMP, GROUNDCOVER, HEDGE, WALL_VINE, TRELLIS, STONE }

    public static final List<Integer> GROWTH_WEIGHTS = List.of(21, 16, 18, 16, 15, 14);

    public record Spec(String name, String zh, String ja, String en, Kind kind, double height) {
        public String id() {
            return "garden_" + name;
        }

        Block create(Properties properties) {
            if (kind == Kind.STONE) return new GardenPlantBlock(properties, 2, height);
            var plant = properties.mapColor(MapColor.PLANT).sound(SoundType.GRASS).noCollission().strength(.2f);
            return switch (kind) {
                case CLUMP -> new GardenPlantBlock(plant, 1, height);
                case GROUNDCOVER -> new GardenPlantBlock.Groundcover(plant, height);
                case HEDGE -> new GardenPlantBlock.Hedge(plant);
                case WALL_VINE -> new GardenPlantBlock.WallVine(plant, name.endsWith("_corner"));
                case TRELLIS -> new FacingBlock(plant.sound(SoundType.WOOD),
                        new double[]{0, 14, 0, 16, 16, 16}, new double[]{2, height, 3, 14, 14, 13});
                case STONE -> throw new IllegalStateException("The stone uses its own collision");
            };
        }
    }

    public static final List<Spec> ALL = List.of(
            new Spec("azalea", "杜鹃矮篱（纯叶）", "ツツジの生け垣（葉）", "Leafy Azalea Hedge", Kind.HEDGE, 8),
            new Spec("azalea_pink", "粉花杜鹃矮篱", "桃花ツツジの生け垣", "Pink Azalea Hedge", Kind.HEDGE, 8),
            new Spec("azalea_white", "白花杜鹃矮篱", "白花ツツジの生け垣", "White Azalea Hedge", Kind.HEDGE, 8),
            new Spec("holly_round", "修剪冬青", "玉仕立てのイヌツゲ", "Clipped Japanese Holly", Kind.CLUMP, 12.5),
            new Spec("holly_natural", "自然冬青", "自然樹形のイヌツゲ", "Natural Japanese Holly", Kind.CLUMP, 15.5),
            new Spec("camellia", "山茶", "ツバキ", "Camellia", Kind.CLUMP, 16),
            new Spec("hydrangea_blue", "蓝紫绣球", "青紫のアジサイ", "Blue Hydrangea", Kind.CLUMP, 12.5),
            new Spec("hydrangea_pink", "淡粉绣球", "淡い桃色のアジサイ", "Pink Hydrangea", Kind.CLUMP, 12.5),
            new Spec("hydrangea_white", "白花绣球", "白花のアジサイ", "White Hydrangea", Kind.CLUMP, 12.5),
            new Spec("nandina", "南天", "ナンテン", "Nandina", Kind.CLUMP, 16),
            new Spec("mondo_grass", "麦冬", "ジャノヒゲ", "Mondo Grass", Kind.GROUNDCOVER, 6.25),
            new Spec("fern", "庭园蕨", "庭のシダ", "Garden Fern", Kind.GROUNDCOVER, 9.5),
            new Spec("mossy_stone", "苔石", "苔むした庭石", "Mossy Garden Stone", Kind.STONE, 4.65),
            new Spec("susuki", "芒草", "ススキ", "Susuki Grass", Kind.GROUNDCOVER, 16),
            new Spec("wall_vine_root", "贴墙攀藤（根段）", "壁面のツタ（根元）", "Wall Ivy Base", Kind.WALL_VINE, 16),
            new Spec("wall_vine_middle", "贴墙攀藤（中段）", "壁面のツタ（中間）", "Wall Ivy Runner", Kind.WALL_VINE, 16),
            new Spec("wall_vine_tip", "贴墙攀藤（末端）", "壁面のツタ（先端）", "Wall Ivy Tip", Kind.WALL_VINE, 16),
            new Spec("wall_vine_corner", "贴墙攀藤（转角）", "壁面のツタ（入隅）", "Wall Ivy Corner", Kind.WALL_VINE, 16),
            new Spec("wisteria_leaf", "藤架紫藤（纯叶）", "藤棚（葉）", "Leafy Wisteria Trellis", Kind.TRELLIS, 4),
            new Spec("wisteria_flower", "藤架紫藤（开花）", "藤棚（花）", "Flowering Wisteria Trellis", Kind.TRELLIS, 2.75));

    private GardenPlants() {}
}
