package com.l1ght.samidare.client.sra;

import com.l1ght.samidare.client.settings.ClientSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Draw policy for optional sub-passes only. No entity list, tick callback or animation clock.
 *  The vanilla renderer still owns visibility and draws all structural and functional parts. */
public final class DynamicRenderPolicy {
    public enum Part {
        HOME_DETAIL(24), BLADE_TIPS(32), ROSTER_FINE_PRINT(32), INDIVIDUAL_LIGHT(40), COVER_ART(48);

        private final double distanceSquared;
        Part(int distance) { distanceSquared = distance * distance; }
    }

    private DynamicRenderPolicy() {}

    public static boolean draw(BlockEntity entity, Part part) {
        if (!ClientSettings.dynamic() || entity.getLevel() == null) return true;
        var mc = Minecraft.getInstance();
        if (entity.getLevel() != mc.level) return true;
        var camera = mc.gameRenderer.getMainCamera();
        return !camera.isInitialized() || entity.getBlockPos().distToCenterSqr(camera.getPosition()) <= part.distanceSquared;
    }
}
