package com.l1ght.samidare.shrine;

import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.registry.ShrineContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class EmaWallBlock extends MultiBlock implements EntityBlock {
    private static final double[] X = {6.4, 12.88, 20.05, 27.95, 35.12, 41.6};
    private static final double[] Y = {7.8, 14.7, 21.6, 28.5, 35.4};
    public static final int SLOTS = X.length * Y.length;
    public static final double PLAQUE_BACK = 5.8;
    public static final double CORD_Y = 4.0;
    private static final double PLAQUE_FRONT = 5.12;

    public EmaWallBlock(Properties properties, double[][] boxes) {
        super(properties, 3, 3, boxes);
    }

    public static double slotX(int slot) { return X[slot % X.length]; }
    public static double slotY(int slot) { return Y[slot / X.length]; }

    @Override
    protected boolean needsSupport(int col) { return col != 1; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return anchor(state) ? new EmaWallBlockEntity(pos, state) : null;
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide() && !replacement.is(this) && anchor(state)
                && level.getBlockEntity(pos) instanceof EmaWallBlockEntity wall) wall.dropContents();
        super.samidare$removed(state, level, pos, replacement, moving);
    }

    private int slotAt(BlockState state, Player player, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front) return -1;
        Vec3 centre = Vec3.atCenterOf(hit.getBlockPos());
        Vec3 offset = hit.getLocation().subtract(centre);
        Direction right = front.getClockWise();
        double depth = (offset.x * front.getStepX() + offset.z * front.getStepZ()) * -16 + 8;
        if (depth > 6.55) return -1;
        // Project the backing board hit onto the front of the hanging plaques.
        Vec3 towardEye = player.getEyePosition().subtract(hit.getLocation());
        double normal = towardEye.x * front.getStepX() + towardEye.z * front.getStepZ();
        if (normal > .001 && depth > PLAQUE_FRONT) offset = offset.add(towardEye.scale((depth - PLAQUE_FRONT) / (16 * normal)));
        double x = (offset.x * right.getStepX() + offset.z * right.getStepZ()) * 16 + 8 + 16 * (w - 1 - colOf(state));
        double y = offset.y * 16 + 8 + 16 * rowOf(state);
        int selected = -1;
        double closest = 4.28;
        for (int slot = 0; slot < SLOTS; slot++) {
            double distance = Math.abs(x - slotX(slot)) + Math.abs(y - slotY(slot));
            if (distance < closest) {
                selected = slot;
                closest = distance;
            }
        }
        return selected;
    }

    private EmaWallBlockEntity wall(Level level, BlockState state, BlockPos pos) {
        BlockPos anchor = anchorPos(state, pos);
        return level.hasChunkAt(anchor) && level.getBlockEntity(anchor) instanceof EmaWallBlockEntity wall ? wall : null;
    }

    public static void allowSneakRemoval(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        if (!player.isShiftKeyDown() || event.getUseBlock() != TriState.DEFAULT) return;
        BlockState state = level.getBlockState(event.getPos());
        if (!(state.getBlock() instanceof EmaWallBlock block)) return;
        int slot = block.slotAt(state, player, event.getHitVec());
        EmaWallBlockEntity wall = block.wall(level, state, event.getPos());
        if (slot >= 0 && wall != null && (wall.occupied() & 1 << slot) != 0) event.setUseBlock(TriState.TRUE);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        int slot = slotAt(state, player, hit);
        EmaWallBlockEntity wall = wall(level, state, pos);
        if (wall == null || slot < 0 || (!stack.is(ShrineContent.EMA.get()) && (wall.occupied() & 1 << slot) == 0))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer server) interact(server, level, pos, wall, slot, hand);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player.getOffhandItem().is(ShrineContent.EMA.get())
                || slotAt(state, player, hit) < 0) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("message.samidare.ema.how_to_hang"));
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static void interact(ServerPlayer player, Level level, BlockPos pos, EmaWallBlockEntity wall, int slot, InteractionHand hand) {
        ItemStack mounted = wall.get(slot);
        ShrineItems.Wish wish = mounted.get(ShrineContent.WISH.get());
        if (wish != null && !player.isShiftKeyDown()) {
            ShrinePackets.readWish(player, wish);
            return;
        }
        if (!player.mayBuild() || !level.mayInteract(player, wall.getBlockPos())) return;
        if (wish != null) {
            if (!wish.owner().equals(player.getUUID()) && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
                player.sendOverlayMessage(Component.translatable("message.samidare.ema.owner_only"));
                return;
            }
            wall.put(slot, ItemStack.EMPTY);
            player.getInventory().placeItemBackInInventory(mounted);
        } else {
            ItemStack held = player.getItemInHand(hand);
            if (held.get(ShrineContent.WISH.get()) == null) {
                ShrinePackets.editHeld(player, hand);
                return;
            }
            wall.put(slot, held.copyWithCount(1));
            held.consume(1, player);
            player.sendOverlayMessage(Component.translatable("message.samidare.ema.hung"));
        }
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, .75f, 1.23f);
    }
}
