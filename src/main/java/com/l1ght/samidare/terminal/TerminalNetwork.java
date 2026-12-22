package com.l1ght.samidare.terminal;

import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.konbini.ShelfBlock;
import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.urban.StreetKit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.phys.Vec3;
import com.l1ght.samidare.platform.Messages;

public final class TerminalNetwork {
    public enum Status { COMPLETE, UNAVAILABLE, DISABLED, FUNDS, SPACE, CLOSED }
    public enum GuideStatus { STARTED, STOPPED, BAD_ORIGIN, CLOSED }

    public record Open(Terminals.Device device, InteractionHand hand, BlockPos desk,
                       Direction direction, String selected, long session, boolean copper, Guide guide) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(Terminals.id("terminal_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((out, data) -> {
                    out.writeEnum(data.device).writeEnum(data.hand);
                    out.writeNullable(data.desk, (buf, pos) -> buf.writeBlockPos(pos));
                    out.writeEnum(data.direction).writeUtf(data.selected, 96);
                    out.writeLong(data.session).writeBoolean(data.copper);
                    out.writeNullable(data.guide, Guide.CODEC);
                },
                in -> new Open(in.readEnum(Terminals.Device.class), in.readEnum(InteractionHand.class),
                        in.readNullable(buf -> buf.readBlockPos()),
                        in.readEnum(Direction.class), in.readUtf(96), in.readLong(), in.readBoolean(), in.readNullable(Guide.CODEC)));
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Order(long session, int sequence, String item, int count, boolean copper,
                        Props.Goods goods) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(Terminals.id("terminal_order"));
        public static final StreamCodec<FriendlyByteBuf, Order> CODEC = StreamCodec.of((out, data) -> {
                    out.writeLong(data.session);
                    out.writeVarInt(data.sequence).writeUtf(data.item, 96).writeVarInt(data.count).writeBoolean(data.copper);
                    out.writeNullable(data.goods, (buf, goods) -> buf.writeEnum(goods));
                },
                in -> new Order(in.readLong(), in.readVarInt(), in.readUtf(96), in.readVarInt(), in.readBoolean(),
                        in.readNullable(buf -> buf.readEnum(Props.Goods.class))));
        @Override public Type<Order> type() { return TYPE; }
    }

    public record Receipt(long session, int sequence, Status status) implements CustomPacketPayload {
        public static final Type<Receipt> TYPE = new Type<>(Terminals.id("terminal_receipt"));
        public static final StreamCodec<FriendlyByteBuf, Receipt> CODEC = StreamCodec.of((out, data) -> {
                    out.writeLong(data.session);
                    out.writeVarInt(data.sequence).writeEnum(data.status);
                },
                in -> new Receipt(in.readLong(), in.readVarInt(), in.readEnum(Status.class)));
        @Override public Type<Receipt> type() { return TYPE; }
    }

    public record Follow(long session, String example, Direction direction, BlockPos support) implements CustomPacketPayload {
        public static final Type<Follow> TYPE = new Type<>(Terminals.id("terminal_follow"));
        public static final StreamCodec<FriendlyByteBuf, Follow> CODEC = StreamCodec.of((out, data) -> {
                    out.writeLong(data.session);
                    out.writeUtf(data.example, 96).writeEnum(data.direction).writeBlockPos(data.support);
                }, in -> new Follow(in.readLong(), in.readUtf(96), in.readEnum(Direction.class), in.readBlockPos()));
        @Override public Type<Follow> type() { return TYPE; }
    }

    public record Guide(String example, BlockPos origin, Direction direction) {
        public static final StreamCodec<FriendlyByteBuf, Guide> CODEC = StreamCodec.of(
                (out, data) -> out.writeUtf(data.example, 96).writeBlockPos(data.origin).writeEnum(data.direction),
                in -> new Guide(in.readUtf(96), in.readBlockPos(), in.readEnum(Direction.class)));
    }

    public record GuideReply(long session, GuideStatus status, Guide guide) implements CustomPacketPayload {
        public static final Type<GuideReply> TYPE = new Type<>(Terminals.id("terminal_guide"));
        public static final StreamCodec<FriendlyByteBuf, GuideReply> CODEC = StreamCodec.of((out, data) -> {
                    out.writeLong(data.session);
                    out.writeEnum(data.status).writeNullable(data.guide, Guide.CODEC);
                }, in -> new GuideReply(in.readLong(), in.readEnum(GuideStatus.class), in.readNullable(Guide.CODEC)));
        @Override public Type<GuideReply> type() { return TYPE; }
    }

    public record StopGuide(long session) implements CustomPacketPayload {
        public static final Type<StopGuide> TYPE = new Type<>(Terminals.id("terminal_stop_guide"));
        public static final StreamCodec<FriendlyByteBuf, StopGuide> CODEC = StreamCodec.of(
                (out, data) -> out.writeLong(data.session), in -> new StopGuide(in.readLong()));
        @Override public Type<StopGuide> type() { return TYPE; }
    }

    private static final class Session {
        final Open open;
        final ServerLevel world;
        int sequence;
        Status last = Status.UNAVAILABLE;

        Session(Open open, ServerLevel world) {
            this.open = open;
            this.world = world;
        }
    }

    // Server-thread access, scoped to the actual player connection.
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
    private static final String BUILD_GUIDE = "samidare_build_guide";
    private static final String RAMP_GUIDE = "samidare_ramp_guide";

    private TerminalNetwork() {}

    public static void register(Messages event) {
        var registrar = event;
        registrar.playToClient(Open.TYPE, Open.CODEC, (data, context) -> {
            if (com.l1ght.samidare.platform.Messages.client()) com.l1ght.samidare.client.terminal.TerminalClient.open(data);
        });
        registrar.playToClient(Receipt.TYPE, Receipt.CODEC, (data, context) -> {
            if (com.l1ght.samidare.platform.Messages.client()) com.l1ght.samidare.client.terminal.TerminalClient.receipt(data);
        });
        registrar.playToServer(Order.TYPE, Order.CODEC, (data, context) -> {
            if (context.player() instanceof ServerPlayer player) order(player, data);
        });
        registrar.playToServer(Follow.TYPE, Follow.CODEC, (data, context) -> {
            if (context.player() instanceof ServerPlayer player) follow(player, data);
        });
        registrar.playToServer(StopGuide.TYPE, StopGuide.CODEC, (data, context) -> {
            if (context.player() instanceof ServerPlayer player) stopGuide(player, data);
        });
        registrar.playToClient(GuideReply.TYPE, GuideReply.CODEC, (data, context) -> {
            if (com.l1ght.samidare.platform.Messages.client()) com.l1ght.samidare.client.terminal.TerminalClient.guideReply(data);
        });
    }

    static void open(ServerPlayer player, Terminals.Device device, InteractionHand hand, BlockPos desk, String selected) {
        if (player.isSpectator() || !player.isAlive()) return;
        var data = new Open(device, hand, desk, player.getDirection(), selected,
                player.getRandom().nextLong(), TerminalSettings.copperEnabled(player.level().getServer()), loadGuide(player));
        if (!available(player, data)) return;
        SESSIONS.put(player, new Session(data, player.level()));
        Messages.sendToPlayer(player, data);
    }

    private static boolean available(ServerPlayer player, Open data) {
        if (player.isSpectator() || !player.isAlive() || player.containerMenu != player.inventoryMenu) return false;
        if (data.device == Terminals.Device.LAPTOP) {
            return data.desk != null && player.level().hasChunkAt(data.desk) &&
                    player.level().getBlockState(data.desk).is(Terminals.laptop.get()) &&
                    player.getEyePosition().distanceToSqr(Vec3.atCenterOf(data.desk)) <= 36;
        }
        return player.getItemInHand(data.hand).getItem() instanceof Terminals.Handheld item && item.device == data.device;
    }

    private static void order(ServerPlayer player, Order order) {
        var session = SESSIONS.get(player);
        Status result = Status.CLOSED;
        if (active(player, session, order.session)) {
            if (order.sequence == session.sequence) result = session.last;
            else if (order.sequence == session.sequence + 1) {
                result = exchange(player.getInventory(), order, TerminalSettings.copperEnabled(session.world.getServer()));
                session.sequence = order.sequence;
                session.last = result;
                if (result == Status.COMPLETE) player.inventoryMenu.broadcastChanges();
            }
        }
        Messages.sendToPlayer(player, new Receipt(order.session, order.sequence, result));
    }

    private static boolean active(ServerPlayer player, Session session, long token) {
        return session != null && session.open.session == token && session.world == player.level()
                && available(player, session.open);
    }

    private static Guide loadGuide(ServerPlayer player) {
        var data = ((com.l1ght.samidare.platform.PlayerGuide) player).samidare$guideData();
        boolean legacy = !data.contains(BUILD_GUIDE);
        var saved = data.getCompoundOrEmpty(legacy ? RAMP_GUIDE : BUILD_GUIDE);
        if (!saved.getStringOr("dimension", "").equals(player.level().dimension().identifier().toString())) return null;
        var direction = Direction.byName(saved.getStringOr(legacy ? "uphill" : "direction", ""));
        String example = legacy ? "ramp" : saved.getStringOr("example", "");
        return direction == null || !direction.getAxis().isHorizontal() || BuildExamples.get(example) == null
                ? null : new Guide(example, BlockPos.of(saved.getLongOr("origin", 0L)), direction);
    }

    private static void follow(ServerPlayer player, Follow request) {
        var session = SESSIONS.get(player);
        // Site selection happens out in the world, including away from the desk where the example was opened.
        if (session == null || session.open.session != request.session || session.world != player.level()
                || player.isSpectator() || !player.isAlive()) {
            reply(player, request.session, GuideStatus.CLOSED, null);
            return;
        }
        var example = BuildExamples.get(request.example);
        if (example == null || !request.direction.getAxis().isHorizontal()
                || !player.isWithinBlockInteractionRange(request.support, 1)
                || !example.validOrigin(session.world, request.support, request.direction)) {
            reply(player, request.session, GuideStatus.BAD_ORIGIN, null);
            return;
        }
        var origin = request.support.above();
        var saved = new CompoundTag();
        saved.putString("dimension", session.world.dimension().identifier().toString());
        saved.putString("example", request.example);
        saved.putString("direction", request.direction.getSerializedName());
        saved.putLong("origin", origin.asLong());
        ((com.l1ght.samidare.platform.PlayerGuide) player).samidare$guideData().remove(RAMP_GUIDE);
        ((com.l1ght.samidare.platform.PlayerGuide) player).samidare$guideData().put(BUILD_GUIDE, saved);
        reply(player, request.session, GuideStatus.STARTED, new Guide(request.example, origin, request.direction));
    }

    private static void stopGuide(ServerPlayer player, StopGuide request) {
        if (!active(player, SESSIONS.get(player), request.session)) {
            reply(player, request.session, GuideStatus.CLOSED, null);
            return;
        }
        ((com.l1ght.samidare.platform.PlayerGuide) player).samidare$guideData().remove(RAMP_GUIDE);
        ((com.l1ght.samidare.platform.PlayerGuide) player).samidare$guideData().remove(BUILD_GUIDE);
        reply(player, request.session, GuideStatus.STOPPED, null);
    }

    private static void reply(ServerPlayer player, long session, GuideStatus status, Guide guide) {
        Messages.sendToPlayer(player, new GuideReply(session, status, guide));
    }

    private static Status exchange(Inventory inventory, Order order, boolean copperEnabled) {
        if (order.count < 1 || order.count > TerminalPrices.MAX_QUANTITY) return Status.UNAVAILABLE;
        if (order.copper) {
            if (!copperEnabled) return Status.DISABLED;
            return swap(inventory, Items.COPPER_INGOT, order.count, Terminals.coin.get().getDefaultInstance(), order.count * 16);
        }
        int price = TerminalPrices.cost(order.item, order.count);
        var offer = SamidareContent.ITEMS_BY_ID.get(order.item);
        if (price == 0 || offer == null || StreetKit.legacyItem(order.item)) return Status.UNAVAILABLE;
        ItemStack product = offer.get().getDefaultInstance();
        if (order.goods != null) {
            if (!(product.getItem() instanceof BlockItem blockItem) || !(blockItem.getBlock() instanceof ShelfBlock)) {
                return Status.UNAVAILABLE;
            }
            product.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(Props.GOODS, order.goods));
        }
        return swap(inventory, Terminals.coin.get(), price, product, order.count);
    }

    static Status swap(Inventory inventory, Item payment, int price, ItemStack product, int quantity) {
        var draft = new ArrayList<ItemStack>(inventory.getNonEquipmentItems().size());
        for (ItemStack stack : inventory.getNonEquipmentItems()) draft.add(stack.copy());
        int remaining = price;
        for (ItemStack stack : draft) {
            if (!stack.is(payment)) continue;
            int part = Math.min(stack.getCount(), remaining);
            stack.shrink(part);
            remaining -= part;
            if (remaining == 0) break;
        }
        if (remaining > 0) return Status.FUNDS;
        remaining = merge(draft, product, quantity, false);
        remaining = merge(draft, product, remaining, true);
        if (remaining > 0) return Status.SPACE;
        for (int slot = 0; slot < draft.size(); slot++) {
            if (!ItemStack.matches(draft.get(slot), inventory.getNonEquipmentItems().get(slot))) inventory.setItem(slot, draft.get(slot));
        }
        inventory.setChanged();
        return Status.COMPLETE;
    }

    private static int merge(List<ItemStack> draft, ItemStack product, int count, boolean empty) {
        for (int i = 0; i < draft.size() && count > 0; i++) {
            var stack = draft.get(i);
            if (!(empty ? stack.isEmpty() : ItemStack.isSameItemSameComponents(stack, product))) continue;
            int take = Math.min(product.getMaxStackSize() - stack.getCount(), count);
            if (take <= 0) continue;
            draft.set(i, product.copyWithCount(stack.getCount() + take));
            count -= take;
        }
        return count;
    }
}
