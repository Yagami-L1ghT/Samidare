package com.l1ght.samidare.client;

import com.l1ght.samidare.client.sra.DynamicRenderPolicy;
import com.l1ght.samidare.client.sra.DynamicRenderPolicy.Part;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtureEntity;
import com.l1ght.samidare.city.CityFixturePackets;
import com.l1ght.samidare.city.CityFixtureSeats;
import com.l1ght.samidare.city.CityFixtures;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CityFixtureRenderer implements com.l1ght.samidare.client.Renderer261<CityFixtureEntity> {
    private final Font font;
    private final java.util.Map<BlockState,AABB> bounds = new java.util.concurrent.ConcurrentHashMap<>();

    CityFixtureRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
    }

    @Override
    public void render(CityFixtureEntity data, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = data.getLevel();
        var state = data.getBlockState();
        if (level == null || !(state.getBlock() instanceof CityFixtureBlock block)) return;
        var spec = block.spec();
        // long + float rounds the whole world clock to a float before assignment. On old
        // worlds even successive ticks can then have exactly the same animation time.
        double time = (double) level.getGameTime() + partialTick;
        int seats = data.seats();
        String phase = block.modelPose(state);
        double riderTime = time - 1;
        pose.pushPose();
        pose.translate(0,com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,level,data.getBlockPos()),0);
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-Shape.rotY(state.getValue(CityFixtureBlock.FACING))));
        pose.translate(-.5,0,-.5);
        if (data.hasCustomText() && data.text().size() == CityFixturePackets.fields(spec.id()).size()) {
            drawText(spec.id(), phase, data.text(), pose, buffers, light, data);
        }
        var model = CityFixtureModel.articulated(spec.id());
        if (model != null) {
            switch (spec.id()) {
                case "station_clock_double" -> {
                    double day = Math.floorMod(level.getDefaultClockTime(), 24000) + partialTick;
                    float hour = (float)((day / 1000 + 6) * 30 % 360);
                    float minute = (float)(day * .36 % 360);
                    rotate(model,phase,"front_hour",spec.pivot(phase,"front_hour"),Axis.ZP,hour-57,pose,buffers,light,overlay);
                    rotate(model,phase,"front_minute",spec.pivot(phase,"front_minute"),Axis.ZP,minute+38,pose,buffers,light,overlay);
                    rotate(model,phase,"rear_hour",spec.pivot(phase,"rear_hour"),Axis.ZP,57-hour,pose,buffers,light,overlay);
                    rotate(model,phase,"rear_minute",spec.pivot(phase,"rear_minute"),Axis.ZP,-38-minute,pose,buffers,light,overlay);
                }
                case "park_swing" -> {
                    for (int slot = 0; slot < 2; slot++) {
                        String group = slot == 0 ? "Suspension left" : "Suspension right";
                        rotate(model,phase,group,spec.pivot(phase,group),Axis.XP,CityFixtureSeats.swingAngle(seats,slot,riderTime),
                                pose,buffers,light,overlay);
                    }
                }
                case "park_seesaw" -> {
                    String group = "Rocker beam axis";
                    rotate(model,phase,group,spec.pivot(phase,group),Axis.ZP,CityFixtureSeats.seesawAngle(seats,riderTime),
                            pose,buffers,light,overlay);
                }
                case "park_spring_pony" -> {
                    String group = "Spring bending center";
                    rotate(model,phase,group,spec.pivot(phase,group),Axis.XP,CityFixtureSeats.ponyAngle(seats,riderTime),
                            pose,buffers,light,overlay);
                }
                case "coin_laundry_stack" -> {
                    if (phase.equals("running") || phase.contains("washer_running"))
                        drum(model,phase,"WASH",spec, time, 14,pose,buffers,light,overlay);
                    if (phase.equals("running") || phase.contains("dryer_running"))
                        drum(model,phase,"DRY",spec, time, 18,pose,buffers,light,overlay);
                }
                case "arcade_claw_machine" -> {
                    String previous = data.previousPose().isEmpty() || phase.equals("empty") ? phase : data.previousPose();
                    float t = Mth.clamp((float)((time-data.transitionStart()) / (phase.equals("ready") ? 10 : 15)),0,1);
                    t = t*t*(3-2*t);
                    moving(model,previous,phase,"claw",t,pose,buffers,light,overlay);
                    moving(model,previous,phase,"claw_bear",t,pose,buffers,light,overlay);
                }
                default -> {}
            }
        }
        pose.popPose();
    }

    private static void drum(CityFixtureModel model, String phase, String group, CityFixtures.Spec spec,
            double time, int speed, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Vec3 axis = spec.pivot(phase, group);
        rotate(model,phase,group,axis,Axis.ZP,(float)(time*speed%360),pose,buffers,light,overlay);
        for (int index = 0; index < 3; index++) {
            String fabric = group + " cloth " + index;
            Vec3 hinge = spec.pivot(phase, fabric);
            double cycle = (time * speed / (360 + index * 31) + index * .29) % 1;
            double lift = Math.min(1, cycle / .72);
            double fall = Math.max(0, (cycle - .72) / .28);
            double fallArc = 4 * fall * (1 - fall);
            // A lifter lifts each load, then the fabric pitches and drops as it leaves the wall.
            pose.pushPose();
            pose.translate(axis.x/16,axis.y/16,axis.z/16);
            pose.mulPose(Axis.ZP.rotationDegrees((float)((132 + index * 8) * (lift - fall))));
            pose.translate(-axis.x/16,(-axis.y + fallArc * .78)/16,-axis.z/16);
            rotate(model,phase,fabric,hinge,Axis.XP,(float)(9 * Math.sin(time*.33+index) + 22 * fallArc),pose,buffers,light,overlay);
            pose.popPose();
        }
    }

    private static void rotate(CityFixtureModel model, String phase, String group, Vec3 pivot, Axis axis, float angle,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(pivot.x/16,pivot.y/16,pivot.z/16);
        pose.mulPose(axis.rotationDegrees(angle));
        pose.translate(-pivot.x/16,-pivot.y/16,-pivot.z/16);
        moving(model,phase,phase,group,1,pose,buffers,light,overlay);
        pose.popPose();
    }

    private static void moving(CityFixtureModel model, String from, String phase, String group, float alpha,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var parts = model.movingBetween(from,phase,group,alpha);
        for (int layer = 0; layer < CityFixtureModel.ENTITY_LAYERS.size(); layer++) {
            var faces = parts.layer(layer);
            if (faces.isEmpty()) continue;
            var out = buffers.getBuffer(CityFixtureModel.ENTITY_LAYERS.get(layer));
            for (var face : faces) com.l1ght.samidare.client.model.Mesh261.quad(pose.last(),out,face,1,1,1,1,light,overlay);
        }
    }

    private void drawText(String fixture, String phase, List<String> fields, PoseStack pose, MultiBufferSource out, int light, CityFixtureEntity data) {
        switch (fixture) {
            case "tram_arrival_display" -> text(fields.getFirst(),16,5.87,6.24,24,2.8,
                    switch (phase) { case "express" -> 0xffffcd75; case "delay" -> 0xffff8b6a; default -> 0xffa1eab6; },
                    pose,out,LightCoordsUtil.FULL_BRIGHT);
            case "sports_scoreboard" -> {
                text(digits(fields.get(0)),23.46,19.53,6.19,8.2,6.3,0xffe7a865,pose,out,LightCoordsUtil.FULL_BRIGHT);
                text(digits(fields.get(1)),8.54,19.53,6.19,8.2,6.3,0xffe7a865,pose,out,LightCoordsUtil.FULL_BRIGHT);
            }
            case "school_duty_roster" -> {
                text(fields.getFirst(),8,12.27,14.68,10.8,1.87,0xfff2f1e0,pose,out,light);
                if (!DynamicRenderPolicy.draw(data, Part.ROSTER_FINE_PRINT)) return;
                for (int i = 0; i < 5; i++) {
                    text(fields.get(i+1),14.69-13.38*(.141+.176*i),7.75,14.68,1.87,1.05,0xff344f48,pose,out,light);
                }
            }
            case "clinic_queue_display" -> {
                text(fields.get(0),24.1,10.35,12.73,10.4,3.0,0xffade6c4,pose,out,LightCoordsUtil.FULL_BRIGHT);
                text(fields.get(1),24.1,6.05,12.73,9.0,2.35,0xffebb16a,pose,out,LightCoordsUtil.FULL_BRIGHT);
                text(fields.get(2).isBlank() ? "---" : fields.get(2),8.77,8.69,12.73,9.9,5.1,0xffade6c4,pose,out,LightCoordsUtil.FULL_BRIGHT);
            }
            default -> {}
        }
    }

    private static String digits(String value) {
        return value.length() == 1 ? "0" + value : value;
    }

    private void text(String text, double x, double y, double z, double width, double height, int color,
            PoseStack pose, MultiBufferSource out, int light) {
        if (text.isBlank()) return;
        int pixels = Math.max(1, font.width(text));
        float scale = (float)Math.min(width/pixels,height/8) / 16;
        pose.pushPose();
        pose.translate(x/16,y/16,z/16);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.scale(scale,scale,scale);
        font.drawInBatch(text,-pixels*.5f,-4,color,false,pose.last().pose(),out,Font.DisplayMode.POLYGON_OFFSET,0,light);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CityFixtureEntity data) {
        var state = data.getBlockState();
        if (!(state.getBlock() instanceof CityFixtureBlock block)) return new AABB(data.getBlockPos());
        var local = bounds.computeIfAbsent(state, key -> {
            AABB box = new AABB(BlockPos.ZERO);
            for (var cell : block.cells(key, BlockPos.ZERO)) box = box.minmax(new AABB(cell));
            return box.inflate(.25);
        });
        var pos = data.getBlockPos();
        double dy = data.getLevel() == null ? 0 : com.l1ght.samidare.tabletop.SurfaceDevices.offset(state,data.getLevel(),pos);
        return local.move(pos.getX(),pos.getY()+dy,pos.getZ());
    }
}
