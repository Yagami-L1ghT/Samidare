package com.l1ght.samidare.client;

import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy.Part;
import com.l1ght.samidare.block.FanBlock;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import com.l1ght.samidare.client.model.ModelIdentifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.model.data.ModelData;

final class FanRenderer implements com.l1ght.samidare.client.Renderer261<FanBlock.RotorEntity> {
    record Rotor(ModelIdentifier model, ModelIdentifier compact, double x, double y, int degreesPerTick) {}
    static final Map<String, Rotor> ROTORS = Map.of(
            "fan_desk", rotor("fan_desk", 8, 7.4, 24),
            "fan_floor", rotor("fan_floor", 8, 11.13, 24),
            "fan_wall", rotor("fan_wall", 8, 9.55, 24),
            "air_conditioner_outdoor", rotor("air_conditioner_outdoor", 6.2, 7.3, 30),
            "washing_machine", rotor("washing_machine", 8, 7.15, 7));

    private final RandomSource random = RandomSource.create();

    FanRenderer(BlockEntityRendererProvider.Context context) {

    }

    private static Rotor rotor(String id, double x, double y, int speed) {
        var location = ModelIdentifier.standalone(Identifier.fromNamespaceAndPath("samidare", "block/appliance/" + id + "_rotor"));
        var compact = id.equals("washing_machine") ? null : ModelIdentifier.standalone(
                Identifier.fromNamespaceAndPath("samidare", "block/appliance/" + id + "_rotor_far"));
        return new Rotor(location, compact, x / 16, y / 16, speed);
    }

    static void registerModels(com.l1ght.samidare.client.model.SceneBake261.Register event) {
        for (var rotor : ROTORS.values()) {
            event.register(rotor.model());
            if (rotor.compact() != null) event.register(rotor.compact());
        }
    }

    @Override
    public void render(FanBlock.RotorEntity entity, float tick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = entity.getBlockState();
        if (!state.getValue(BlockStateProperties.LIT) || entity.getLevel() == null) return;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (id.equals("washing_machine") && state.getValue(BlockStateProperties.OPEN)) return;
        var entry = ROTORS.get(id);
        if (entry == null) return;
        var models = Minecraft.getInstance().getModelManager();
        var rotor = com.l1ght.samidare.client.model.SceneBake261.get(entry.model());
        if (com.l1ght.samidare.client.model.SceneBake261.missing(rotor)) return;
        if (entry.compact() != null && !DynamicRenderPolicy.draw(entity, Part.BLADE_TIPS)) {
            var compact = com.l1ght.samidare.client.model.SceneBake261.get(entry.compact());
            if (!com.l1ght.samidare.client.model.SceneBake261.missing(compact)) rotor = compact;
        }
        float angle = ((entity.getLevel().getGameTime() % 360 + tick) * entry.degreesPerTick()) % 360;
        pose.pushPose();
        pose.translate(0,com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,entity.getLevel(),entity.getBlockPos()),0);
        pose.translate(.5, FanBlock.Outdoor.verticalOffset(state), .5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(FacingBlock.FACING))));
        pose.translate(entry.x() - .5, entry.y(), -.5);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-entry.x(), -entry.y(), 0);
        random.setSeed(42);
        for (var layer : rotor.getRenderTypes(state, random, ModelData.EMPTY)) {
            var consumers = buffers.getBuffer(com.l1ght.samidare.client.model.Mesh261.entity(layer, false));
            com.l1ght.samidare.client.model.Mesh261.render(pose.last(), consumers, state, rotor, 1, 1, 1,
                    light, overlay, ModelData.EMPTY, layer);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(FanBlock.RotorEntity entity) {
        var level = entity.getLevel();
        var state = entity.getBlockState();
        double offset = level == null ? 0 : com.l1ght.samidare.tabletop.SurfaceDevices.offset(state, level, entity.getBlockPos());
        return Renderer261.super.getRenderBoundingBox(entity)
                .move(0, offset + FanBlock.Outdoor.verticalOffset(state), 0);
    }
}
