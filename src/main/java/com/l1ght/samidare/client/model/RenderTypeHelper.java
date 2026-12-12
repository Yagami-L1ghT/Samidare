package com.l1ght.samidare.client.model;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;

public final class RenderTypeHelper {
    private RenderTypeHelper() {}
    public static RenderType getEntityRenderType(RenderType layer, boolean fabulous) {
        return layer == RenderType.translucent() ? Sheets.translucentCullBlockSheet() : Sheets.cutoutBlockSheet();
    }
}
