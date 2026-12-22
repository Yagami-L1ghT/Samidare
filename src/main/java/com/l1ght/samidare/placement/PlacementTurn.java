package com.l1ght.samidare.placement;

import com.l1ght.samidare.Samidare;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A one-click yaw preference, never a request to modify the world. The vanilla use packet
 * still supplies the hit, reach, item and interaction. No packets for aiming or spinning. */
@EventBusSubscriber(modid = Samidare.MOD_ID)
public final class PlacementTurn {
    public record Turn(InteractionHand hand, BlockPos support, Direction face, Direction look, boolean diagonal) implements CustomPacketPayload {
        public Turn(InteractionHand hand, BlockPos support, Direction face, Direction look) {
            this(hand,support,face,look,false);
        }
        static final Type<Turn> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "placement_turn"));
        static final StreamCodec<FriendlyByteBuf, Turn> CODEC = StreamCodec.of(
                (b, t) -> b.writeEnum(t.hand).writeBlockPos(t.support).writeEnum(t.face).writeEnum(t.look).writeBoolean(t.diagonal),
                b -> new Turn(b.readEnum(InteractionHand.class), b.readBlockPos(), b.readEnum(Direction.class), b.readEnum(Direction.class), b.readBoolean()));
        @Override public Type<Turn> type() { return TYPE; }
    }
    private record Pending(Turn turn, Item item, long tick) {}
    private record Click(InteractionHand hand, Vec3 point, Direction look, boolean diagonal) {}
    // Pending is server-thread only. Client and integrated server have distinct player objects.
    private static final Map<ServerPlayer, Pending> PENDING = new WeakHashMap<>();
    private static final Map<Player, Click> ACTIVE = Collections.synchronizedMap(new WeakHashMap<>());

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playToServer(Turn.TYPE, Turn.CODEC, (turn, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) receive(player, turn);
        });
    }
    public static void receive(ServerPlayer player, Turn turn) {
        PENDING.remove(player);
        Item held = player.getItemInHand(turn.hand).getItem();
        if (!turn.look.getAxis().isHorizontal() || player.isSpectator() || !(held instanceof BuildItem item) || !item.supportsPreview()
                || !player.canInteractWithBlock(turn.support, 1)) return;
        PENDING.put(player, new Pending(turn, held, player.level().getGameTime()));
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void bind(RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ACTIVE.remove(player);
        var pending = PENDING.remove(player);
        if (pending == null || player.level().getGameTime() - pending.tick > 3) return;
        var turn = pending.turn;
        if (!event.isCanceled() && pending.item == event.getItemStack().getItem() && event.getHand() == turn.hand
                && event.getPos().equals(turn.support) && event.getFace() == turn.face) bind(event, turn.look, turn.diagonal);
    }
    public static void bind(RightClickBlock event, Direction look) {
        bind(event,look,false);
    }
    public static void bind(RightClickBlock event, Direction look, boolean diagonal) {
        if (look == null) ACTIVE.remove(event.getEntity());
        else ACTIVE.put(event.getEntity(), new Click(event.getHand(), event.getHitVec().getLocation(), look, diagonal));
    }
    public static boolean diagonal(Player player, InteractionHand hand, Vec3 point) {
        var click=ACTIVE.get(player);
        return click!=null && click.hand==hand && click.point==point && click.diagonal;
    }
    public static Direction look(Player player, InteractionHand hand, Vec3 point) {
        var click = ACTIVE.get(player);
        // Both vanilla game modes pass the same hit object to the event and to UseOnContext.
        return click != null && click.hand == hand && click.point == point ? click.look : player.getDirection();
    }
    public static BlockPlaceContext orient(BlockPlaceContext context, Direction look) {
        if (look == context.getHorizontalDirection()) return context;
        return new BlockPlaceContext(context) {
            @Override public Direction getHorizontalDirection() { return look; }
            @Override public float getRotation() {
                return context.getRotation() + look.toYRot() - context.getHorizontalDirection().toYRot();
            }
        };
    }
    private PlacementTurn() {}
}
