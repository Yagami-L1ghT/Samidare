package com.l1ght.samidare.client;

import static com.l1ght.samidare.client.model.Quad261.POSITION;
import static com.l1ght.samidare.client.model.Quad261.STRIDE;
import static com.l1ght.samidare.client.model.Quad261.UV0;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.AuroraPaneBlock;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

final class AeroGlassModel extends SceneDecorator<SceneModel> {
    private static final ModelProperty<GlassSurface> SURFACE = new ModelProperty<>();
    private static final ModelIdentifier JOINED_BRICK = ModelIdentifier.standalone(
            Identifier.fromNamespaceAndPath(Samidare.MOD_ID,
                    "block/heisei_futurism/cube/aero_jelly_glass_brick_joined"));

    private final SceneModel joinedBrick;
    private final float brickUpperV;
    private final float brickLowerV;

    private record GlassSurface(float[] gradient, BlockState above, BlockState below) {}

    private AeroGlassModel(SceneModel original, SceneModel joinedBrick, BakedQuad sample) {
        super(original);
        this.joinedBrick = joinedBrick;
        brickUpperV = sample == null ? 0 : uvBound(com.l1ght.samidare.client.model.Quad261.unpack(sample), true);
        brickLowerV = sample == null ? 0 : uvBound(com.l1ght.samidare.client.model.Quad261.unpack(sample), false);
    }

    static void registerModels(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        event.register(JOINED_BRICK);
    }

    static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        SceneModel joinedBrick = event.getModels().get(JOINED_BRICK);
        List<BakedQuad> north = joinedBrick == null ? List.of()
                : joinedBrick.getQuads(null, Direction.NORTH, RandomSource.create(0), ModelData.EMPTY, null);
        event.getModels().replaceAll((id, model) -> {
            if (!id.id().getNamespace().equals(Samidare.MOD_ID) || id.variant().equals("inventory")) return model;
            String name = id.id().getPath();
            if (SamidareContent.AURORA_GLASS.contains(name)) return new AeroGlassModel(model, null, null);
            if (name.equals("aero_jelly_glass_brick") && north.size() == 1) {
                return new AeroGlassModel(model, joinedBrick, north.getFirst());
            }
            return model;
        });
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var probe = new BlockPos.MutableBlockPos();
        if (joinedBrick != null) {
            boolean joined = false;
            for (Direction side : Direction.values()) {
                if (level.getBlockState(probe.setWithOffset(pos, side)).is(state.getBlock())) {
                    joined = true;
                    break;
                }
            }
            if (!joined) return data;
            float[] gradient = new float[8];
            for (int dz = 0; dz <= 1; dz++) {
                for (int dx = 0; dx <= 1; dx++) {
                    sampleRamp(level, state, pos.offset(dx, 0, dz), -1, -1, probe, gradient, dx + 2 * dz);
                }
            }
            return data.derive().with(SURFACE, new GlassSurface(gradient, null, null)).build();
        }

