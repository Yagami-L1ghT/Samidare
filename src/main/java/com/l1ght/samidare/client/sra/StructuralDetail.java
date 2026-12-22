package com.l1ght.samidare.client.sra;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.GuardrailBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.client.sra.StreetDetail.Tier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.model.data.ModelProperty;
import net.neoforged.neoforge.client.event.ModelEvent;
import com.l1ght.samidare.client.model.SceneDecorator;
import com.l1ght.samidare.client.model.Quad261;
import net.neoforged.neoforge.model.data.ModelData;

/** Reviewed repeated details only. Wrap inside the wall-material projection so its neighbours,
 * directional culling and inherited UVs remain live. No secondary model bake or vertex buffers. */
public final class StructuralDetail extends SceneDecorator<SceneModel> {
    private enum Family { ROOF, PLATFORM, NET }
    private final Family family;
    private volatile Levels levels;
    private static final ModelProperty<Integer> JOINS = new ModelProperty<>();
    // At most four platform states. Store the three non-empty join masks for each level on demand.
    private final java.util.concurrent.atomic.AtomicReferenceArray<List<BakedQuad>> connected;
    private record Levels(BlockState state, List<BakedQuad> medium, List<BakedQuad> distant) {}

    private StructuralDetail(SceneModel original, Family family) {
        super(original);
        this.family = family;
        connected = family == Family.PLATFORM ? new java.util.concurrent.atomic.AtomicReferenceArray<>(9) : null;
    }

    public static void wrap(com.l1ght.samidare.client.model.SceneBake261.Bake event) {
        var allowed = new HashMap<String, Boolean>();
        event.getModels().replaceAll((id, model) -> {
            if (!id.id().getNamespace().equals(Samidare.MOD_ID) || id.variant().equals("inventory")) return model;
            String path = id.id().getPath();
            Family family = switch (path) {
                case "shrine_roof_slope", "shrine_roof_eave", "shrine_roof_ridge", "shrine_roof_chigi",
                        "shrine_roof_katsuogi" -> Family.ROOF;
                case "tram_platform_warning_strip" -> Family.PLATFORM;
                case "ball_net" -> Family.NET;
                default -> null;
            };
            if (family == null || !(model instanceof com.l1ght.samidare.client.model.Vanilla261 vanilla) || !(family == Family.NET ? vanilla.model() instanceof MultiPartModel : vanilla.model() instanceof SingleVariant))
                return model;
            return allowed.computeIfAbsent(path, key -> authored(key, family)) ? new StructuralDetail(model, family) : model;
        });
    }

    private static boolean authored(String path, Family family) {
        if (!single("blockstates/" + path)) return false;
        if (family == Family.PLATFORM) return single("models/block/tram/" + path);
        if (family == Family.ROOF) return single("models/block/shrine/" + path) && single("models/block/shrine/" + path + "_wall");
        for (int row = 0; row < 3; ++row) {
            if (!single("models/block/fence/ball_net_side_r" + row) || !single("models/block/fence/ball_net_post_r" + row)) return false;
        }
        return true;
    }

    // External geometry overrides take precedence. A texture-only pack (including LabPBR) is fine.
    private static boolean single(String path) {
        var location = Identifier.fromNamespaceAndPath(Samidare.MOD_ID, path + ".json");
        return Minecraft.getInstance().getResourceManager().getResourceStack(location).size() == 1;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData incoming) {
        var base = super.getModelData(level, pos, state, incoming);
        if (base.has(StreetDetail.DETAIL)) return base; // Explicit preview or external tier.
        var selected = StreetDetail.with(base, SectionLod.tier(pos));
        if (family != Family.PLATFORM || level.getBlockState(pos) != state) return selected;
        Direction along = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        int joins = (same(level, pos.relative(along), state) ? 1 : 0)
                | (same(level, pos.relative(along.getOpposite()), state) ? 2 : 0);
        return joins == 0 ? selected : selected.derive().with(JOINS, joins).build();
    }

