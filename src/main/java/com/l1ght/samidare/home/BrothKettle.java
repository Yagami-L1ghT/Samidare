package com.l1ght.samidare.home;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import com.l1ght.samidare.block.FacingBlock.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** No inventory or ticker. 0 empty, 1 boiling water, 2..4 one to three servings. */
public final class BrothKettle extends Block {
    private static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);
    private static final VoxelShape SHELL = Shapes.or(box(2,0,2,14,2,14),
            box(2,2,2,3,15,14), box(13,2,2,14,15,14),
            box(3,2,2,13,15,3), box(3,2,13,13,15,14),
            box(0,10.75,6,2,12.25,10), box(14,10.75,6,16,12.25,10));

    static void register() {
        SamidareContent.registerBlock("broth_kettle", BrothKettle::new, "commerce");
        var stock = SamidareContent.ITEMS.register("ramen_stock", () -> new Item(new Item.Properties()
                .stacksTo(1).food(new FoodProperties.Builder().nutrition(4).saturationMod(.375f).alwaysEat().build())) {
            @Override public ItemStack finishUsingItem(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity user) {
                ItemStack result = super.finishUsingItem(stack, level, user);
                if (user instanceof Player p && p.getAbilities().instabuild) return result;
                if (result.isEmpty()) return new ItemStack(Items.BOWL);
                if (user instanceof Player p && !level.isClientSide) {
                    ItemStack bowl = new ItemStack(Items.BOWL);
                    if (!p.getInventory().add(bowl)) p.drop(bowl, false);
                }
                return result;
            }
            @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
        });
        SamidareContent.ITEMS_BY_ID.put("ramen_stock", stock);
        SamidareContent.TAB_ITEMS.get("commerce").add(stock);
    }

    private BrothKettle() {
        super(Properties.of().strength(2).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FILL, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FILL);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHELL;
    }

    private static boolean meat(ItemStack stack) {
        return stack.is(Items.CHICKEN) || stack.is(Items.PORKCHOP) || stack.is(Items.BEEF);
    }

    private static boolean change(Level level, BlockPos pos, BlockState state, int next) {
        if (level.getBlockState(pos) != state || !level.setBlockAndUpdate(pos, state.setValue(FILL, next))) return false;
        level.playSound(null, pos, next == 4 ? SoundEvents.GENERIC_SPLASH : next == 1
                ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, .55f, 1.15f);
        return true;
    }

    @Override public net.minecraft.world.InteractionResult use(BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        int fill = state.getValue(FILL), next;
        Item result;
        if (fill == 0 && stack.is(Items.WATER_BUCKET)) {
            next = 1;
            result = Items.BUCKET;
        } else if (fill == 1 && stack.is(Items.BUCKET)) {
            next = 0;
            result = Items.WATER_BUCKET;
        } else if (fill == 1 && meat(stack)) {
            next = 4;
            result = null;
        } else if (fill >= 2 && stack.is(Items.BOWL)) {
            next = fill == 2 ? 0 : fill - 1;
            result = SamidareContent.ITEMS_BY_ID.get("ramen_stock").get();
        } else return net.minecraft.world.InteractionResult.PASS;
        if (!player.mayBuild() || player.isSpectator() || !level.mayInteract(player, pos)) return net.minecraft.world.InteractionResult.FAIL;
        if (!level.isClientSide) {
            if (!change(level, pos, state, next)) return net.minecraft.world.InteractionResult.FAIL;
            if (result != null) player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(result)));
            else if (!player.getAbilities().instabuild) stack.shrink(1);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void entityInside(BlockState state, Level world, BlockPos pos, Entity entity) {
        if (world.isClientSide || state.getValue(FILL) != 1 || !(entity instanceof ItemEntity item)
                || !item.isAlive() || !meat(item.getItem())) return;
        double x = item.getX() - pos.getX(), z = item.getZ() - pos.getZ();
        if (x < 3/16d || x > 13/16d || z < 3/16d || z > 13/16d || item.getY() > pos.getY() + 13/16d) return;
        if (change(world, pos, state, 4)) {
            var rest = item.getItem().copy();
            rest.shrink(1);
            if (rest.isEmpty()) item.discard();
            else item.setItem(rest);
        }
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        int fill = state.getValue(FILL);
        if (fill == 0 || !random.nextBoolean()) return;
        world.addParticle(ParticleTypes.CLOUD, pos.getX() + .3 + random.nextDouble() * .4,
                pos.getY() + (fill == 1 ? 13 : 4 * fill - 3) / 16d,
                pos.getZ() + .3 + random.nextDouble() * .4, 0, .018, 0);
    }
}
