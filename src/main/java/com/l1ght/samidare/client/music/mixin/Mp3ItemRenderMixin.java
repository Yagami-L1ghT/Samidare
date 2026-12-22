package com.l1ght.samidare.client.music.mixin;

import com.l1ght.samidare.client.music.MusicClient;
import com.l1ght.samidare.client.music.LcdTitle;
import com.l1ght.samidare.music.MusicPlayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import com.l1ght.samidare.client.Draw261;
import com.l1ght.samidare.client.music.Display261;
import com.l1ght.samidare.client.model.SceneModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class Mp3ItemRenderMixin {
    @Unique private static final Identifier SAMIDARE_BACKLIGHT = MusicPlayers.id("textures/music/mp3_backlight.png");
    @Unique private static final float SCREEN_Z = 10.31066017f / 16;

    @Inject(method = "updateForTopItem", at = @At("RETURN"))
    private void samidare$drawLcd(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
            net.minecraft.world.level.Level level, net.minecraft.world.entity.ItemOwner owner, int seed, CallbackInfo ci) {
        if (!context.firstPerson() || !stack.is(MusicPlayers.mp3.get()) || state.isEmpty()) return;
        var pose=new PoseStack();
        var buffers=new Draw261();
        var track = MusicClient.displayTrack();
        if (track == null) return;
        var client = Minecraft.getInstance();
        var font = client.font;
        pose.pushPose();
        var panel = buffers.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucentEmissive(SAMIDARE_BACKLIGHT, false));
        float l = -2.5f / 16, r = 7f / 16, b = 7.25f / 16, t = 8.75f / 16;
        int brightness = MusicClient.displayPaused() ? 0xffbbcdee : 0xffffffff;
        samidare$pixel(panel, pose.last(), l, b, 0, 1, brightness);
        samidare$pixel(panel, pose.last(), r, b, 1, 1, brightness);
        samidare$pixel(panel, pose.last(), r, t, 1, 0, brightness);
        samidare$pixel(panel, pose.last(), l, t, 0, 0, brightness);
        // In item model coordinates: y points up, while font baselines point down.
        pose.translate(-2.14 / 16, 8.55 / 16, SCREEN_Z + .0015);
        pose.scale(.008f, -.008f, .008f);
        var lcd = pose.last().pose();
        int blueWhite = MusicClient.displayPaused() ? 0xffa5b7e6 : 0xffd0e4ff;
        String status = MusicClient.displayBuffering() ? "·" : MusicClient.displayPaused() ? "Ⅱ" : "▶";
        font.drawInBatch(status, 0, 0, blueWhite, false, lcd, buffers, Font.DisplayMode.NORMAL, 0, LightCoordsUtil.FULL_BRIGHT);
        LcdTitle.render(font, track.songTitle(), MusicClient.titleAge() + client.getDeltaTracker().getGameTimeDeltaPartialTick(false),
                8, 71, blueWhite, lcd, buffers);
        pose.popPose();
        var base=com.l1ght.samidare.client.model.ItemLayers261.first(state);
        var display=state.newLayer();
        display.setItemTransform(base.samidare$transform());
        display.setLocalTransform(base.samidare$local());
        display.setupSpecialModel(new Display261(buffers),buffers);
        state.setAnimated();
    }

    @Unique
    private static void samidare$pixel(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float u, float v, int color) {
        vertices.addVertex(pose, x, y, SCREEN_Z + .0007f).setUv(u, v).setColor(color)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }
}