    private static boolean same(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        // Chunk meshing sees a bounded region. Live level callers must never request a missing neighbour.
        if (level instanceof net.minecraft.world.level.Level world && !world.hasChunkAt(pos)) return false;
        return level.getBlockState(pos) == state;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        var tier = data.get(StreetDetail.DETAIL);
        var joins = connected == null ? null : data.get(JOINS);
        boolean full = tier == null || tier == Tier.FULL;
        if ((full && joins == null) || side != null || state == null ||
                layer != (family == Family.NET ? net.minecraft.client.renderer.rendertype.RenderTypes.cutoutMovingBlock() : net.minecraft.client.renderer.rendertype.RenderTypes.solidMovingBlock())) {
            return super.getQuads(state, side, random, data, layer);
        }
        int slot = joins == null ? -1 : (full ? 0 : tier.ordinal()) * 3 + joins - 1;
        if (slot >= 0) {
            var saved = connected.get(slot);
            if (saved != null) return saved;
        }
        List<BakedQuad> result;
        if (full) {
            result = super.getQuads(state, side, random, data, layer);
        } else {
            // One wrapper per baked state. Discard on reload and retain only shared quad references.
            var cache = levels;
            if (cache == null || cache.state() != state) {
                var all = super.getQuads(state, side, random, data, layer);
                if (all.isEmpty()) return all;
                cache = select(state, all);
                if (cache == null) return all;
                levels = cache;
            }
            result = tier == Tier.MEDIUM ? cache.medium() : cache.distant();
        }
        if (slot < 0) return result;
        Direction along = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        var trimmed = new ArrayList<BakedQuad>();
        for (var quad : result) {
            if (((joins & 1) != 0 && atEnd(quad, along)) || ((joins & 2) != 0 && atEnd(quad, along.getOpposite()))) continue;
            trimmed.add(quad);
        }
        // Each end contains exactly eight exposed caps. Any other topology keeps the full model.
        if (result.size() - trimmed.size() != 8 * Integer.bitCount(joins)) return result;
        var saved = List.copyOf(trimmed);
        connected.compareAndSet(slot, null, saved);
        return saved;
    }

    private static boolean atEnd(BakedQuad quad, Direction side) {
        if (quad.direction() != side) return false;
        int axis = side.getAxis() == Direction.Axis.X ? 0 : 2;
        float plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        var vertices = com.l1ght.samidare.client.model.Quad261.unpack(quad);
        for (int i = 0; i < 4; ++i) {
            float pos = Float.intBitsToFloat(vertices[Quad261.POSITION + axis + Quad261.STRIDE * i]);
            if (Math.abs(pos - plane) > 0.00001f) return false;
        }
        return true;
    }

    private Levels select(BlockState state, List<BakedQuad> all) {
        var medium = new ArrayList<BakedQuad>(all.size());
        var distant = new ArrayList<BakedQuad>(all.size());
        for (var quad : all) {
            var sprite = quad.materialInfo().sprite().contents().name();
            if (!sprite.getNamespace().equals(Samidare.MOD_ID)) return null;
            var vertices = com.l1ght.samidare.client.model.Quad261.unpack(quad);
            int a = length(vertices, 1), b = length(vertices, 3);
            int key = (Math.min(a,b) << 16) | Math.max(a,b);
            int removal = switch (family) {
                case ROOF -> StructuralRules.roof(sprite.getPath(), key);
                case PLATFORM -> StructuralRules.platform(sprite.getPath(), key);
                case NET -> StructuralRules.net(sprite.getPath(), key);
            };
            if (removal != 1) medium.add(quad);
            if (removal == 0) distant.add(quad);
        }
        // Reject partial matches. In particular never remove only some sides of a rotated cube.
        int first = all.size() - medium.size(), second = medium.size() - distant.size();
        boolean valid = switch (family) {
            case ROOF -> first == 144 && second == 120;
            case PLATFORM -> first == 2 && second == 180;
            case NET -> netMatches(state, all.size(), first, second);
        };
        return valid && !distant.isEmpty() ? new Levels(state, List.copyOf(medium), List.copyOf(distant)) : null;
    }

    private static boolean netMatches(BlockState state, int total, int first, int second) {
        // Posts now share the cutout pass with the mesh. Keep every post quad at all tiers.
        int arms = 0;
        for (var arm : GuardrailBlock.ARMS.values()) if (state.getValue(arm)) ++arms;
        boolean post = arms == 0 || state.getValue(GuardrailBlock.POST);
        return switch (MultiBlock.rowOf(state)) {
            case 0 -> total == arms * 38 + (post ? 69 : 0) && first == 0 && second == arms * 20;
            case 1 -> total == arms * 28 + (post ? 41 : 0) && first == arms * 18 && second == arms * 8;
            case 2 -> total == arms * 74 + (post ? 69 : 0) && first == arms * 40 && second == 0;
            default -> false;
        };
    }

    // Edge lengths are invariant under facing rotation and reflection, unlike vertex order or UVs.
    private static int length(int[] vertices, int corner) {
        double lengthSq = 0;
        for (int axis = 0; axis < 3; ++axis) {
            int i = Quad261.POSITION + axis;
            double delta = Float.intBitsToFloat(vertices[i + Quad261.STRIDE * corner]) - Float.intBitsToFloat(vertices[i]);
            lengthSq += delta * delta;
        }
        return (int)Math.round(Math.sqrt(lengthSq) * 16_000);
    }
}
