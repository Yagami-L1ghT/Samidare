package com.l1ght.samidare.client.music;

import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy.Part;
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
    // Visual turn only: four seconds per revolution. Never change the audio clock.
    private static final int TICKS_PER_TURN = 80;
    private static final float LABEL_RADIUS = 2.5f / 16;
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

    public static void clearLabels() {
        PACK_LABELS.clear();
        CoverArt.releaseAll();
    }

    @Override
    public void render(TurntableBlock.Deck deck, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (deck.getLevel() == null) return;
        var state = deck.getBlockState();
        var transform = cues.computeIfAbsent(deck, key -> new CueAnimation(deck.lowered()));
        float cue = transform.value(deck.lowered(), deck.getLevel().getGameTime() + partial);
        pose.pushPose();
        pose.translate(0,com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,deck.getLevel(),deck.getBlockPos()),0);
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-TurntableBlock.modelRotation(state.getValue(FacingBlock.FACING))));
        pose.translate(-.5, 0, -.5);
        if (!deck.disc().isEmpty()) {
            pose.pushPose();
            pose.translate(DISK_X, 0, DISK_Z);
            float phase = deck.elapsed() % TICKS_PER_TURN + (deck.lowered() ? partial : 0);
            pose.mulPose(Axis.YP.rotationDegrees(-360f * phase / TICKS_PER_TURN));
            pose.translate(-DISK_X, 0, -DISK_Z);
            renderPart(state, DISC, pose, buffers, light, overlay);
            ResourceLocation art = null;
            if (DynamicRenderPolicy.draw(deck, Part.COVER_ART)) {
                art = MusicClient.cover(deck);
                if (art == null) art = packLabel(BuiltInRegistries.ITEM.getKey(deck.disc().getItem()));
            }
            // The label is printed on the record. Use its exact pose even with shaders enabled.
            label(pose, buffers, art != null ? art : DEFAULT_LABEL, light, overlay);
            pose.popPose();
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
        // One planar UV rectangle, not a radial fan: shader packs can derive a
        // consistent texture centre and tangent frame for the entire print.
        float r = LABEL_RADIUS;
        vertex(mesh, surface, x - r, y, z - r, 0, 0, light, overlay);
        vertex(mesh, surface, x - r, y, z + r, 0, 1, light, overlay);
        vertex(mesh, surface, x + r, y, z + r, 1, 1, light, overlay);
        vertex(mesh, surface, x + r, y, z - r, 1, 0, light, overlay);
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
