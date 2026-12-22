package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.client.sra.RenderBudget;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import com.l1ght.samidare.client.model.SceneLayers;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import com.l1ght.samidare.client.model.Quad261;
import net.neoforged.neoforge.model.data.ModelData;

/** Mirrors an individual cell in the same local plane used by MultiBlock's footprint. */
final class ReflectedAssemblyModel extends SceneDecorator<SceneModel> {
    private final BlockState originalState;
    private final Direction.Axis axis;
    private final QuadCopies cache;

    private ReflectedAssemblyModel(SceneModel original, BlockState originalState, QuadCopies cache) {
        super(original);
        this.originalState = originalState;
        axis = originalState.getValue(MultiBlock.FACING).getClockWise().getAxis();
        this.cache = cache;
    }

    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        // Share across part states, and don't pin quads from dynamic models or old reloads.
        var x = new QuadCopies(RenderBudget.REFLECTED_FACES_PER_AXIS);
        var z = new QuadCopies(RenderBudget.REFLECTED_FACES_PER_AXIS);
        var models = event.getModels();
        BuiltInRegistries.BLOCK.entrySet().forEach(entry -> {
            if (!entry.getKey().identifier().getNamespace().equals(Samidare.MOD_ID)) return;
            var block = entry.getValue();
            if (!block.defaultBlockState().hasProperty(MultiBlock.REFLECTED)) return;
            for (var reflected : block.getStateDefinition().getPossibleStates()) {
                if (!MultiBlock.reflected(reflected)) continue;
                var original = reflected.setValue(MultiBlock.REFLECTED, false);
                var baked = models.get(ModelIdentifier.stateToModelLocation(entry.getKey().identifier(), original));
                if (baked == null) continue;
                models.put(ModelIdentifier.stateToModelLocation(entry.getKey().identifier(), reflected),
                        new ReflectedAssemblyModel(baked, original,
                                original.getValue(MultiBlock.FACING).getAxis() == Direction.Axis.Z ? x : z));
            }
        });
    }

    private Direction reflect(Direction direction) {
        return direction != null && direction.getAxis() == axis ? direction.getOpposite() : direction;
    }

    private BakedQuad reflect(BakedQuad source) {
        var cached = cache.get(source);
        if (cached != null) return cached;
        int[] from = com.l1ght.samidare.client.model.Quad261.unpack(source), vertices = from.clone();
        int stride = Quad261.STRIDE;
        int coordinate = Quad261.POSITION + (axis == Direction.Axis.X ? 0 : 2);
        int normalShift = axis == Direction.Axis.X ? 0 : 16;
        for (int i = 0; i < 4; i++) {
            // Reflection reverses winding. Reverse the record order as well so the outside still draws.
            int src = ((4 - i) & 3) * stride, dst = i * stride;
            System.arraycopy(from, src, vertices, dst, stride);
            vertices[dst + coordinate] = Float.floatToRawIntBits(1 - Float.intBitsToFloat(from[src + coordinate]));
            int packed = from[src + Quad261.NORMAL];
            int component = (byte) (packed >>> normalShift);
            vertices[dst + Quad261.NORMAL] = (packed & ~(0xff << normalShift))
                    | ((-component & 0xff) << normalShift);
        }
        var copy = com.l1ght.samidare.client.model.Quad261.bake(source, vertices, source.materialInfo().tintIndex(), reflect(source.direction()), source.materialInfo().sprite(),
                source.materialInfo().shade(), source.materialInfo().ambientOcclusion());
        cache.put(source, copy);
        return copy;
    }

    private List<BakedQuad> reflectAll(List<BakedQuad> faces) {
        if (faces.isEmpty()) return List.of();
        if (faces.size() == 1) return List.of(reflect(faces.get(0)));
        var result = new BakedQuad[faces.size()];
        for (int i = 0; i < result.length; i++) result[i] = reflect(faces.get(i));
        return List.of(result);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return reflectAll(originalModel.getQuads(originalState, reflect(side), random));
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        return reflectAll(originalModel.getQuads(originalState, reflect(side), random, data, type));
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        return originalModel.getModelData(level, pos, originalState, incoming);
    }

    @Override
    public SceneLayers getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return originalModel.getRenderTypes(originalState, random, data);
    }
}
