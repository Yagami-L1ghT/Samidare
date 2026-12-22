package com.l1ght.samidare.vending;

import com.l1ght.samidare.block.ColorMultiBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.registry.ShrineContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static com.l1ght.samidare.block.Shape.b;
import static com.l1ght.samidare.vending.Drink.*;

/** A stateless sale on the existing multiblock. No stored credit, inventory, block entity or tick. */
public final class DrinkVendingBlock extends ColorMultiBlock {
    // Indices are the botN / canN texture islands from art/vending/build.js, NOT the enum order.
    private static final Drink[] BOTTLES = {MINERAL_WATER, GREEN_TEA, SPORTS_DRINK, MINERAL_WATER, SPORTS_DRINK, GREEN_TEA};
    private static final Drink[] CANS = {SODA, OOLONG_TEA, OOLONG_TEA, CANNED_COFFEE, CANNED_COFFEE,
            CANNED_COFFEE, OOLONG_TEA, OOLONG_TEA, SODA, SODA};

    public enum Model {
        NARROW(1, 6, 6.1, 14.3, 2.5, 7.2), WIDE(2, 10, -4, 12, 2.5, 7.2), COFFEE(1, 2, 4.5, 11.5, 2.6, 7.6);

        final int width, columns;
        final double left, right, floor, ceiling;

        Model(int width, int columns, double left, double right, double floor, double ceiling) {
            this.width = width;
            this.columns = columns;
            this.left = left;
            this.right = right;
            this.floor = floor;
            this.ceiling = ceiling;
        }

        // Leave an actual recess for the 4/16-wide dropped item. Ray hits should also land on the
        // selector plane, not the outer frame (important when aiming diagonally at adjacent buttons).
        double[][] shape() {
            double min = width == 2 ? -15 : -.5, max = width == 2 ? 15 : 16.5;
            double front = this == COFFEE ? 3.05 : 3.8;
            return new double[][]{
                    b(min, 0, 3.1, max, floor, 15.9), b(min, floor, 3.1, left, ceiling, 15.9),
                    b(right, floor, 3.1, max, ceiling, 15.9), b(left, floor, 6.5, right, ceiling, 15.9),
                    b(min, ceiling, 3.1, max, 15.1, 15.9), b(min, 15.1, front, max, 26.9, 15.9),
                    b(min, 26.9, 3.1, max, 30, 15.9)
            };
        }

        Drink selection(double x, double y) {
            if (!Double.isFinite(x) || !Double.isFinite(y)) return null;
            if (this == COFFEE) {
                return x >= 1.05 && x <= 5.25 && y >= 13.85 && y <= 24.15 ? CANNED_COFFEE : null;
            }
            // Price strip + button with a little vertical tolerance; neither the sample nor ad buys anything.
            int row = y >= 15.3 && y <= 16.7 ? 0 : y >= 19.2 && y <= 20.6 ? 1 : y >= 22.9 && y <= 24.3 ? 2 : -1;
            double across = this == WIDE ? (13.5 - x) / 27 : (15 - x) / 14;
            if (row < 0 || across < 0 || across >= 1) return null;
            int column = (int)(across * columns), seed = this == WIDE ? 3 : 0;
            return row == 0 ? BOTTLES[(column + seed) % BOTTLES.length]
                    : CANS[(column * 3 + row * 5 + seed) % CANS.length];
        }
    }

    private final Model model;

    public DrinkVendingBlock(Properties properties, Model model) {
        super(properties, model.width, 2, model.shape());
        this.model = model;
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        return state.setValue(Props.COLOR, Props.Paint.RED);
    }

    public Drink button(BlockState state, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front || hit.isInside()) return null;
        BlockPos anchor = anchorPos(state, hit.getBlockPos());
        Vec3 local = hit.getLocation().subtract(Vec3.atBottomCenterOf(anchor)).scale(16);
        Direction side = west(front);
        double x = 8 - local.x * side.getStepX() - local.z * side.getStepZ();
        return model.selection(x, local.y);
    }

    public static Component price(Drink drink) {
        return Component.translatable("message.samidare.vending.price", drink.item().getDefaultInstance().getHoverName(), ShrineContent.COIN.get().getDefaultInstance().getHoverName());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty() || hit.getDirection() != state.getValue(FACING)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            Drink drink = button(state, hit);
            player.sendOverlayMessage(drink == null ? Component.translatable("tooltip.samidare.vending_buy") : price(drink));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ShrineContent.COIN.get()) || player.isShiftKeyDown() || hit.getDirection() != state.getValue(FACING)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server && !player.isSpectator() && !player.getCooldowns().isOnCooldown(stack)) {
            Drink drink = button(state, hit);
            BlockPos anchor = anchorPos(state, pos);
            if (drink == null) {
                player.sendOverlayMessage(Component.translatable("tooltip.samidare.vending_buy"));
            } else if (!isComplete(server, state, anchor) || !server.mayInteract(player, anchor)) {
                player.sendOverlayMessage(Component.translatable("message.samidare.vending.unavailable"));
            } else if (!eject(server, anchor, state.getValue(FACING), drink, player)) {
                player.sendOverlayMessage(Component.translatable("message.samidare.vending.blocked"));
            } else {
                player.getCooldowns().addCooldown(stack, 10);
                stack.shrink(1); // Pay only after the world accepts the drop, including in creative.
                server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .45f, 1.35f);
                server.playSound(null, anchor, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .42f, .65f);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private boolean eject(ServerLevel level, BlockPos anchor, Direction front, Drink drink, Player buyer) {
        Vec3 start = Vec3.atBottomCenterOf(anchor).relative(west(front), (8 - (model.left + model.right) / 2) / 16)
                .relative(front, (8 - 4.25) / 16).add(0, (model.floor + .05) / 16, 0);
        Vec3 out = Vec3.atLowerCornerOf(front.getUnitVec3i());
        BlockPos exit = BlockPos.containing(start).relative(front);
        if (!level.hasChunkAt(exit) || !level.getWorldBorder().isWithinBounds(exit)) return false;
        var drop = new ItemEntity(level, start.x, start.y, start.z, new ItemStack(drink.item()), out.x * .125, .02, out.z * .125);
        if (!level.noCollision(drop, drop.getBoundingBox().expandTowards(out.scale(.6)))) return false;
        drop.setPickUpDelay(10);
        drop.setTarget(buyer.getUUID());
        return level.addFreshEntity(drop);
    }
}
