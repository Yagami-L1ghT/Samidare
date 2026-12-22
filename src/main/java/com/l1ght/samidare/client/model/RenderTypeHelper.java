package com.l1ght.samidare.client.model;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;

public final class RenderTypeHelper {
    private RenderTypeHelper() {}
    public static RenderType getEntityRenderType(RenderType layer, boolean fabulous) {
        return layer == net.minecraft.client.renderer.rendertype.RenderTypes.translucentMovingBlock() ? Sheets.translucentBlockSheet() : Sheets.cutoutBlockSheet();
    }
}
