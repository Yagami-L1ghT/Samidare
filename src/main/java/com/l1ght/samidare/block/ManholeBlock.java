package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ManholeBlock extends DrainBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    private static final VoxelShape RING = Shapes.join(Shapes.block(), Block.box(2.5, 0, 2.5, 13.5, 16, 13.5), BooleanOp.ONLY_FIRST);
    private static final VoxelShape BASE = Shapes.or(RING, Block.box(2.5, 0, 2.5, 13.5, 2.06, 13.5));

    public ManholeBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(TOP, true).setValue(BOTTOM, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(OPEN, TOP, BOTTOM);
    }

    @Override
    protected BlockState connect(BlockState s, BlockGetter l, BlockPos p) {
        for (var e : SIDES.entrySet())
            s = s.setValue(e.getValue(), l.getBlockState(p.relative(e.getKey())).getBlock() instanceof StormDrainBlock);
        return s.setValue(TOP, !l.getBlockState(p.above()).is(this)).setValue(BOTTOM, !l.getBlockState(p.below()).is(this));
    }

    @Override
    protected boolean acceptsRain(BlockState s) {
        return s.getValue(OPEN) || !s.getValue(TOP);
    }

    @Override
    public boolean canPlaceLiquid(net.minecraft.world.entity.LivingEntity pl, BlockGetter l, BlockPos p, BlockState s, Fluid f) {
        return (s.getValue(OPEN) || !s.getValue(TOP)) && super.canPlaceLiquid(pl, l, p, s, f);
    }

    @Override
    public net.minecraft.world.item.ItemStack pickupBlock(net.minecraft.world.entity.LivingEntity player, net.minecraft.world.level.LevelAccessor level,
            BlockPos pos, BlockState state) {
        return state.getValue(TOP) && !state.getValue(OPEN) ? net.minecraft.world.item.ItemStack.EMPTY
                : super.pickupBlock(player, level, pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (!s.getValue(TOP)) return InteractionResult.PASS;
        if (!l.isClientSide()) {
            boolean open = !s.getValue(OPEN);
            if (!open && !l.getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(p),
                    e -> !e.isSpectator()).isEmpty()) return InteractionResult.FAIL;
            l.setBlock(p, s.setValue(OPEN, open), 3);
            l.playSound(null, p, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1, 0.7f);
        }
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    public boolean isLadder(BlockState s, net.minecraft.world.level.LevelReader l, BlockPos p, net.minecraft.world.entity.LivingEntity e) {
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        if (s.getValue(TOP) && !s.getValue(OPEN)) return Shapes.block();
        return s.getValue(BOTTOM) ? BASE : RING;
    }
}
