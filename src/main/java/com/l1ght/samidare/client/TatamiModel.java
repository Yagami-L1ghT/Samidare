package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** A bordered mat spans two cells. An unmatched end keeps its complete binding. */
final class TatamiModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> HALF = new ModelProperty<>();
    private static final Direction[] PARTNER = {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH};
    private final BakedModel[] halves;

    private TatamiModel(BakedModel original, BakedModel[] halves) {
        super(original);
        this.halves = halves;
    }

    private static ModelResourceLocation half(Direction openEdge) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID,
                "block/home/tatami_join_" + openEdge.getName()));
    }

    static void register(ModelEvent.RegisterAdditional event) {
        for (Direction d : PARTNER) event.register(half(d));
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        BakedModel[] halves = new BakedModel[4];
        for (int i = 0; i < 4; ++i) {
            halves[i] = event.getModels().get(half(PARTNER[i]));
            if (halves[i] == null) return;
        }
        event.getModels().replaceAll((key, model) -> key.id().getNamespace().equals(Samidare.MOD_ID)
                && key.id().getPath().equals("tatami_floor_border") && !key.variant().equals("inventory")
                ? new TatamiModel(model, halves) : model);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        // East and north both increment the diagonal index. Pairs are reciprocal even across chunk edges.
        int index = (pos.getX() - pos.getZ()) & 3;
        ModelData base = super.getModelData(level, pos, state, data);
        if (!level.getBlockState(pos.relative(PARTNER[index])).is(state.getBlock())) return base;
        return base.derive().with(HALF, index).build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        Integer index = data.get(HALF);
        return index == null ? super.getQuads(state, side, random, data, layer)
                : halves[index].getQuads(state, side, random, data, layer);
    }
}
