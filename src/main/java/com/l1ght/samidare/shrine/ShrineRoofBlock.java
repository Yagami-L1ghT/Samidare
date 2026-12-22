package com.l1ght.samidare.shrine;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.RoofBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ShrineRoofBlock extends FacingBlock {
    public static final BooleanProperty FULL_WALL = RoofBlock.FULL_WALL;
    private final double[][] filledRoof;

    public ShrineRoofBlock(Properties properties, double[][] roof, double[][] filledRoof) {
        super(properties, roof);
        this.filledRoof = filledRoof;
        registerDefaultState(defaultBlockState().setValue(FULL_WALL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FULL_WALL);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        // The filled variant uses the fitted top, not the coarser hitboxes of
        // the bare shell superimposed on the solid infill.
        return state.getValue(FULL_WALL) ? Shape.clipped(filledRoof, state.getValue(FACING), 0, 0, 0) : super.computeShape(state);
    }

    public static void allowSneakToggle(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown() || event.getUseBlock() != TriState.DEFAULT) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (state.getBlock() instanceof ShrineRoofBlock roof && event.getItemStack().is(roof.asItem()))
            event.setUseBlock(TriState.TRUE);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(asItem()) && toggleWall(state, level, pos, player)) return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return toggleWall(state, level, pos, player) ? (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME) : InteractionResult.PASS;
    }

    private boolean toggleWall(BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.isShiftKeyDown() || !player.mayBuild()) return false;
        if (!level.isClientSide()) {
            level.setBlock(pos, state.cycle(FULL_WALL), UPDATE_ALL);
            level.playSound(null, pos, getSoundType(state, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, .85f, 1);
        }
        return true;
    }
}
