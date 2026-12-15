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

    /** General links remain opt-in per disc. Only canonical NetEase IDs can join automatically. */
    @SubscribeEvent
    public static void authorizeDeck(PlayerInteractEvent.RightClickBlock event) {
        var player = Minecraft.getInstance().player;
        if (player == null || event.getEntity() != player || event.getHand() != InteractionHand.MAIN_HAND
                || !player.level().isClientSide || !MusicSettings.clientExternal()) return;
        var pos = event.getPos();
        if (player.level().getBlockEntity(pos) instanceof TurntableBlock.Deck deck) {
            if (deck.disc().isEmpty()) {
                MusicTrack.from(player.level(), player.getMainHandItem()).filter(MusicTrack::publicDeckSong).ifPresent(CoverArt::request);
                return;
            }
            if (!player.getMainHandItem().isEmpty()) return;
            boolean needle = player.isSecondaryUseActive() || TurntableBlock.cueZone(deck.getBlockState().getValue(FacingBlock.FACING),
                    event.getHitVec().getLocation().subtract(Vec3.atLowerCornerOf(pos))
                            .subtract(0, com.l1ght.samidare.tabletop.SurfaceDevices.offset(deck.getBlockState(), player.level(), pos), 0));
            if (!needle && !deck.lowered()) return;
            MusicTrack.from(player.level(), deck.disc()).filter(MusicTrack::online).ifPresent(track -> {
                var session = NEARBY.computeIfAbsent(deck, block -> new DeckSession());
                if (!needle && !track.publicDeckSong() && (session.approvedTrack == null || session.ended)) {
                    player.displayClientMessage(Component.translatable("samidare.music.listen_link"), true);
                }
                session.approvedRevision = deck.discRevision();
                session.approvedTrack = track;
                session.ended = false;
                session.retryAt = 0;
                session.failures = 0;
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
        if (playing != null && (!player.isAlive() || !carriesPlayer(player) || !carriesRecording(player, playing))) clearPortable();
        // Keep one decoder available for the listener's MP3. A room full of decks must not
        // create a queue of background network jobs or let a distant unit drown out a close one.
        if (NEARBY.isEmpty()) return;
        DeckSession first = null, second = null;
        double nearest = Double.POSITIVE_INFINITY, next = Double.POSITIVE_INFINITY;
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
            double distance = deck.getBlockPos().distToCenterSqr(player.position());
            if (distance > RANGE * RANGE) {
                session.unhear();
                continue;
            }
            if (!session.candidate(deck)) continue;
            // Keep a playing deck through small distance ties. A deliberate local press takes
            // priority, but even explicitly authorised URLs share the two-deck budget.
            if (session.sound != null) distance *= .8;
            if (session.approvedTrack != null) distance -= RANGE * RANGE + 1;
            if (distance < nearest) {
                second = first; next = nearest;
                first = session; nearest = distance;
            } else if (distance < next) {
                second = session; next = distance;
            }
        }
        // Release old workers before requesting the new pair. A pause releases a network slot;
        // resuming joins the server clock rather than holding a decoder and a PCM queue forever.
        for (var session : NEARBY.values()) {
            if (session != first && session != second && session.sound != null && session.sound.online()) session.unhear();
        }
        for (var entry : NEARBY.entrySet()) {
            var deck = entry.getKey();
            if (deck.getBlockPos().distToCenterSqr(player.position()) > RANGE * RANGE) continue;
            var session = entry.getValue();
            session.update(deck, mc, player, session == first || session == second);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearPortable();
        NEARBY.values().forEach(DeckSession::clear);
        NEARBY.clear();
        activeWorld = null;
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

    private static boolean carriesRecording(LocalPlayer player, MusicTrack track) {
        if (track.online() && (!MusicSettings.clientExternal() || !track.available(player.level()))) return false;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(track.disc());
        for (var stack : player.getInventory().items) {
            if (stack.is(item) && MusicTrack.from(player.level(), stack).filter(track::sameRecording).isPresent()) return true;
        }
        var offhand = player.getOffhandItem();
        return offhand.is(item) && MusicTrack.from(player.level(), offhand).filter(track::sameRecording).isPresent();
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
        if (session == null || !MusicSettings.clientExternal()) return null;
        var track = session.recording(deck);
        return track != null && track.available(deck.getLevel()) ? CoverArt.get(session.artworkId) : null;
    }

    private static final class DeckSession {
        int revision = Integer.MIN_VALUE;
        int approvedRevision = Integer.MIN_VALUE;
        int labelRevision = Integer.MIN_VALUE;
        ItemStack labelDisc;
        int lastLookup;
        int nextCover;
        int retryAt, failures;
        boolean shared;
        String artworkId;
        int requested;
        boolean ended;
        boolean wasLowered;
        boolean showError;
        MusicTrack approvedTrack;
        MusicTrack recording;
        MusicSound sound;

        MusicTrack recording(TurntableBlock.Deck deck) {
            if (labelRevision != deck.discRevision() || labelDisc != deck.disc()
                    || recording == null && ticks - lastLookup >= 40) {
                labelRevision = deck.discRevision();
                labelDisc = deck.disc();
                lastLookup = ticks;
                recording = MusicTrack.from(deck.getLevel(), labelDisc).orElse(null);
                shared = recording != null && recording.publicDeckSong();
                artworkId = shared ? recording.netEaseSongId() : null;
                nextCover = ticks;
            }
            return recording;
        }

        boolean candidate(TurntableBlock.Deck deck) {
            if (revision != deck.revision()) {
                unhear();
                ended = false;
                failures = retryAt = 0;
                revision = deck.revision();
            }
            var track = recording(deck);
            if (track == null || track.online() && (!MusicSettings.clientExternal() || !track.available(deck.getLevel()))) {
                clear();
                return false;
            }
            if (approvedRevision != deck.discRevision() || approvedTrack != null && !approvedTrack.sameRecording(track)) {
                approvedTrack = null;
                showError = false;
            }
            if (!deck.lowered()) {
                wasLowered = false;
                failures = retryAt = 0;
                return false;
            }
            return track.online() && (shared || approvedTrack != null) && (!ended || !wasLowered)
                    && ticks >= retryAt && deck.elapsed() < deck.duration();
        }

        void update(TurntableBlock.Deck deck, Minecraft mc, LocalPlayer player, boolean nearbySource) {
            var track = recording;
            if (track == null || track.online() && (!MusicSettings.clientExternal() || !track.available(mc.level))) return;
            if (shared && ticks >= nextCover && (nearbySource || approvedTrack != null
                    || deck.getBlockPos().distToCenterSqr(player.position()) <= 64)) {
                // Joining an already populated chunk has no local insertion event. The label also
                // remains visible when the needle is lifted. Never do I/O in the renderer.
                nextCover = ticks + 100;
                CoverArt.request(track);
            }
            if (track.online() && !nearbySource) {
                unhear();
                if (!deck.lowered()) wasLowered = false;
                return;
            }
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
                    unhear();
                    // One delayed retry for a shared song, never replay a user-provided URL
                    // automatically after an error. Other decks may take the slot in the meantime.
                    if (shared && failures++ == 0) retryAt = ticks + 20 * 15;
                    else {
                        if (showError) fail(player);
                        ended = true;
                    }
                } else if (sound.started() && !mc.getSoundManager().isActive(sound)) {
                    unhear();
                    ended = true;
                } else sound.setPaused(false);
                return;
            }
            if (ended || deck.elapsed() >= deck.duration()) return;
            requested = ticks;
            // Starting at the cue point is exact for a new local press; a late listener joins at the current grooves.
            int offset = deck.elapsed() < 8 ? 0 : deck.elapsed();
            sound = play(MusicSound.forTurntable(track, deck.getBlockPos(), offset));
        }

        void unhear() {
            if (sound != null) sound.dispose();
            sound = null;
        }

        void clear() {
            unhear();
            approvedTrack = null;
            showError = false;
            wasLowered = false;
            failures = retryAt = 0;
        }
    }
}
