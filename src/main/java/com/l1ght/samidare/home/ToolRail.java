package com.l1ght.samidare.home;

import com.l1ght.samidare.registry.SamidareContent;
import com.l1ght.samidare.placement.BuildItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Three physical hooks, no inventory, ticker or per-position data. See kitchen_018.rail_parts. */
public final class ToolRail {
    public static final String ID = "district_tool_rail";
    static final int MODES = 28;
    private static final String TURNER = "district_turner", LADLE = "district_ladle";

    // 0 = empty, 1 = the old painted display (not paid for). Other modes store
    // one ternary digit per hook: 0 empty, 1 turner, 2 ladle, from model x=3 to 13.
    private static int code(int mode) { return Math.max(0, mode - 1); }
    private static int mode(int code) { return code == 0 ? 0 : code + 1; }
    private static int hook(BlockState state, BlockPos pos, BlockHitResult hit) {
        double x = HomeBlock.local(state, pos, hit.getLocation()).x;
        return x < 5.5 ? 1 : x < 10.5 ? 3 : 9;
    }
    static int mirror(int pose) {
        if (pose < 2) return pose;
        int n = code(pose);
        return mode(n % 3 * 9 + n / 3 % 3 * 3 + n / 9);
    }
    private static ItemStack tool(int digit) {
        return new ItemStack(SamidareContent.ITEMS_BY_ID.get(digit == 1 ? TURNER : LADLE).get());
    }
    private static boolean set(HomeBlock b, BlockState state, Level level, BlockPos pos, Player user, int n) {
        if (user.isSpectator() || !user.mayBuild() || !level.mayInteract(user, pos)) return false;
        if (level.isClientSide()) return true;
        if (LinePorts.read(level, pos) != state || !level.setBlock(pos, b.with(state, mode(n)),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)) return false;
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .35f, 1.25f);
        return true;
    }
    private static int toolKind(ItemStack stack) {
        return stack.is(SamidareContent.ITEMS_BY_ID.get(TURNER).get()) ? 1 :
                stack.is(SamidareContent.ITEMS_BY_ID.get(LADLE).get()) ? 2 : 0;
    }
    private static boolean accepts(Player user, BlockHitResult hit, ItemStack stack, int n, int hook) {
        return n / hook % 3 == 0 && stack.isComponentsPatchEmpty() && user.mayBuild() && !user.isSpectator()
                && user.level().mayInteract(user, hit.getBlockPos())
                && user.mayUseItemAt(hit.getBlockPos(), hit.getDirection(), stack);
    }
    public static BuildItem.Plan preview(HomeBlock b, BlockState state, Player user, BlockHitResult hit, ItemStack stack) {
        int digit = toolKind(stack);
        if (digit == 0 || user.isSecondaryUseActive()) return null;
        int hook = hook(state, hit.getBlockPos(), hit);
        // The preview is a single insert, never a duplicate of existing utensils.
        return BuildItem.Plan.single(hit.getBlockPos(), b.with(state, mode(digit * hook)),
                accepts(user, hit, stack, code(b.mode(state)), hook) && !user.getCooldowns().isOnCooldown(stack));
    }
    static InteractionResult hang(HomeBlock b, BlockState state, Level level, BlockPos pos,
            Player user, ItemStack stack, BlockHitResult hit) {
        int digit = toolKind(stack);
        if (digit == 0) return InteractionResult.TRY_WITH_EMPTY_HAND;
        int n = code(b.mode(state)), hook = hook(state, pos, hit);
        // Only plain tools can be represented losslessly. Never silently erase custom data.
        // FAIL alone falls through to BlockItem.useOn and can place the utensil next to the rail.
        if (!accepts(user, hit, stack, n, hook) || !set(b, state, level, pos, user, n + digit * hook))
            return InteractionResult.CONSUME;
        if (!level.isClientSide() && !user.getAbilities().instabuild) stack.shrink(1);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
    static InteractionResult take(HomeBlock b, BlockState state, Level level, BlockPos pos,
            Player user, BlockHitResult hit) {
        int pose = b.mode(state), n = code(pose), hook = hook(state, pos, hit), digit = n / hook % 3;
        if (pose != 1 && digit == 0) return InteractionResult.PASS;
        if (!set(b, state, level, pos, user, n - digit * hook)) return InteractionResult.FAIL;
        if (!level.isClientSide() && digit != 0 && !user.getAbilities().instabuild)
            user.getInventory().placeItemBackInInventory(tool(digit));
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
    static void drop(ServerLevel level, BlockPos pos, int pose) {
        for (int n = code(pose); n != 0; n /= 3)
            if (n % 3 != 0) Block.popResource(level, pos, tool(n % 3));
    }
    private ToolRail() {}
}
