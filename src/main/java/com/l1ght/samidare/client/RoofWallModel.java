package com.l1ght.samidare.client;

import com.l1ght.samidare.block.RoofBlock;
import com.l1ght.samidare.shrine.ShrineRoofBlock;
import com.l1ght.samidare.urban.UrbanCell;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;

/** Projects the block below's surface onto the existing roof backing. */
public final class RoofWallModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Surface[]> SURFACES = new ModelProperty<>();
    private static final float EPS = .0001f;
    // Just over half a step in a chunk renderer's packed 15-bit atlas UV.
    private static final float ATLAS_EDGE_GUARD = .51f / (1 << 15);
    private static final AtomicLong REVISION = new AtomicLong();
    private record ColumnCache(WeakReference<BlockAndTintGetter> level, long revision,
                               LinkedHashMap<BlockPos, Optional<Surface[]>> resolved) {}
    private static final ThreadLocal<ColumnCache> COLUMNS = new ThreadLocal<>();

    private RoofWallModel(BakedModel original) {
        super(original);
    }

    static void wrap(ModelEvent.ModifyBakingResult event) {
        REVISION.incrementAndGet();
        RoofSeams.reload();
        event.getModels().replaceAll((id, model) -> id.getNamespace().equals("samidare")
                && !(id instanceof net.minecraft.client.resources.model.ModelResourceLocation location && location.getVariant().equals("inventory")) && RoofBlock.inheritsWall(id.getPath())
                ? new RoofWallModel(model) : model);
    }

    static boolean hasWall(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof RoofBlock roof) return roof.hasBacking(state);
        if (state.getBlock() instanceof RoofBlock.Line roof) return roof.hasBacking(state);
        if (state.getBlock() instanceof ShrineRoofBlock) return state.getValue(ShrineRoofBlock.FULL_WALL);
        return state.hasBlockEntity() && level.getBlockEntity(pos) instanceof UrbanCell city && city.hasRoofBacking();
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        return hasWall(level, pos, state) ? withSupport(level, pos, base) : base;
    }

    static ModelData withSupport(BlockAndTintGetter level, BlockPos pos, ModelData base) {
        long revision = REVISION.get();
        var cache = COLUMNS.get();
        if (cache == null || cache.level().get() != level || cache.revision() != revision) {
            cache = new ColumnCache(new WeakReference<>(level), revision, new LinkedHashMap<>(32, .75f, true));
            COLUMNS.set(cache);
        }
        var resolved = cache.resolved();
        var hit = resolved.get(pos);
        if (hit != null) return withSurfaces(base, hit.orElse(null));
        var stack = new ArrayList<BlockPos>();
        stack.add(pos.immutable());
        BlockPos materialPos = pos.below();
        BlockState material = level.getBlockState(materialPos);
        while (materialPos.getY() > level.getMinBuildHeight() && hasWall(level, materialPos, material)) {
            // A reused, bounded render slice is not a full-height column. Never cache its
            // out-of-slice air as an absent material, or let a lower section's cache mask it.
            if (materialPos.getY() < (pos.getY() & ~15) && !(level instanceof ClientLevel)
                    && !(level instanceof net.minecraft.client.renderer.chunk.RenderChunkRegion)) {
                var world = Minecraft.getInstance().level;
                if (world != null && level.getModelDataManager() == world.getModelDataManager())
                    return withSurfaces(base, RoofSeams.lookup(materialPos.above()));
            }
            hit = resolved.get(materialPos);
            if (hit != null) break;
            stack.add(materialPos);
            materialPos = materialPos.below();
            material = level.getBlockState(materialPos);
        }
        final var surfaces = hit == null ? Optional.ofNullable(readSurfaces(level, materialPos, material)) : hit;
        // The next block in this column, above or below, reuses the actual backing instead of walking it again.
        stack.forEach(at -> resolved.put(at, surfaces));
        while (resolved.size() > 2048) resolved.remove(resolved.keySet().iterator().next());
        return withSurfaces(base, surfaces.orElse(null));
    }

    static Surface[] sampleSeam(ClientLevel level, BlockPos seam) {
        // Sample on the client thread. Do not retain a previous chunk incarnation's result.
        COLUMNS.remove();
        return withSupport(level, seam, ModelData.EMPTY).get(SURFACES);
    }

    private static ModelData withSurfaces(ModelData base, Surface[] surfaces) {
        return surfaces == null ? base : base.derive().with(SURFACES, surfaces).build();
    }

    static ModelData withWindowWall(BlockAndTintGetter level, BlockPos pos, Direction facing,
            com.l1ght.samidare.urban.StreetBlock.WallSource source, ModelData base) {
        Direction[] ports = switch (source) {
            case AUTO -> new Direction[]{facing.getClockWise(), facing.getCounterClockWise(), Direction.DOWN, Direction.UP};
            // Left and right are from the builder standing in front looking at the window.
            case LEFT -> new Direction[]{facing.getClockWise()};
            case RIGHT -> new Direction[]{facing.getCounterClockWise()};
            case BELOW -> new Direction[]{Direction.DOWN};
            case ABOVE -> new Direction[]{Direction.UP};
            case NATIVE -> new Direction[0];
        };
        for (Direction side : ports) {
            var materialPos = pos.relative(side);
            var material = level.getBlockState(materialPos);
            if (!material.isCollisionShapeFullBlock(level, materialPos)
                    || material.getBlock() instanceof com.l1ght.samidare.urban.StreetBlock window
                        && window.wallSkin() != null) continue;
            Surface[] surfaces = readSurfaces(level, materialPos, material);
            if (surfaces != null) return base.derive().with(SURFACES, surfaces).build();
        }
        return base;
    }

    static Surface[] apartmentSource(ClientLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        if (state.isAir() || ApartmentFinish.accepts(state)
                || state.getBlock() instanceof com.l1ght.samidare.urban.StreetBlock b && b.wallSkin() != null
                || !state.isCollisionShapeFullBlock(level, pos)) return null;
        return readSurfaces(level, pos, state);
    }

    static ModelData withApartment(ModelData data, Surface[] faces) {
        return faces == null ? data : data.derive().with(SURFACES, faces).build();
    }

    static List<BakedQuad> finishApartment(List<BakedQuad> quads, ModelData data) {
        var faces = data.get(SURFACES);
        if (faces == null || quads.isEmpty()) return quads;
        var result = new ArrayList<BakedQuad>(quads.size());
        for (var q : quads) {
            var surface = faces[q.getDirection().ordinal()];
            result.add(surface != null && concrete(q) ? surface.project(q) : q);
        }
        return result;
    }

    // The legacy atlas mixes concrete with rail stock, coping, anchor plates and drains.
    // Only test subregions on the apartment families, in original 512px page coordinates.
    private static boolean concrete(BakedQuad q) {
        return switch (q.getSprite().contents().name().getPath()) {
            case "block/street_kit/viaduct_cast_concrete", "block/street_kit/apartment_deck_aggregate",
                 "block/street_kit/apartment_parapet_concrete", "block/urban_city/city_extension_01" -> true;
            case "block/urban_city/city_extension_03" -> !patch(q, 343,495,345,500) && !patch(q,483,495,484,500)
                    && !patch(q,449,495,450,500);
            case "block/urban_city/city_extension_05" -> patch(q,200,29,216,33) || patch(q,80,129,82,133)
                    || patch(q,208,69,216,73) || patch(q,330,356,346,358) || patch(q,170,356,186,358)
                    || patch(q,8,428,40,430) || patch(q,62,482,100,484);
            default -> false;
        };
    }

    private static boolean patch(BakedQuad q, int x, int y, int u, int v) {
        return inside(q, (x-.1f)/32, (y-.1f)/32, (u+.1f)/32, (v+.1f)/32);
    }

    private static Surface[] readSurfaces(BlockAndTintGetter level, BlockPos materialPos, BlockState material) {
        if (material.getRenderShape() != RenderShape.MODEL) return null;
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getBlockRenderer().getBlockModel(material);
        ModelData supportData = model.getModelData(level, materialPos, material, ModelData.EMPTY);
        RandomSource random = RandomSource.create(material.getSeed(materialPos));
        if (!model.getRenderTypes(material, random, supportData).contains(RenderType.solid())) return null;

        Surface[] surfaces = new Surface[Direction.values().length];
        random.setSeed(material.getSeed(materialPos));
        var colors = mc.getBlockColors();
        for (BakedQuad quad : model.getQuads(material, null, random, supportData, RenderType.solid())) {
            offer(surfaces, quad, quad.isTinted() ? colors.getColor(material, level, materialPos, quad.getTintIndex()) : -1);
        }
        for (Direction side : Direction.values()) {
            random.setSeed(material.getSeed(materialPos));
            for (BakedQuad quad : model.getQuads(material, side, random, supportData, RenderType.solid())) {
                offer(surfaces, quad, quad.isTinted() ? colors.getColor(material, level, materialPos, quad.getTintIndex()) : -1);
            }
        }
        return java.util.Arrays.stream(surfaces).allMatch(java.util.Objects::isNull) ? null : surfaces;
    }

    private static void offer(Surface[] surfaces, BakedQuad quad, int tint) {
        if (quad.getSprite().contents().name().equals(MissingTextureAtlasSprite.getLocation())) return;
        int i = quad.getDirection().ordinal();
        Surface candidate = Surface.from(quad, tint);
        if (candidate != null && (surfaces[i] == null || candidate.area > surfaces[i].area)) surfaces[i] = candidate;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
        var original = super.getQuads(state, side, random, data, layer);
        if (side == null) return inheritGeneral(original, data, null);
        Surface[] surfaces = data.get(SURFACES);
        if (surfaces == null) return original;
        List<BakedQuad> shifted = side.getAxis().isHorizontal()
                ? inheritGeneral(super.getQuads(state, null, RandomSource.create(0), data, layer), data, side)
                : List.of();
        if (original.isEmpty()) return shifted;
        var combined = new ArrayList<BakedQuad>(original.size() + shifted.size());
        for (BakedQuad quad : original) {
            var surface = backingSurface(surfaces, quad);
            combined.add(surface == null ? quad : surface.project(quad));
        }
        combined.addAll(shifted);
        return combined;
    }

    static boolean hasSupport(ModelData data) {
        return data.has(SURFACES);
    }

    static List<BakedQuad> inheritWindowWall(List<BakedQuad> quads, ModelData data, String marker) {
        Surface[] surfaces = data.get(SURFACES);
        if (surfaces == null) return quads;
        var projected = new ArrayList<BakedQuad>(quads.size());
        for (BakedQuad quad : quads) {
            var surface = surfaces[quad.getDirection().ordinal()];
            projected.add(surface != null && quad.getSprite().contents().name().getPath().equals(marker)
                    && surface.isAtBoundary(quad) ? surface.project(quad) : quad);
        }
        return projected;
    }

    static List<BakedQuad> inheritGeneral(List<BakedQuad> quads, ModelData data, Direction side) {
        Surface[] surfaces = data.get(SURFACES);
        if (surfaces == null) return side == null ? quads : List.of();
        var out = new ArrayList<BakedQuad>();
        for (BakedQuad quad : quads) {
            if (side != null && quad.getDirection() != side) continue;
            Surface surface = backingSurface(surfaces, quad);
            boolean lightFromOutside = surface != null && surface.isAtBoundary(quad);
            if ((side != null) != lightFromOutside) continue;
            out.add(surface == null ? quad : surface.project(quad));
        }
        return out;
    }

    private static Surface backingSurface(Surface[] surfaces, BakedQuad quad) {
        if (!isBacking(quad)) return null;
        Surface surface = surfaces[quad.getDirection().ordinal()];
        return surface != null ? surface : surfaces[quad.getDirection().getOpposite().ordinal()];
    }

    private static boolean isBacking(BakedQuad quad) {
        var sprite = quad.getSprite();
        var name = sprite.contents().name();
        if (!name.getNamespace().equals("samidare")) return false;
        // These are the authored plaster islands in eave.py and roof.py. Their trim and tiles use other islands.
        return switch (name.getPath()) {
            case "block/structure/eave" -> inside(quad, 0, 0, 4, 4);
            case "block/structure/roof" -> inside(quad, 11, 2, 13, 4) || inside(quad, 11.5f, 4, 15.5f, 6);
            case "block/shrine/shikkui" -> true;
            default -> false;
        };
    }

    private static boolean inside(BakedQuad quad, float minU, float minV, float maxU, float maxV) {
        var sprite = quad.getSprite();
        int[] vertices = quad.getVertices();
        for (int i = 0; i < 4; i++) {
            int at = i * IQuadTransformer.STRIDE + IQuadTransformer.UV0;
            float u = sprite.getUOffset(read(vertices, at));
            float v = sprite.getVOffset(read(vertices, at + 1));
            if (u < minU - EPS || u > maxU + EPS || v < minV - EPS || v > maxV + EPS) return false;
        }
        return true;
    }

    // roof.py: plates("slope") uses two mirrored alpha masks. Replacing the
    // sprite also replaces the mask. Cut the side to y < run - 1/16 before
    // mapping wall UVs; leave every other plaster island and the baked source alone.
    private static void cutSlopePlate(BakedQuad quad, int[] out, int horizontal) {
        var sprite = quad.getSprite();
        if (!quad.getDirection().getAxis().isHorizontal()
                || !sprite.contents().name().getPath().equals("block/structure/roof")
                || !inside(quad, 11.5f, 4, 15.5f, 6)) return;
        int stride = IQuadTransformer.STRIDE;
        int[] source = quad.getVertices();
        // The high end is the common U seam, independent of blockstate yaw.
        int foot = -1;
        for (int i = 0; i < 4; i++) {
            int at = i * stride;
            float u = sprite.getUOffset(read(source, at + IQuadTransformer.UV0)) * 16;
            if (Math.abs(u - 13.5f) < 1 && read(source, at + 1) < EPS) foot = i;
        }
        if (foot < 0) return;
        // Start at the square corner. Tuck the midpoint a quarter model pixel
        // further into the 2px sloping trim. Both AO triangulations then have
        // positive area. Preserve the normal and the authored side inset.
        float high = read(source, foot * stride + horizontal);
        float run = read(source, ((foot + 2) & 3) * stride + horizontal) - high;
        float span = 15f / 16;
        for (int i = 0; i < 4; i++) {
            int from = ((foot + i) & 3) * stride;
            int to = i * stride;
            System.arraycopy(source, from, out, to, stride);
            if (i == 0) continue;
            float rise = i == 2 ? span * .5f : read(source, from + 1) * span;
            out[to + horizontal] = Float.floatToRawIntBits(high + run * (span - rise));
            out[to + 1] = Float.floatToRawIntBits(i == 2 ? rise + 1f / 64 : rise);
        }
    }

    private static float read(int[] vertices, int index) {
        return Float.intBitsToFloat(vertices[index]);
    }

    record Surface(TextureAtlasSprite sprite, float area, int color, float plane,
                           float u0, float ux, float uy, float v0, float vx, float vy) {
        static Surface from(BakedQuad quad, int tint) {
            Direction.Axis axis = quad.getDirection().getAxis();
            int horizontal = axis == Direction.Axis.X ? 2 : 0;
            int vertical = axis == Direction.Axis.Y ? 2 : 1;
            int[] vs = quad.getVertices();
            int stride = IQuadTransformer.STRIDE;
            for (int i = 1; i < 3; i++) {
                int b = i * stride, c = (i + 1) * stride;
                float x = read(vs, horizontal), y = read(vs, vertical);
                float x1 = read(vs, b + horizontal) - x, y1 = read(vs, b + vertical) - y;
                float x2 = read(vs, c + horizontal) - x, y2 = read(vs, c + vertical) - y;
                float area = x1 * y2 - y1 * x2;
                if (Math.abs(area) < .18f) continue;
                int uv = IQuadTransformer.UV0;
                float u = read(vs, uv), v = read(vs, uv + 1);
                float u1 = read(vs, b + uv) - u, u2 = read(vs, c + uv) - u;
                float v1 = read(vs, b + uv + 1) - v, v2 = read(vs, c + uv + 1) - v;
                float ux = (u1 * y2 - u2 * y1) / area, uy = (u2 * x1 - u1 * x2) / area;
                float vx = (v1 * y2 - v2 * y1) / area, vy = (v2 * x1 - v1 * x2) / area;
                int color = tint == -1 ? -1 : 0xff000000 | (tint & 255) << 16 | (tint & 0xff00) | (tint >> 16 & 255);
                return new Surface(quad.getSprite(), Math.abs(area), color, read(vs, normalAxis(quad.getDirection())),
                        u - ux * x - uy * y, ux, uy, v - vx * x - vy * y, vx, vy);
            }
            return null;
        }

        BakedQuad project(BakedQuad original) {
            var direction = original.getDirection();
            Direction.Axis axis = direction.getAxis();
            int horizontal = axis == Direction.Axis.X ? 2 : 0;
            int vertical = axis == Direction.Axis.Y ? 2 : 1;
            int[] vs = original.getVertices().clone();
            cutSlopePlate(original, vs, horizontal);
            // A projected edge must round inside its own sprite. Limit the
            // guard to a fraction of one texel so narrow courses retain the
            // same pixel phase as the full wall underneath.
            float uInset = Math.min(ATLAS_EDGE_GUARD, (sprite.getU1() - sprite.getU0()) / (2 * sprite.contents().width()));
            float vInset = Math.min(ATLAS_EDGE_GUARD, (sprite.getV1() - sprite.getV0()) / (2 * sprite.contents().height()));
            float minU = sprite.getU0() + uInset, maxU = sprite.getU1() - uInset;
            float minV = sprite.getV0() + vInset, maxV = sprite.getV1() - vInset;
            for (int i = 0; i < 4; i++) {
                int at = i * IQuadTransformer.STRIDE;
                float x = read(vs, at + horizontal), y = read(vs, at + vertical);
                float u = net.minecraft.util.Mth.clamp(u0 + ux * x + uy * y, minU, maxU);
                float v = net.minecraft.util.Mth.clamp(v0 + vx * x + vy * y, minV, maxV);
                vs[at + IQuadTransformer.UV0] = Float.floatToRawIntBits(u);
                vs[at + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(v);
                vs[at + IQuadTransformer.COLOR] = color;
            }
            return new BakedQuad(vs, -1, direction, sprite, original.isShade(), original.hasAmbientOcclusion());
        }

        boolean isAtBoundary(BakedQuad quad) {
            Direction direction = quad.getDirection();
            float border = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            if (!direction.getAxis().isHorizontal() || Math.abs(plane - border) >= EPS) return false;
            int coordinate = normalAxis(direction);
            int[] vertices = quad.getVertices();
            // The 0.01-model-unit inset hides the join behind the tiles. Use the exterior
            // light for this nearly flush face without moving it onto the tile's plane.
            for (int i = 0; i < 4; i++) {
                if (Math.abs(read(vertices, i * IQuadTransformer.STRIDE + coordinate) - border) >= .001f) return false;
            }
            return true;
        }

        private static int normalAxis(Direction direction) {
            return switch (direction.getAxis()) {
                case X -> 0;
                case Y -> 1;
                case Z -> 2;
            };
        }
    }

    /** The renderer already dirties a one-block margin. Extend it for taller roof backing stacks. */
    public static void refreshStack(ClientLevel level, BlockPos changed) {
        BlockPos top = changed.above();
        while (top.getY() < level.getMaxBuildHeight() && hasWall(level, top, level.getBlockState(top))) top = top.above();
        RoofSeams.changed(changed, top.getY());
        if (top.getY() > changed.getY() + 1 || hasWall(level, changed, level.getBlockState(changed))) {
            REVISION.incrementAndGet();
        }
        if (top.getY() - changed.getY() > 2) {
            Minecraft.getInstance().levelRenderer.setBlocksDirty(changed.getX(), changed.getY() + 2, changed.getZ(),
                    top.getX(), top.getY() - 1, top.getZ());
        }
    }
}
