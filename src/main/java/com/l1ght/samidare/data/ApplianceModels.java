package com.l1ght.samidare.data;

import com.google.gson.JsonObject;
import com.l1ght.samidare.block.BathtubBlock;
import com.l1ght.samidare.block.FanBlock;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.PlanarMultiBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.konbini.CounterBlock;
import com.l1ght.samidare.registry.ExportedBlocks;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class ApplianceModels {
    private static final Set<String> IDS = Set.of("kitchen_base_cabinet", "kitchen_sink", "kitchen_sink_double", "kitchen_stove",
            "bathtub", "bathroom_vanity", "shower_fixture", "toilet", "toilet_plain", "toilet_wall", "refrigerator",
            "washing_machine", "fan_desk", "fan_floor", "fan_wall", "air_conditioner_outdoor");

    static boolean includes(String id) {
        return IDS.contains(id);
    }

    static Direction modelFacing(String id, BlockState state) {
        return id.equals("kitchen_base_cabinet") ? CounterBlock.modelFacing(state) : state.getValue(FacingBlock.FACING);
    }

    static String select(String id, BlockState state) {
        if (id.equals("bathtub")) {
            int x = state.getValue(PlanarMultiBlock.X);
            return x > 1 || state.getValue(PlanarMultiBlock.Z) != 0 ? null
                    : "bathtub_c" + x + (state.getValue(BathtubBlock.FILLED) ? "_filled" : "_empty");
        }
        boolean open = state.getValue(BlockStateProperties.OPEN);
        if (id.equals("kitchen_base_cabinet")) {
            var shape = state.getValue(Props.CONN6);
            String suffix = shape.linear() ? shape.getSerializedName() : shape.outer() ? "outer" : "inner";
            return id + "_" + suffix + (open && (shape.linear() || shape.outer()) ? "_open" : "");
        }
        String active = state.getValue(BlockStateProperties.LIT) ? "_active" : "";
        if (id.equals("bathroom_vanity") || id.equals("refrigerator")) {
            int row = MultiBlock.rowOf(state);
            if (row > 1) return null;
            return id + "_r" + row + (id.equals("refrigerator") && open ? "_open" : "") + active;
        }
        if (id.startsWith("toilet")) return id + (open ? "_open" : "") + active;
        if (id.equals("washing_machine") && open) return id + "_open";
        if (FanBlock.Outdoor.onPlinth(state)) return id + active + FanBlock.Outdoor.PLINTH_MODEL_SUFFIX;
        return id + active;
    }

    static JsonObject item(ModelAdaptations art, ExportedBlocks.Asset asset) {
        var models = new ArrayList<JsonObject>();
        var offsets = new ArrayList<float[]>();
        if (asset.id().equals("bathtub")) {
            for (var cell : ExportedBlocks.footprint(asset)) {
                models.add(art.load(ModelAdaptations.model("block/appliance/bathtub_c" + cell.x() + "_filled")));
                offsets.add(new float[]{16 * cell.x(), 0, 16 * cell.z()});
            }
        } else {
            for (int row = 0; row < asset.height(); row++) {
                models.add(art.load(ModelAdaptations.model("block/appliance/" + asset.model() + "_r" + row)));
                offsets.add(new float[]{0, 16 * row, 0});
            }
        }
        return ModelAdaptations.modelItem(models, offsets, 1f / Math.max(asset.width(), asset.height()));
    }

    private ApplianceModels() {}
}
