package com.l1ght.samidare.urban;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class UrbanBlock extends BaseEntityBlock {
    public static final MapCodec<UrbanBlock> CODEC = simpleCodec(p -> new UrbanBlock(p, "urban_part_cell"));
    private final String family;
    private static final String RECIPE = "samidare_urban_recipe";

    public UrbanBlock(Properties properties, String family) {
        super(properties.noOcclusion().dynamicShape());
        this.family = family;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new UrbanCell(pos, state); }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof UrbanCell cell) {
            var selected = cell.selected(target.getLocation());
            if (selected != null) return item(selected.recipe());
        }
        return super.getCloneItemStack(state, target, level, pos, player);
    }

    static ItemStack item(String recipe) {
        var model = UrbanParts.recipe(recipe);
        if (model == null) return ItemStack.EMPTY;
        var nativeStates = UrbanParts.family(model.family()).nativeStates();
        String replacement = nativeStates == null ? StreetKit.replacement(model.family() + '/' + model.variant()) : model.family();
        if (replacement == null) return ItemStack.EMPTY;
        var id = net.minecraft.resources.ResourceLocation.parse(replacement.contains(":") ? replacement : "samidare:" + replacement);
        var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        if (nativeStates != null && model.family().startsWith("kawara_")) {
            var variant = nativeStates.get(model.variant());
            if (variant != null && Boolean.FALSE.toString().equals(variant.properties().get("bare"))) {
                stack.set(DataComponents.BLOCK_STATE, net.minecraft.world.item.component.BlockItemStateProperties.EMPTY
                        .with(com.l1ght.samidare.block.Props.BARE, false));
            }
        }
        return stack;
    }

    public static String recipeFrom(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(RECIPE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof UrbanCell cell && !cell.outline().isEmpty() ? cell.outline() : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof UrbanCell cell ? cell.collision() : Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        // The skylight heightmap probes with chunk-local X/Z. Block entities use world positions.
        if (level instanceof LevelChunk chunk) {
            var coordinates = chunk.getPos();
            pos = new BlockPos(coordinates.getMinBlockX() + (pos.getX() & 15), pos.getY(),
                    coordinates.getMinBlockZ() + (pos.getZ() & 15));
        }
        // Defer blocking light until there's geometry. The selection fallback is a full cube.
        return !(level.getBlockEntity(pos) instanceof UrbanCell cell) || !cell.blocksSky();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState updated, boolean moved) {
        var attached = !state.is(updated.getBlock()) && level instanceof ServerLevel && !UrbanPlacement.isWriting()
                ? UrbanPlacement.parts(level, pos) : java.util.List.<UrbanParts.Placement>of();
        super.onRemove(state, level, pos, updated, moved);
        if (!attached.isEmpty() && level instanceof ServerLevel server) UrbanPlacement.clearRemovedCell(server, pos, attached);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean harvest, FluidState fluid) {
        if (!(level instanceof ServerLevel server) || !(server.getBlockEntity(pos) instanceof UrbanCell cell)) {
            return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
        }
        var hit = player.pick(player.blockInteractionRange(), 1.0f, false);
        var selected = cell.selected(hit.getLocation());
        if (selected == null) return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
        UrbanPlacement.remove(server, selected, pos, !player.isCreative() && harvest);
        return server.getBlockState(pos).isAir();
    }

    public static final class ModuleItem extends BlockItem {
        public ModuleItem(UrbanBlock block) { super(block, new Item.Properties()); }

        private ItemStack replacement(ItemStack stack) {
            String id = ((UrbanBlock) getBlock()).family;
            String recipe = recipeFrom(stack);
            var candidate = UrbanParts.recipe(recipe);
            return item(candidate != null && id.equals(candidate.family()) ? recipe : id + '/' + UrbanParts.family(id).defaultState());
        }

        @Override
        public Component getName(ItemStack stack) {
            var replacement = replacement(stack);
            return replacement.isEmpty() ? super.getName(stack) : replacement.getHoverName();
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            return useReplacement(context, replacement(context.getItemInHand()));
        }
    }

    static InteractionResult useReplacement(UseOnContext context, ItemStack replacement) {
        if (replacement.isEmpty()) return InteractionResult.FAIL;
        var held = context.getItemInHand();
        int count = held.getCount();
        replacement.setCount(count);
        var result = replacement.getItem().useOn(new ReplacementContext(context, replacement));
        held.shrink(count - replacement.getCount());
        return result;
    }

    private static final class ReplacementContext extends UseOnContext {
        private ReplacementContext(UseOnContext original, ItemStack item) {
            super(original.getLevel(), original.getPlayer(), original.getHand(), item, new net.minecraft.world.phys.BlockHitResult(
                    original.getClickLocation(), original.getClickedFace(), original.getClickedPos(), original.isInside()));
        }
    }
}
