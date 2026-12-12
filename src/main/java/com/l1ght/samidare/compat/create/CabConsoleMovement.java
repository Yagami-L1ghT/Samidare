package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.CabConsoleBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.math.Axis;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsHandler;
import com.simibubi.create.content.contraptions.actors.trainControls.ControlsMovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

final class CabConsoleMovement extends ControlsMovementBehaviour {
    private static final class Angles {
        final LerpedFloat power = LerpedFloat.linear();
        final LerpedFloat brake = LerpedFloat.linear();
    }

    @Override
    public void tick(MovementContext context) {
        if (context.world.isClientSide) tickAnimation(context);
    }

    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    private static void tickAnimation(MovementContext context) {
        if (!(context.temporaryData instanceof Angles)) context.temporaryData = new Angles();
        var angles = (Angles) context.temporaryData;
        boolean controlling = ControlsHandler.getContraption() == context.contraption.entity
                && context.localPos.equals(ControlsHandler.getControlsPos());
        var keys = ControlsHandler.currentlyPressed;
        boolean power = controlling && keys.contains(0);
        boolean brake = controlling && keys.contains(1);
        angles.power.chase(power ? -30 : 0, .32f, LerpedFloat.Chaser.EXP).tickChaser();
        angles.brake.chase(brake ? 36 : 0, .32f, LerpedFloat.Chaser.EXP).tickChaser();
    }

    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    static void loadModels() {
        Client.SERIES_ZERO.power();
        Client.N700S.power();
    }

    @Override
    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    public void renderInContraption(MovementContext context, VirtualRenderWorld world,
            ContraptionMatrices matrices, MultiBufferSource buffers) {
        if (!context.state.getValue(CabConsoleBlock.ASSEMBLED)) return;
        boolean modern = ((CabConsoleBlock) context.state.getBlock()).modern();
        var parts = modern ? Client.N700S : Client.SERIES_ZERO;
        float partial = AnimationTickHolder.getPartialTicks(context.world);
        float power = 0, brake = 0;
        if (context.temporaryData instanceof Angles angles) {
            power = angles.power.getValue(partial);
            brake = angles.brake.getValue(partial);
        }
        var pose = matrices.getModel();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        var facing = context.state.getValue(CabConsoleBlock.FACING);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(facing.getOpposite())));
        pose.translate(-.5, 0, -.5);
        int light = LevelRenderer.getLightColor(world, context.localPos);
        draw(parts.power(), parts.powerPivot(), power, light, context, matrices, buffers);
        draw(parts.brake(), parts.brakePivot(), brake, light, context, matrices, buffers);
        pose.popPose();
    }

    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    private static void draw(PartialModel model, Pivot pivot, float angle, int light, MovementContext context,
            ContraptionMatrices matrices, MultiBufferSource buffers) {
        var pose = matrices.getModel();
        pose.pushPose();
        pose.translate(pivot.x() / 16, pivot.y() / 16, pivot.z() / 16);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(-pivot.x() / 16, -pivot.y() / 16, -pivot.z() / 16);
        CachedBuffers.partial(model, context.state).transform(pose).light(light)
                .useLevelLight(context.world, matrices.getWorld())
                .renderInto(matrices.getViewProjection(), buffers.getBuffer(RenderType.solid()));
        pose.popPose();
    }

    private record Pivot(double x, double y, double z) {}

    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    private record Client(PartialModel power, Pivot powerPivot, PartialModel brake, Pivot brakePivot) {
        static final Client SERIES_ZERO = new Client(part("s0", "power"), new Pivot(-1.875, 13.625, 10.6),
                part("s0", "brake"), new Pivot(18.25, 13.25, 10.15));
        static final Client N700S = new Client(part("n700s", "power"), new Pivot(2.625, 11.9, 8.85),
                part("n700s", "brake"), new Pivot(17.85, 11.75, 9));

        private static PartialModel part(String series, String part) {
            return PartialModel.of(new ResourceLocation(Samidare.MOD_ID,
                    "block/tram/shinkansen_" + series + "_cab_console_" + part));
        }
    }
}
