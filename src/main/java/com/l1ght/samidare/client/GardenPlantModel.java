package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.GardenPlantBlock;
import com.l1ght.samidare.registry.GardenPlants;
import com.mojang.math.Transformation;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.joml.Vector3f;

final class GardenPlantModel extends BakedModelWrapper<BakedModel> {
    private static final Set<String> ROOTED = GardenPlants.ALL.stream().filter(spec -> switch (spec.kind()) {
        case CLUMP, GROUNDCOVER, HEDGE -> true;
        default -> false;
    }).map(GardenPlants.Spec::id).collect(Collectors.toUnmodifiableSet());
    private static final ModelProperty<Placement> PLACEMENT = new ModelProperty<>();
    private final Map<ShiftedQuad, BakedQuad> shifted;

    private GardenPlantModel(BakedModel original, Map<ShiftedQuad, BakedQuad> shifted) {
        super(original);
        this.shifted = shifted;
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<ShiftedQuad, BakedQuad> shifted = new ConcurrentHashMap<>();
        event.getModels().replaceAll((id, model) -> id.getNamespace().equals(Samidare.MOD_ID)
                && ROOTED.contains(id.getPath()) && !(id instanceof net.minecraft.client.resources.model.ModelResourceLocation location && location.getVariant().equals("inventory"))
                ? new GardenPlantModel(model, shifted) : model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        double offset = GardenPlantBlock.plantOffset(level, pos);
        BlockState fitted = state;
        if (state.getBlock() instanceof GardenPlantBlock.Groundcover) {
            if (offset != GardenPlantBlock.plantOffset(level, pos.east())) fitted = fitted.setValue(GardenPlantBlock.Groundcover.EAST, false);
            if (offset != GardenPlantBlock.plantOffset(level, pos.south())) fitted = fitted.setValue(GardenPlantBlock.Groundcover.SOUTH, false);
        }
        ModelData base = super.getModelData(level, pos, fitted, data);
        return fitted == state && offset == 0 ? base : base.derive().with(PLACEMENT, new Placement(fitted, offset)).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
        Placement placement = data.get(PLACEMENT);
        if (placement == null) return super.getQuads(state, side, random, data, renderType);
        List<BakedQuad> source = super.getQuads(placement.state(), side, random, data, renderType);
        if (source.isEmpty() || placement.offset() == 0) return source;
        return source.stream().map(quad -> shifted.computeIfAbsent(new ShiftedQuad(quad, placement.offset()), key ->
                QuadTransformers.applying(new Transformation(new Vector3f(0, (float) key.offset(), 0), null, null, null))
                        .process(key.quad()))).toList();
    }

    private record Placement(BlockState state, double offset) {}
    private record ShiftedQuad(BakedQuad quad, double offset) {}
}
