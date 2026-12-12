package com.l1ght.samidare.client.music;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.music.MusicPlayers;
import com.l1ght.samidare.music.MusicSettings;
import com.l1ght.samidare.music.MusicTrack;
import com.l1ght.samidare.music.TurntableBlock;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.TickEvent.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.event.sound.PlayStreamingSourceEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Samidare.MOD_ID, value = Dist.CLIENT)
public final class MusicClient {
    private static final int RANGE = 22;
    private static final int TIMEOUT = 20 * 25;
    private static final Map<TurntableBlock.Deck, DeckSession> NEARBY = new IdentityHashMap<>();
    private static ClientLevel activeWorld;
    private static MusicTrack playing;
    private static MusicSound portable;
    private static int portableRequested;
    private static int ticks;
    private static int titleSince;
    private static boolean useHeld;
    private static boolean attackHeld;

    private MusicClient() {}

    public static void install() {
        TurntableBlock.observeClient(deck -> {
            if (deck.isRemoved() || deck.disc().isEmpty()) {
                var old = NEARBY.remove(deck);
                if (old != null) old.clear();
            } else {
                NEARBY.computeIfAbsent(deck, block -> new DeckSession());
            }
        });
    }

    public static MusicTrack displayTrack() { return playing; }
    public static boolean displayPaused() { return portable == null || portable.pausedByPlayer(); }
    public static boolean displayBuffering() { return portable != null && !portable.started() && !portable.failed(); }
    public static int titleAge() { return ticks - titleSince; }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.screen != null || player.isSpectator()) return;
        boolean main = player.getMainHandItem().is(MusicPlayers.mp3.get());
        if (!main && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().is(MusicPlayers.mp3.get()))) return;
        if (event.isUseItem() && event.getHand() == (main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND)) {
            event.setSwingHand(false);
            event.setCanceled(true);
            if (!useHeld) control(player, player.isShiftKeyDown() ? 1 : 0);
            useHeld = true;
        } else if (event.isAttack() && player.isShiftKeyDown()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            if (!attackHeld) control(player, -1);
            attackHeld = true;
        }
    }

    private static List<MusicTrack> recordingList(LocalPlayer player) {
        var list = new ArrayList<MusicTrack>();
        for (ItemStack item : player.getInventory().items) addTrack(player, item, list);
        addTrack(player, player.getOffhandItem(), list);
        return list;
    }

    private static void addTrack(LocalPlayer player, ItemStack item, List<MusicTrack> list) {
        MusicTrack.from(player.level(), item).ifPresent(track -> {
            if ((!track.online() || MusicSettings.clientExternal()) && list.stream().noneMatch(track::sameRecording)) list.add(track);
        });
    }

    private static void control(LocalPlayer player, int step) {
        var list = recordingList(player);
        if (list.isEmpty()) {
            clearPortable();
            player.displayClientMessage(Component.translatable("samidare.music.no_discs"), true);
            return;
        }
        int active = -1;
        if (playing != null) for (int i = 0; i < list.size(); i++) {
            if (list.get(i).sameRecording(playing)) { active = i; break; }
        }
        if (step == 0 && portable != null && active >= 0) {
            portable.setPaused(!portable.pausedByPlayer());
            return;
        }
        int next = active < 0 ? (step < 0 ? list.size() - 1 : 0) : Math.floorMod(active + step, list.size());
        if (step != 0 && next == active && portable != null) return;
        if (portable != null) portable.dispose();
        playing = list.get(next);
        titleSince = ticks;
        portableRequested = ticks;
        portable = play(MusicSound.forMp3(playing));
    }

    /** An external URL provided by another player never connects merely because a chunk loaded. */
    @SubscribeEvent
    public static void authorizeDeck(PlayerInteractEvent.RightClickBlock event) {
        var player = Minecraft.getInstance().player;
        if (player == null || event.getEntity() != player || event.getHand() != InteractionHand.MAIN_HAND
                || !player.level().isClientSide || !MusicSettings.clientExternal()) return;
        var pos = event.getPos();
        if (player.level().getBlockEntity(pos) instanceof TurntableBlock.Deck deck) {
            if (deck.disc().isEmpty()) {
                // Inserting a linked disc permits its cover only, not playback.
                MusicTrack.from(player.level(), player.getMainHandItem()).filter(MusicTrack::online).ifPresent(CoverArt::request);
                return;
            }
            if (!player.getMainHandItem().isEmpty()) return;
            boolean needle = player.isSecondaryUseActive() || TurntableBlock.cueZone(deck.getBlockState().getValue(FacingBlock.FACING),
                    event.getHitVec().getLocation().subtract(Vec3.atLowerCornerOf(pos)));
            if (!needle && !deck.lowered()) return;
            MusicTrack.from(player.level(), deck.disc()).filter(MusicTrack::online).ifPresent(track -> {
                var session = NEARBY.computeIfAbsent(deck, block -> new DeckSession());
                if (!needle && (session.approvedTrack == null || session.ended)) {
                    player.displayClientMessage(Component.translatable("samidare.music.listen_link"), true);
                }
                session.approvedRevision = deck.discRevision();
                session.approvedTrack = track;
                session.ended = false;
                session.showError = true;
            });
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent event) {
        if (event.phase != net.neoforged.neoforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        ++ticks;
        if (!mc.options.keyUse.isDown()) useHeld = false;
        if (!mc.options.keyAttack.isDown()) attackHeld = false;
        var player = mc.player;
        if (mc.level != activeWorld) {
            clearPortable();
            activeWorld = mc.level;
            CoverArt.releaseAll();
        }
        if (player == null || mc.level == null) return;
        if (portable != null && (portable.failed() || timedOut(portable, portableRequested))) {
            fail(player);
            portable.dispose();
            portable = null;
        } else if (portable != null && portable.started() && !mc.getSoundManager().isActive(portable)) {
            portable.dispose();
            portable = null;
        }
        if (ticks % 5 != 0 || mc.isPaused()) return;
        if (playing != null && (!player.isAlive() || !carriesPlayer(player)
                || recordingList(player).stream().noneMatch(playing::sameRecording))) clearPortable();
        var iterator = NEARBY.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var deck = entry.getKey();
            var session = entry.getValue();
            if (deck.isRemoved() || deck.getLevel() != mc.level || deck.disc().isEmpty()) {
                session.clear();
                iterator.remove();
                continue;
            }
            if (player.distanceToSqr(Vec3.atCenterOf(deck.getBlockPos())) > RANGE * RANGE) session.unhear();
            else session.update(deck, mc, player);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearPortable();
        NEARBY.values().forEach(DeckSession::clear);
        NEARBY.clear();
        CoverArt.releaseAll();
    }

    @SubscribeEvent
    public static void streaming(PlayStreamingSourceEvent event) { MusicSound.attach(event.getSound(), event.getChannel()); }

    @SubscribeEvent
    public static void buffered(PlaySoundSourceEvent event) { MusicSound.attach(event.getSound(), event.getChannel()); }

    private static void clearPortable() {
        if (portable != null) portable.dispose();
        portable = null;
        playing = null;
    }

    private static boolean carriesPlayer(LocalPlayer player) {
        var item = MusicPlayers.mp3.get();
        return player.getOffhandItem().is(item) || player.getInventory().items.stream().anyMatch(stack -> stack.is(item));
    }

    private static boolean timedOut(MusicSound sound, int requested) {
        return !sound.started() && ticks - requested >= TIMEOUT;
    }

    private static MusicSound play(MusicSound sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    private static void fail(LocalPlayer local) {
        local.displayClientMessage(Component.translatable("samidare.music.unavailable"), true);
    }

    static net.minecraft.resources.ResourceLocation cover(TurntableBlock.Deck deck) {
        var session = NEARBY.get(deck);
        return session == null || !MusicSettings.clientExternal() ? null : CoverArt.get(session.recording(deck));
    }

    private static final class DeckSession {
        int revision = Integer.MIN_VALUE;
        int approvedRevision = Integer.MIN_VALUE;
        int labelRevision = Integer.MIN_VALUE;
        int requested;
        boolean ended;
        boolean wasLowered;
        boolean showError;
        MusicTrack approvedTrack;
        MusicTrack recording;
        MusicSound sound;

        MusicTrack recording(TurntableBlock.Deck deck) {
            if (labelRevision != deck.discRevision()) {
                labelRevision = deck.discRevision();
                recording = MusicTrack.from(deck.getLevel(), deck.disc()).orElse(null);
            }
            return recording;
        }

        void update(TurntableBlock.Deck deck, Minecraft mc, LocalPlayer player) {
            if (revision != deck.revision()) {
                unhear();
                ended = false;
                revision = deck.revision();
            }
            if (approvedRevision != deck.discRevision() || approvedTrack != null
                    && (!MusicSettings.clientExternal() || !approvedTrack.available(mc.level))) approvedTrack = null;
            if (sound != null && sound.online() && approvedTrack == null) unhear();
            if (!deck.lowered()) {
                wasLowered = false;
                if (sound != null) {
                    if (deck.duration() > 0 && deck.elapsed() >= deck.duration()) unhear();
                    else sound.setPaused(true);
                }
                return;
            }
            if (!wasLowered) ended = false;
            wasLowered = true;
            if (sound != null) {
                if (sound.failed() || timedOut(sound, requested)) {
                    if (showError) fail(player);
                    unhear();
                    ended = true;
                } else if (sound.started() && !mc.getSoundManager().isActive(sound)) {
                    unhear();
                    ended = true;
                } else sound.setPaused(false);
                return;
            }
            if (ended || deck.elapsed() >= deck.duration()) return;
            MusicTrack.from(deck.getLevel(), deck.disc()).ifPresent(track -> {
                if (track.online()) {
                    if (!MusicSettings.clientExternal() || approvedTrack == null || !approvedTrack.sameRecording(track)) return;
                    CoverArt.request(track);
                }
                requested = ticks;
                // Starting at the cue point is exact for a new local press; a late listener joins at the current grooves.
                int offset = deck.elapsed() < 8 ? 0 : deck.elapsed();
                sound = play(MusicSound.forTurntable(track, deck.getBlockPos(), offset));
            });
        }

        void unhear() {
            if (sound != null) sound.dispose();
            sound = null;
        }

        void clear() {
            unhear();
            approvedTrack = null;
        }
    }
}
