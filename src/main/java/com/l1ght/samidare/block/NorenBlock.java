package com.l1ght.samidare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public class NorenBlock extends FacingBlock {
    public NorenBlock(Properties p, double[]... boxes) {
        super(p, boxes);
        registerDefaultState(defaultBlockState().setValue(Props.HANG, Props.Hang.CENTER));
    }

    public static double dz(double[] box, Props.Hang hang) {
        return switch (hang) {
            case CENTER -> 0;
            case OUTER -> -box[2];
            case WALL -> 16 - box[5];
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.HANG);
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        double d = dz(boxes[0], s.getValue(Props.HANG));
        double[][] moved = new double[boxes.length][];
        for (int i = 0; i < boxes.length; i++) {
            double[] b = boxes[i].clone();
            b[2] += d;
            b[5] += d;
            moved[i] = b;
        }
        return Shape.of(moved, s.getValue(FACING), 0, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return cycle(s, level, pos, player);
    }

    public static InteractionResult cycle(BlockState s, Level level, BlockPos pos, Player player) {
        if (!player.isShiftKeyDown() || !player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlock(pos, s.setValue(Props.HANG, s.getValue(Props.HANG).next()), UPDATE_ALL);
            level.playSound(null, pos, s.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
