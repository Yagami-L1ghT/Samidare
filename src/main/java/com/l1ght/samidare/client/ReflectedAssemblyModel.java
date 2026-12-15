package com.l1ght.samidare.client;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.MultiBlock;
import com.google.common.collect.MapMaker;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Mirrors an individual cell in the same local plane used by MultiBlock's footprint. */
final class ReflectedAssemblyModel extends BakedModelWrapper<BakedModel> {
    private final BlockState originalState;
    private final Direction.Axis axis;
    private final Map<BakedQuad, BakedQuad> cache;

    private ReflectedAssemblyModel(BakedModel original, BlockState originalState, Map<BakedQuad, BakedQuad> cache) {
        super(original);
        this.originalState = originalState;
        axis = originalState.getValue(MultiBlock.FACING).getClockWise().getAxis();
        this.cache = cache;
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        // Share across part states, and don't pin quads from dynamic models or old reloads.
        Map<BakedQuad, BakedQuad> x = new MapMaker().weakKeys().makeMap();
        Map<BakedQuad, BakedQuad> z = new MapMaker().weakKeys().makeMap();
        var models = event.getModels();
        BuiltInRegistries.BLOCK.entrySet().forEach(entry -> {
            if (!entry.getKey().location().getNamespace().equals(Samidare.MOD_ID)) return;
            var block = entry.getValue();
            if (!block.defaultBlockState().hasProperty(MultiBlock.REFLECTED)) return;
            for (var reflected : block.getStateDefinition().getPossibleStates()) {
                if (!MultiBlock.reflected(reflected)) continue;
                var original = reflected.setValue(MultiBlock.REFLECTED, false);
                var baked = models.get(BlockModelShaper.stateToModelLocation(entry.getKey().location(), original));
                if (baked == null) continue;
                models.put(BlockModelShaper.stateToModelLocation(entry.getKey().location(), reflected),
                        new ReflectedAssemblyModel(baked, original,
                                original.getValue(MultiBlock.FACING).getAxis() == Direction.Axis.Z ? x : z));
            }
        });
    }

    private Direction reflect(Direction direction) {
        return direction != null && direction.getAxis() == axis ? direction.getOpposite() : direction;
    }

    private BakedQuad reflect(BakedQuad quad) {
        return cache.computeIfAbsent(quad, source -> {
            int[] from = source.getVertices(), vertices = from.clone();
            int stride = IQuadTransformer.STRIDE;
            int coordinate = IQuadTransformer.POSITION + (axis == Direction.Axis.X ? 0 : 2);
            int normalShift = axis == Direction.Axis.X ? 0 : 16;
            for (int i = 0; i < 4; i++) {
                // Reflection reverses winding. Reverse the record order as well so the outside still draws.
                int src = ((4 - i) & 3) * stride, dst = i * stride;
                System.arraycopy(from, src, vertices, dst, stride);
                vertices[dst + coordinate] = Float.floatToRawIntBits(1 - Float.intBitsToFloat(from[src + coordinate]));
                int packed = from[src + IQuadTransformer.NORMAL];
                int component = (byte) (packed >>> normalShift);
                vertices[dst + IQuadTransformer.NORMAL] = (packed & ~(0xff << normalShift))
                        | ((-component & 0xff) << normalShift);
            }
            return new BakedQuad(vertices, source.getTintIndex(), reflect(source.getDirection()), source.getSprite(),
                    source.isShade(), source.hasAmbientOcclusion());
        });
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
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return originalModel.getRenderTypes(originalState, random, data);
    }
}
