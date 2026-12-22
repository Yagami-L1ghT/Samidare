package com.l1ght.samidare.home;

import com.l1ght.samidare.block.BathtubBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.tabletop.Tabletop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.WeakHashMap;

/** A wire is an explicit, bounded, same-dimension reference, never a closest-device search. */
@EventBusSubscriber(modid = "samidare")
public final class HomeLinks {
    private record Selection(
            BlockPos pos, long expiry, java.lang.ref.WeakReference<HomeMemory> owner) {}

    private static final WeakHashMap<ServerPlayer, Selection> PAIRING = new WeakHashMap<>();

    static HomeMemory at(ServerLevel l, BlockPos p) {
        return p != null && l.hasChunkAt(p) && l.getBlockEntity(p) instanceof HomeMemory m
                ? m
                : null;
    }

    static void select(HomeBlock b, ServerLevel l, BlockPos p, ServerPlayer user) {
        var m = at(l, p);
        if (m == null) return;
        PAIRING.put(
                user,
                new Selection(
                        p.immutable(),
                        l.getGameTime() + 400,
                        new java.lang.ref.WeakReference<>(m)));
        user.displayClientMessage(Component.translatable("home.samidare.link." + b.id), true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pair(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer user)
                || !e.getItemStack().isEmpty()
                || e.getHand() != InteractionHand.MAIN_HAND
                || e.getUseBlock() == TriState.FALSE) return;
        var link = PAIRING.remove(user);
        if (link == null) return;
        var l = user.serverLevel();
        var p = link.pos;
        var q = e.getPos();
        var m = at(l, p);
        if (link.expiry < l.getGameTime()
                || m == null
                || m != link.owner.get()
                || m.isRemoved()
                || !user.mayBuild()
                || !l.mayInteract(user, p)
                || !l.mayInteract(user, q)
                || p.distSqr(q) > 32 * 32
                || !user.canInteractWithBlock(q, .25)
                || !l.hasChunkAt(q)) return;
        var s = l.getBlockState(p);
        var other = l.getBlockState(q);
        String id = Tabletop.id(s);
        if (other.getBlock() instanceof MultiBlock multi) {
            q = multi.anchorPos(other, q);
            if (!multi.isComplete(l, other, q) || !l.mayInteract(user, q)) return;
        }
        boolean valid =
                switch (id) {
                    case "water_heater" ->
                            other.getBlock() instanceof BathtubBlock
                                    || Tabletop.id(other).equals("unit_bath");
                    case "bath_controller" -> Tabletop.id(other).equals("water_heater");
                    case "game_console" -> p.distSqr(q) <= 64 && television(other);
                    default -> false;
                };
        if (!valid || p.distSqr(q) > 32 * 32 || HomePower.active(s)) return;
        if (id.equals("water_heater") && !permittedBath(l, q, user)) return;
        if (id.equals("bath_controller")) {
            var heater = at(l, q);
            if (heater == null || HomePower.active(other)) return;
            heater.source = p.immutable();
            heater.sync();
        }
        m.target = q.immutable();
        m.sync();
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        user.displayClientMessage(
                Component.translatable("home.samidare.paired", other.getBlock().getName()), true);
    }

    public static boolean television(BlockState s) {
        return switch (Tabletop.id(s)) {
            case "television", "television_wall" -> true;
            default -> false;
        };
    }

    static boolean item(
            HomeBlock b,
            BlockState s,
            Level level,
            BlockPos p,
            Player player,
            InteractionHand hand,
            BlockHitResult hit,
            ItemStack stack) {
        boolean remote =
                b.id.equals("game_console")
                        && stack.getItem() instanceof net.minecraft.world.item.BlockItem i
                        && Tabletop.id(i.getBlock().defaultBlockState()).equals("game_controller");
        boolean label =
                (b.id.equals("moving_carton") || b.id.equals("waste_sorting_unit"))
                        && stack.is(Items.NAME_TAG);
        if (!remote && !label) return false;
        if (level instanceof ServerLevel l
                && player instanceof ServerPlayer user
                && user.mayBuild()
                && l.mayInteract(user, p)
                && user.mayUseItemAt(p, hit.getDirection(), stack)) {
            var m = at(l, p);
            if (m == null) return true;
            if (remote) {
                if (!HomePower.active(s)) activate(b, s, l, p, user);
                else {
                    m.alternate = !m.alternate;
                    m.sync();
                }
            } else {
                int bins = b.id.equals("moving_carton") ? 1 : b.mode(s) < 3 ? 2 : 3;
                int index =
                        Math.clamp(
                                (int) (HomeBlock.local(s, p, hit.getLocation()).x * bins / 16),
                                0,
                                bins - 1);
                m.labels[index] =
                        stack.has(DataComponents.CUSTOM_NAME)
                                ? HomeMemory.label(stack.getHoverName().getString())
                                : "";
                m.sync();
            }
        }
        return true;
    }

