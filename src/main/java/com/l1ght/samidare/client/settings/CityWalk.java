package com.l1ght.samidare.client.settings;

import com.l1ght.samidare.Samidare;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** CITY WALK v4: one camera plate, two grades and a 62° cut shared by the title and the backdrop. */
final class CityWalk {
    static final int INK = 0xff0b0c12, NAVY = 0xff0b1a4f, DEEP = 0xff0f2a8a;
    static final int BLUE = 0xff1747e6, WHITE = 0xfff4f7fb, RED = 0xffd8262f;
    static final float SLOPE = (float) (1 / Math.tan(Math.toRadians(62)));
    private static final ResourceLocation CITY = image("city"), TYPE = image("type"), WATER = image("water");

    private CityWalk() {}

    private static ResourceLocation image(String name) {
        return new ResourceLocation(Samidare.MOD_ID, "textures/gui/settings/" + name + ".png");
    }

    static float ease(long elapsed, int duration) {
        float t = net.minecraft.util.Mth.clamp((float) elapsed / duration, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** Coords are in scaled GUI pixels. Draw the real edge, not a staircase of horizontal fills. */
    static void band(GuiGraphics g, float x, float y, float w, float h, int color) {
        float dx = h * SLOPE;
        strip(g, x + dx, y, w - dx, h, SLOPE, color);
    }

    /** x is the top-left corner; w is the width at every scanline, even for a very thin rail. */
    static void strip(GuiGraphics g, float x, float y, float w, float h, float slope, int color) {
        float bottom = x - h * slope;
        var m = g.pose().last().pose();
        var quad = g.bufferSource().getBuffer(RenderType.gui());
        quad.vertex(m, x, y, 0).color(color).endVertex();
        quad.vertex(m, bottom, y+h, 0).color(color).endVertex();
        quad.vertex(m, bottom+w, y+h, 0).color(color).endVertex();
        quad.vertex(m, x+w, y, 0).color(color).endVertex();
    }

    static float restingCut(int w, int h, float y) {
        return Math.min(w * .84f, w * .53f + h * .75f * SLOPE) - y * SLOPE;
    }

    private static final float LOGO_RATIO = 212f / 172f;

    static float headerX(int x, int markHeight) {
        return x + markHeight * (LOGO_RATIO + .17f);
    }

    static void backdrop(GuiGraphics g, int w, int h, int x, int top, int markHeight, int focus, long age, long focusAge) {
        float edge = restingCut(w, h, 0) + w * .09f * (1 - ease(age, 280));
        float end = edge - h * SLOPE;
        float cropX = Math.min(1, w * 9f / (16 * h)), cropY = Math.min(1, h * 16f / (9 * w));
        float u = .5f - cropX / 2, v = .25f - cropY / 4;
        float du = cropX / w;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            // Render each side only once. UVs on both sides are in the same space.
            var plate = begin(CITY);
            float whiteBottom = Math.min(h, edge / SLOPE);
            slice(g, plate, 0, 0, edge, Math.max(0,end), 0, whiteBottom, u, du, v, v + cropY*whiteBottom/(2*h), -1);
            slice(g, plate, edge, end, w, w, 0, h, u, du, v+.5f, v+.5f+cropY/2, -1);
            BufferUploader.drawWithShader(plate.end());
            var water = begin(WATER);
            float rise = .06f + .025f * (float) Math.sin(age * .00075);
            float drift = .09f - .07f * (float) Math.sin(age * .000105);
            slice(g, water, edge, end, w, w, 0, h, drift, .82f/w, rise, rise+.88f, -1);
            BufferUploader.drawWithShader(water.end());
            var type = begin(TYPE);
            float mark = markHeight * LOGO_RATIO;
            float left = x - (1 - ease(age, 175)) * mark;
            glyph(g, type, left, top, mark, markHeight, 804, 4, 212, 172, -1);
            float redWidth = markHeight * .65f, redHeight = markHeight * .23f;
            float tagX = headerX(x, markHeight);
            glyph(g, type, tagX, top, markHeight * 2.1f, markHeight * .136f, 0, 378, 456, 28, INK);
            float num = Math.min(h * .178f, (w-edge) * .74f);
            float right = w - x + (1 - ease(focusAge, 175)) * num * .35f;
            glyph(g, type, right-num, top+3, num, num*.97f, (focus%6)*133, 166+(focus/6)*256, 130, 151, WHITE);
            glyph(g, type, right-num*1.17f, top+num*1.11f, num*1.17f, num*.115f, (focus%6)*170, 337+(focus/6)*256, 166, 19, WHITE);
            // A single wordmark, clipped twice. Its color breaks exactly at the moving image boundary.
            float wordWidth = Math.min(w * .585f, Math.max(h * 1.02f, w * .54f));
            float wordHeight = Math.min(h * .179f, wordWidth / 5.1f);
            float tx = x - (1 - ease(age-50, 245)) * wordWidth * .4f;
            float ty = h * .973f - wordHeight;
            float cutA = net.minecraft.util.Mth.clamp(edge - ty*SLOPE, tx, tx+wordWidth);
            float cutB = net.minecraft.util.Mth.clamp(edge - (ty+wordHeight)*SLOPE, tx, tx+wordWidth);
            float rate = .75f / wordWidth;
            slice(g, type, tx, tx, cutA, cutB, ty, ty+wordHeight, -tx*rate, rate, 0, 156f/1024, BLUE);
            slice(g, type, cutA, cutB, tx+wordWidth, tx+wordWidth, ty, ty+wordHeight, -tx*rate, rate, 0, 156f/1024, WHITE);
            BufferUploader.drawWithShader(type.end());

            float tagY = top + markHeight - redHeight;
            band(g, tagX, tagY, redWidth, redHeight, RED);
            for (int i=0; i<8; i++) band(g, tagX+redWidth+(i+1)*redHeight*.48f, tagY+redHeight*.32f,
                    redHeight*.4f, redHeight*.36f, INK);
            g.flush();
            RenderSystem.enableBlend();
            var tag = begin(TYPE);
            glyph(g, tag, tagX+redWidth*.25f, tagY+redHeight*.23f, redWidth*.5f, redHeight*.54f, 470, 378, 78, 32, WHITE);
            BufferUploader.drawWithShader(tag.end());
        } finally {
            RenderSystem.disableBlend();
        }
        int corner = Math.max(4, top/2);
        g.fill(corner,corner,corner*2,corner+1,INK);
        g.fill(corner,corner,corner+1,corner*2,INK);
        g.fill(w-corner*2,corner,w-corner,corner+1,WHITE);
        g.fill(w-corner-1,corner,w-corner,corner*2,WHITE);
    }

    private static BufferBuilder begin(ResourceLocation texture) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        return b;
    }

    private static void glyph(GuiGraphics g, BufferBuilder quad, float x, float y, float w, float h,
                              int u, int v, int tw, int th, int color) {
        float rate = tw / (1024f*w);
        slice(g, quad, x, x, x+w, x+w, y, y+h, u/1024f-x*rate, rate, v/1024f, (v+th)/1024f, color);
    }

    private static void slice(GuiGraphics g, BufferBuilder quad, float lt, float lb, float rt, float rb,
                              float top, float bottom, float u, float rate, float v0, float v1, int color) {
        var m = g.pose().last().pose();
        quad.vertex(m,lt,top,0).uv(u+lt*rate,v0).color(color).endVertex();
        quad.vertex(m,lb,bottom,0).uv(u+lb*rate,v1).color(color).endVertex();
        quad.vertex(m,rb,bottom,0).uv(u+rb*rate,v1).color(color).endVertex();
        quad.vertex(m,rt,top,0).uv(u+rt*rate,v0).color(color).endVertex();
    }
}
