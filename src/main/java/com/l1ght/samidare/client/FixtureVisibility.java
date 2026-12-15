package com.l1ght.samidare.client;

import com.l1ght.samidare.block.CrossingBlock;
import com.l1ght.samidare.block.ParkingGateBlock;
import com.l1ght.samidare.block.konbini.AutoDoorBlockEntity;
import com.l1ght.samidare.board.DirectionBoardBlock;
import com.l1ght.samidare.city.CityFixtureBlock;
import com.l1ght.samidare.city.CityFixtureEntity;
import com.l1ght.samidare.screen.BillboardBlock;
import com.l1ght.samidare.screen.ScreenBlockEntity;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;

/** EntityCulling 1.10.5 tests the anchor cube, not the bounds of the moving assembly. */
final class FixtureVisibility {
    private FixtureVisibility() {}

    static void install() {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("entityculling")) return;
        var log = com.mojang.logging.LogUtils.getLogger();
        try {
            var api = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
            var mod = api.getField("instance").get(null);
            if (mod == null) {
                log.warn("EntityCulling is not initialized; skipping Samidare anchor compatibility");
                return;
            }
            Function<BlockEntity,Boolean> filter = FixtureVisibility::usesExtendedBounds;
            api.getMethod("addDynamicBlockEntityWhitelist", Function.class).invoke(mod, filter);
            log.info("Samidare articulated and multi-cell render bounds enabled for EntityCulling");
        } catch (ReflectiveOperationException | LinkageError | SecurityException e) {
            log.warn("EntityCulling anchor compatibility unavailable; keeping normal renderer bounds", e);
        }
    }

    // Invoked from a culling worker. Never query the world or the model manager here.
    static boolean usesExtendedBounds(BlockEntity entity) {
        if (entity instanceof CityFixtureEntity && entity.getBlockState().getBlock() instanceof CityFixtureBlock fixture) {
            var spec = fixture.spec();
            return CityFixtureModel.ARTICULATED.contains(spec.id()) || (spec.editable() && spec.cells() > 1);
        }
        return entity instanceof AutoDoorBlockEntity || entity instanceof CrossingBlock.Entity
                || entity instanceof ParkingGateBlock.Entity || entity instanceof DirectionBoardBlock.Entity
                || (entity instanceof ScreenBlockEntity && entity.getBlockState().getBlock() instanceof BillboardBlock);
    }
}