    static void activate(HomeBlock b, BlockState s, ServerLevel l, BlockPos p, ServerPlayer user) {
        var m = at(l, p);
        if (m == null) return;
        if (b.id.equals("game_console")) {
            var next = b.with(s, b.mode(s) ^ 1);
            l.setBlockAndUpdate(p, next);
            if (m.target != null && l.hasChunkAt(m.target) && l.mayInteract(user, m.target)) {
                var tv = l.getBlockState(m.target);
                if (television(tv))
                    l.setBlockAndUpdate(
                            m.target,
                            tv.setValue(BlockStateProperties.LIT, HomePower.active(next)));
            }
            m.alternate = false;
            m.sync();
            return;
        }
        if (m.target == null) {
            select(b, l, p, user);
            return;
        }
        if (b.id.equals("water_heater")) {
            if (!HomePower.active(s)) select(b, l, p, user);
            return;
        }
        var heater = at(l, m.target);
        if (heater == null
                || !Tabletop.id(heater.getBlockState()).equals("water_heater")
                || !p.equals(heater.source)
                || !l.mayInteract(user, m.target)) {
            if (HomePower.active(s)) set(l, m, 2);
            user.displayClientMessage(Component.translatable("home.samidare.not_ready"), true);
            return;
        }
        if (HomePower.active(s) || HomePower.active(heater.getBlockState())) {
            set(l, heater, 0);
            set(l, m, 2);
            return;
        }
        if (!permittedBath(l, heater.target, user)) {
            user.displayClientMessage(Component.translatable("home.samidare.not_ready"), true);
            return;
        }
        var tub = l.getBlockState(heater.target);
        if (filled(tub)) {
            fill(l, heater.target, tub, false);
            set(l, m, 2);
            l.playSound(null, heater.target, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, .45f, 1);
            return;
        }
        heater.stamp = l.getGameTime() + 80;
        set(l, heater, 1);
        set(l, m, 0);
        heater.sync();
        HomePower.restart(l, m.target, heater.getBlockState().getBlock(), 80);
        HomePower.restart(l, p, b, 85);
        l.playSound(null, heater.target, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, .45f, 1);
    }

    private static void set(ServerLevel l, HomeMemory m, int index) {
        var s = m.getBlockState();
        var b = (HomeBlock) s.getBlock();
        int count = b.id.equals("water_heater") ? 2 : 3;
        l.setBlockAndUpdate(m.getBlockPos(), b.with(s, b.mode(s) / count * count + index));
    }

    private static boolean validBath(ServerLevel l, BlockPos q) {
        if (q == null || !l.hasChunkAt(q)) return false;
        var other = l.getBlockState(q);
        return (other.getBlock() instanceof BathtubBlock || Tabletop.id(other).equals("unit_bath"))
                && other.getBlock() instanceof MultiBlock bath
                && bath.anchorPos(other, q).equals(q)
                && bath.isComplete(l, other, q);
    }

    private static boolean permittedBath(ServerLevel l, BlockPos q, ServerPlayer user) {
        if (!validBath(l, q)) return false;
        var state = l.getBlockState(q);
        for (var cell : ((MultiBlock) state.getBlock()).cells(state, q)) {
            if (!l.getWorldBorder().isWithinBounds(cell) || !l.mayInteract(user, cell))
                return false;
        }
        return true;
    }

    public static boolean filled(BlockState s) {
        return s.getBlock() instanceof BathtubBlock
                ? s.getValue(BathtubBlock.FILLED)
                : s.getBlock() instanceof HomeBlock b
                        && b.id.equals("unit_bath")
                        && b.key(s).endsWith("_full");
    }

    private static void fill(ServerLevel l, BlockPos pos, BlockState tub, boolean full) {
        if (tub.getBlock() instanceof BathtubBlock bath)
            bath.setAll(l, tub, pos, s -> s.setValue(BathtubBlock.FILLED, full));
        else if (tub.getBlock() instanceof HomeBlock unit)
            unit.setAll(
                    l,
                    tub,
                    pos,
                    s ->
                            unit.with(
                                    s,
                                    full
                                            ? unit.key(s).replace("_empty", "_full")
                                            : unit.key(s).replace("_full", "_empty")));
    }

    static void finish(ServerLevel l, BlockPos p) {
        var m = at(l, p);
        if (m == null) return;
        if (m.getBlockState().getBlock() instanceof HomeBlock controller
                && controller.id.equals("bath_controller")
                && controller.key(m.getBlockState()).endsWith("_done")) {
            l.playSound(
                    null, p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, .38f, 1.19f);
            return;
        }
        if (!HomePower.active(m.getBlockState())) return;
        if (Tabletop.id(m.getBlockState()).equals("bath_controller")) {
            var heater = at(l, m.target);
            if (heater != null
                    && p.equals(heater.source)
                    && HomePower.active(heater.getBlockState())
                    && heater.stamp > l.getGameTime())
                l.scheduleTick(p, m.getBlockState().getBlock(), 20);
            else set(l, m, 2);
            return;
        }
        if (m.stamp > l.getGameTime()) {
            l.scheduleTick(
                    p, m.getBlockState().getBlock(), (int) Math.min(80, m.stamp - l.getGameTime()));
            return;
        }
        set(l, m, 0);
        var panel = at(l, m.source);
        if (panel == null
                || !p.equals(panel.target)
                || !Tabletop.id(panel.getBlockState()).equals("bath_controller")
                || !HomePower.active(panel.getBlockState())) return;
        if (!validBath(l, m.target)) {
            set(l, panel, 2);
            return;
        }
        var tub = l.getBlockState(m.target);
        if (!filled(tub)) fill(l, m.target, tub, true);
        set(l, panel, 1);
        HomePower.ding(l, m.source);
        HomePower.restart(l, m.source, panel.getBlockState().getBlock(), 5);
    }

    private HomeLinks() {}
}