        float[] gradient = new float[10];
        sampleRamp(level, state, pos, 0, 0, probe, gradient, 0);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side))) {
                // An arm's far edge is shared by these two columns, regardless of which side is meshed first.
                sampleRamp(level, state, pos, side.getStepX(), side.getStepZ(), probe, gradient, side.get2DDataValue() + 1);
            }
        }
        BlockState above = level.getBlockState(probe.setWithOffset(pos, Direction.UP));
        BlockState below = level.getBlockState(probe.setWithOffset(pos, Direction.DOWN));
        return data.derive().with(SURFACE, new GlassSurface(gradient, above, below)).build();
    }

    private static void sampleRamp(BlockAndTintGetter level, BlockState state, BlockPos base, int dx, int dz,
            BlockPos.MutableBlockPos probe, float[] gradient, int index) {
        int x0 = base.getX() + Math.min(0, dx), x1 = base.getX() + Math.max(0, dx);
        int z0 = base.getZ() + Math.min(0, dz), z1 = base.getZ() + Math.max(0, dz);
        int y = base.getY();
        int section = SectionPos.blockToSectionCoord(y);
        int start = SectionPos.sectionToBlockCoord(section);
        int end = SectionPos.sectionToBlockCoord(section + 1);
        int bottom = y, top = y + 1;
        while (bottom > start && containsGlass(level, state, probe, x0, x1, z0, z1, bottom - 1)) bottom--;
        while (top < end && containsGlass(level, state, probe, x0, x1, z0, z1, top)) top++;
        float bottomColor = bottom == start && containsGlass(level, state, probe, x0, x1, z0, z1, bottom - 1)
                ? sectionColor(section) : 1;
        float topColor = top == end && containsGlass(level, state, probe, x0, x1, z0, z1, top)
                ? sectionColor(section + 1) : 0;
        gradient[2 * index] = Mth.lerp((float) (y - bottom) / (top - bottom), bottomColor, topColor);
        gradient[2 * index + 1] = Mth.lerp((float) (y + 1 - bottom) / (top - bottom), bottomColor, topColor);
    }

    private static boolean containsGlass(BlockAndTintGetter level, BlockState state, BlockPos.MutableBlockPos probe,
            int x0, int x1, int z0, int z1, int y) {
        if (level.isOutsideBuildHeight(y)) return false;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (level.getBlockState(probe.set(x, y, z)).is(state.getBlock())) return true;
            }
        }
        return false;
    }

    private static float sectionColor(int boundary) {
        // A section reads only its own rows and the touching row of the next section.
        // Both sides choose the same boundary colour under normal chunk rebuilds.
        return (boundary & 1) == 0 ? .25f : .75f;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        GlassSurface surface = data.get(SURFACE);
        if (surface == null) return super.getQuads(state, side, random, data, type);
        SceneModel model = joinedBrick == null ? originalModel : joinedBrick;
        List<BakedQuad> quads = model.getQuads(state, side, random, data, type);
        if (quads.isEmpty()) return quads;
        BlockState stacked = side == Direction.UP ? surface.above() : side == Direction.DOWN ? surface.below() : null;
        var result = new ArrayList<BakedQuad>(quads.size());
        for (BakedQuad quad : quads) {
            if (stacked == null || !(stacked.getBlock() instanceof AuroraPaneBlock) || !coversCap(quad, stacked)) {
                result.add(withGradient(quad, surface.gradient()));
            }
        }
        return result;
    }

    private static boolean coversCap(BakedQuad quad, BlockState neighbor) {
        float x = 0, z = 0;
        int[] vertices = com.l1ght.samidare.client.model.Quad261.unpack(quad);
        for (int i = 0; i < vertices.length; i += STRIDE) {
            x += Float.intBitsToFloat(vertices[i + POSITION]);
            z += Float.intBitsToFloat(vertices[i + POSITION + 2]);
        }
        Direction arm = paneArm(x * .25f, z * .25f);
        return arm == null || neighbor.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(arm));
    }

    private static Direction paneArm(float x, float z) {
        if (x < 7 / 16f - 1e-5f) return Direction.WEST;
        if (x > 9 / 16f + 1e-5f) return Direction.EAST;
        if (z < 7 / 16f - 1e-5f) return Direction.NORTH;
        if (z > 9 / 16f + 1e-5f) return Direction.SOUTH;
        return null;
    }

    private static float uvBound(int[] vertices, boolean minimum) {
        float bound = Float.intBitsToFloat(vertices[UV0 + 1]);
        for (int i = STRIDE + UV0 + 1; i < vertices.length; i += STRIDE) {
            float v = Float.intBitsToFloat(vertices[i]);
            bound = minimum ? Math.min(bound, v) : Math.max(bound, v);
        }
        return bound;
    }

    private BakedQuad withGradient(BakedQuad quad, float[] gradient) {
        int[] vertices = com.l1ght.samidare.client.model.Quad261.unpack(quad);
        float faceTop = uvBound(vertices, true), faceBottom = uvBound(vertices, false);
        float upper = joinedBrick == null ? faceTop : brickUpperV;
        float lower = joinedBrick == null ? faceBottom : brickLowerV;
        boolean cap = quad.direction().getAxis().isVertical();
        for (int i = 0; i < vertices.length; i += STRIDE) {
            float x = Float.intBitsToFloat(vertices[i + POSITION]);
            int y = Float.intBitsToFloat(vertices[i + POSITION + 1]) > .5f ? 1 : 0;
            float z = Float.intBitsToFloat(vertices[i + POSITION + 2]);
            int point;
            if (joinedBrick == null) {
                Direction arm = paneArm(x, z);
                point = arm == null ? 0 : arm.get2DDataValue() + 1;
            } else {
                point = (x > .5f ? 1 : 0) + (z > .5f ? 2 : 0);
            }
            float color = gradient[2 * point + y];
            if (cap) {
                // Give horizontal glass faces a nonzero UV area for the shader's tangent space.
                float sourceV = Float.intBitsToFloat(vertices[i + UV0 + 1]);
                color = Mth.clamp(color + (sourceV > (faceTop + faceBottom) * .5f ? 1 : -1) / 512f, 0, 1);
            }
            float v = Mth.lerp(color, upper, lower);
            vertices[i + UV0 + 1] = Float.floatToRawIntBits(v);
        }
        return com.l1ght.samidare.client.model.Quad261.bake(quad, vertices, quad.materialInfo().tintIndex(), quad.direction(), quad.materialInfo().sprite(),
                quad.materialInfo().shade(), quad.materialInfo().ambientOcclusion());
    }
}
