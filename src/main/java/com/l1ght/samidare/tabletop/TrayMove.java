package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.home.HomeBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.eventbus.api.Event.Result;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/**
 * Two clicks; no portable inventory or transferable client data. A changed row invalidates the
 * move.
 */
@EventBusSubscriber(modid = "samidare")
public final class TrayMove {
    public record Pick(
            BlockPos source,
            BlockState state,
            long revision,
            long until,
            WeakReference<Level> world) {}

    private static final WeakHashMap<ServerPlayer, Pick> ARMED = new WeakHashMap<>();

    public static Pick pick(Level level, BlockPos p, BlockState s) {
        var row = SurfaceStore.read(level, p, s);
        return new Pick(
                p.immutable(),
                s,
                row == null ? 0 : row.revision,
                level.getGameTime() + 300,
                new WeakReference<>(level));
    }

    public static void select(ServerPlayer user, BlockPos p, BlockState s) {
        ARMED.put(user, pick(user.level(), p, s));
        user.displayClientMessage(Component.translatable("home.samidare.move"), true);
    }

    public static boolean valid(Player user, Pick move, BlockHitResult hit) {
        var l = user.level();
        var src = move.source;
        var p = hit.getBlockPos();
        var dst = p.above();
        if (l != move.world.get()
                || l.getGameTime() > move.until
                || hit instanceof SurfaceTarget
                || hit.getDirection() != Direction.UP
                || !user.mayBuild()
                || user.isSpectator()
                || !l.hasChunkAt(src)
                || !l.hasChunkAt(dst)
                || l.isOutsideBuildHeight(dst)
                || !l.getWorldBorder().isWithinBounds(dst)
                || !user.canReach(p, .25)
                || !user.canReach(src, .5)
                || !l.mayInteract(user, p)
                || !l.mayInteract(user, src)
                || !l.mayInteract(user, dst)
                || !user.mayUseItemAt(dst, Direction.UP, user.getMainHandItem())
                || l.getBlockState(src) != move.state
                || !l.isEmptyBlock(dst)
                || SurfaceStore.raw(l, dst) != null) return false;
        var tray = SurfaceStore.read(l, src, move.state);
        var base = l.getBlockState(p);
        if (!(move.state.getBlock() instanceof HomeBlock b)
                || !b.id.equals("serving_tray")
                || !Tabletop.isTable(base)
                || SurfaceDevices.height(move.state, base) < 0
                || !SurfaceActions.clearOfProps(user.level(), p, move.state)
                || !l.isUnobstructed(
                        move.state, dst, net.minecraft.world.phys.shapes.CollisionContext.empty()))
            return false;
        if (tray == null) return move.revision == 0;
        if (tray.revision != move.revision || !tray.editable()) return false;
        for (var part : tray.geometry(move.state, l, dst).parts()) {
            if (part.outline().bounds().maxY > 1 && !l.isEmptyBlock(dst.above())) return false;
            if (!l.isUnobstructed(null, part.outline().move(dst.getX(), dst.getY(), dst.getZ())))
                return false;
        }
        return true;
    }

    static boolean commit(ServerPlayer user, Pick move, BlockHitResult hit) {
        var l = user.serverLevel();
        var src = move.source;
        var dst = hit.getBlockPos().above();
        if (!valid(user, move, hit) || !SurfaceTarget.visibleTop(user, hit)) return false;
        var cancelled =
                net.minecraftforge.common.ForgeHooks.onBlockBreakEvent(
                        l, user.gameMode.getGameModeForPlayer(), user, src);
        if (cancelled < 0 || !valid(user, move, hit)) return false;
        var snapshot =
                net.minecraftforge.common.util.BlockSnapshot.create(l.dimension(), l, dst);
        var tray = SurfaceStore.read(l, src, move.state);
        // Stage an empty shell first; no payload is removed until the destination accepts it.
        if (!l.setBlock(dst, move.state, Block.UPDATE_CLIENTS)
                || l.getBlockState(dst) != move.state) return false;
        if (net.minecraftforge.event.ForgeEventFactory.onBlockPlace(user, snapshot, Direction.UP)
                || l.getBlockState(dst) != move.state
                || l.getBlockState(src) != move.state
                || SurfaceStore.raw(l, src) != tray
                || SurfaceStore.raw(l, dst) != null) {
            if (l.getBlockState(dst) == move.state && SurfaceStore.raw(l, dst) == null)
                snapshot.restore(true, false);
            return false;
        }
        if (tray != null && !SurfaceStore.replace(l, src, tray, tray.owner, java.util.List.of())) {
            l.removeBlock(dst, false);
            return false;
        }
        if (!l.setBlock(src, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)) {
            if (tray != null) SurfaceStore.replace(l, src, null, tray.owner, tray.pieces);
            l.removeBlock(dst, false);
            return false;
        }
        if (tray != null
                && (l.getBlockState(dst) != move.state
                        || !SurfaceStore.replace(l, dst, null, tray.owner, tray.pieces))) {
            for (var piece : tray.pieces) Block.popResource(l, dst, SurfaceActions.item(piece));
        }
        l.updateNeighborsAt(src, move.state.getBlock());
        l.updateNeighborsAt(dst, move.state.getBlock());
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void confirm(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer user)
                || e.getHand() != InteractionHand.MAIN_HAND) return;
        var move = ARMED.remove(user);
        if (move == null
                || !e.getItemStack().isEmpty()
                || e.getUseBlock() == Result.DENY
                || move.world.get() != user.level()
                || move.until < user.level().getGameTime()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!e.getPos().equals(move.source) && !commit(user, move, e.getHitVec())) {
            if (user.connection != null && user.level().hasChunkAt(move.source))
                user.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(
                        user.level(), move.source));
            user.displayClientMessage(
                    Component.translatable("tooltip.samidare.tabletop.blocked"), true);
        }
    }

    private TrayMove() {}
}
