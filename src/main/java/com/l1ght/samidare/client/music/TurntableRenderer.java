package com.l1ght.samidare.client.music;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.music.MusicPlayers;
import com.l1ght.samidare.music.TurntableBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class TurntableRenderer implements BlockEntityRenderer<TurntableBlock.Deck> {
    private static final ModelResourceLocation ARM = model("arm");
    private static final ModelResourceLocation DISC = model("record");
    private static final double ARM_X = 13.25 / 16, ARM_Y = 6.5 / 16, ARM_Z = 4.25 / 16;
    private static final double DISK_X = 6.5 / 16, DISK_Z = 8.5 / 16;
    private static final float LABEL_RADIUS = 2.5f / 16;
    private static final int LABEL_SEGMENTS = 32;
    private static final java.util.function.BooleanSupplier SHADERS = shaderState();
    private static final float[][] LABEL_EDGE = labelEdge();
    private static final ResourceLocation DEFAULT_LABEL = MusicPlayers.id("textures/item/music/record_label.png");
    private final BlockRenderDispatcher blocks;
    private final RandomSource random = RandomSource.create();
    private final Map<TurntableBlock.Deck, CueAnimation> cues = new WeakHashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> PACK_LABELS = new java.util.HashMap<>();

    public TurntableRenderer(BlockEntityRendererProvider.Context ctx) { blocks = ctx.getBlockRenderDispatcher(); }

    private static ModelResourceLocation model(String part) {
        return ModelResourceLocation.standalone(MusicPlayers.id("block/music/vinyl_turntable_" + part));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(ARM);
        event.register(DISC);
    }

    public static void clearLabels() { PACK_LABELS.clear(); }

    // Optional Iris API: resolve once but respect shader toggles while playing.
    private static java.util.function.BooleanSupplier shaderState() {
        try {
            var api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var instance = api.getMethod("getInstance").invoke(null);
            var active = api.getMethod("isShaderPackInUse");
            return () -> {
                try { return Boolean.TRUE.equals(active.invoke(instance)); }
                catch (ReflectiveOperationException ignored) { return false; }
            };
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return () -> false;
        }
    }

    @Override
    public void render(TurntableBlock.Deck deck, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (deck.getLevel() == null) return;
        var state = deck.getBlockState();
        var transform = cues.computeIfAbsent(deck, key -> new CueAnimation(deck.lowered()));
        float cue = transform.value(deck.lowered(), deck.getLevel().getGameTime() + partial);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-TurntableBlock.modelRotation(state.getValue(FacingBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        if (!deck.disc().isEmpty()) {
            pose.pushPose();
            pose.translate(DISK_X, 0, DISK_Z);
            pose.mulPose(Axis.YP.rotationDegrees((deck.elapsed() + (deck.lowered() ? partial : 0)) * 9.9f % 360));
            pose.translate(-DISK_X, 0, -DISK_Z);
            renderPart(state, DISC, pose, buffers, light, overlay);
            var art = MusicClient.cover(deck);
            if (art == null) art = packLabel(BuiltInRegistries.ITEM.getKey(deck.disc().getItem()));
            // Temporal shader history cannot track the rotating surface. Keep the
            // printed image readable in that pass without stopping the vinyl.
            boolean stabilize = art != null && SHADERS.getAsBoolean();
            if (stabilize) pose.popPose();
            label(pose, buffers, art != null ? art : DEFAULT_LABEL, light, overlay);
            if (!stabilize) pose.popPose();
        }
        // The vertical head pivots first; the stylus lowers only after it is over the lead-in groove.
        pose.translate(ARM_X, ARM_Y, ARM_Z);
        pose.mulPose(Axis.YP.rotationDegrees(-31f * Math.min(1, cue / .76f)));
        pose.mulPose(Axis.XP.rotationDegrees(2.6f * Mth.clamp((cue - .76f) / .24f, 0, 1)));
        pose.translate(-ARM_X, -ARM_Y, -ARM_Z);
        renderPart(state, ARM, pose, buffers, light, overlay);
        pose.popPose();
    }

    private void renderPart(BlockState state, ModelResourceLocation id, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var model = Minecraft.getInstance().getModelManager().getModel(id);
        random.setSeed(42);
        for (var layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
            var buffer = buffers.getBuffer(RenderTypeHelper.getEntityRenderType(layer, false));
            blocks.getModelRenderer().renderModel(pose.last(), buffer, state, model, 1, 1, 1, light, overlay, ModelData.EMPTY, layer);
        }
    }

    private static ResourceLocation packLabel(ResourceLocation item) {
        if (PACK_LABELS.containsKey(item)) return PACK_LABELS.get(item);
        var fallback = MusicPlayers.id("textures/item/music/cover/" + item.getNamespace() + "/" + item.getPath() + ".png");
        var label = Minecraft.getInstance().getResourceManager().getResource(fallback).isPresent() ? fallback : null;
        if (PACK_LABELS.size() >= 128) PACK_LABELS.clear();
        PACK_LABELS.put(item, label);
        return label;
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture, int light, int overlay) {
        var mesh = buffers.getBuffer(RenderType.entityCutout(texture));
        float x = (float) DISK_X, z = (float) DISK_Z, y = 5.005f / 16;
        var surface = pose.last();
        // Two adjacent sectors make one non-degenerate quad. Keep UVs in
        // the same planar coordinates for both triangles and shader tangents.
        for (int i = 0; i < LABEL_SEGMENTS; i += 2) {
            vertex(mesh, surface, x, y, z, .5f, .5f, light, overlay);
            for (int j = 0; j < 3; ++j) {
                var edge = LABEL_EDGE[(i + j) % LABEL_SEGMENTS];
                vertex(mesh, surface, x + LABEL_RADIUS * edge[0], y, z + LABEL_RADIUS * edge[1],
                        .5f + edge[0] * .5f, .5f + edge[1] * .5f, light, overlay);
            }
        }
    }

    private static float[][] labelEdge() {
        var ring = new float[LABEL_SEGMENTS][2];
        for (int i = 0; i < LABEL_SEGMENTS; ++i) {
            double angle = -2 * Math.PI * i / LABEL_SEGMENTS;
            ring[i] = new float[] {(float)Math.cos(angle), (float)Math.sin(angle)};
        }
        return ring;
    }

    private static void vertex(VertexConsumer mesh, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, int overlay) {
        mesh.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
    }

    private static final class CueAnimation {
        boolean lowered;
        double start = -100;
        float from;

        CueAnimation(boolean lowered) { this.lowered = lowered; from = lowered ? 1 : 0; }

        float value(boolean next, double ticks) {
            float t = Mth.clamp((float) ((ticks - start) / 8), 0f, 1f);
            float value = Mth.lerp(t * t * (3 - 2 * t), from, lowered ? 1f : 0f);
            if (next != lowered) {
                from = value;
                start = ticks;
                lowered = next;
            }
            return value;
        }
    }
}
