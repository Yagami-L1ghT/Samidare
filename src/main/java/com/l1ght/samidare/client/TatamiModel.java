package com.l1ght.samidare.client;

import com.l1ght.samidare.client.model.*;
import com.l1ght.samidare.Samidare;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.SceneQuad;
import com.l1ght.samidare.client.model.SceneModel;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/** A bordered mat spans two cells. An unmatched end keeps its complete binding. */
final class TatamiModel extends BakedModelWrapper<SceneModel> {
    private static final ModelProperty<Integer> HALF = new ModelProperty<>();
    private static final Direction[] PARTNER = {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH};
    private final SceneModel[] halves;

    private TatamiModel(SceneModel original, SceneModel[] halves) {
        super(original);
        this.halves = halves;
    }

    private static ModelIdentifier half(Direction openEdge) {
        return ModelEvent.standalone(Identifier.fromNamespaceAndPath(Samidare.MOD_ID,
                "block/home/tatami_join_" + openEdge.getName()));
    }

    static void register(ModelEvent.RegisterAdditional event) {
        for (Direction d : PARTNER) event.register(half(d));
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        SceneModel[] halves = new SceneModel[4];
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
    public List<SceneQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        Integer index = data.get(HALF);
        return index == null ? super.getQuads(state, side, random, data, layer)
                : LayeredModel.quads(halves[index], state, side, random, data, layer);
    }
}
