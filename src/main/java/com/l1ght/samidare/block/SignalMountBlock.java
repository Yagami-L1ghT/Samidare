package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Road equipment that occupies one centered pole section. */
public class SignalMountBlock extends FacingBlock {
    private static final double[] SHAFT = Shape.b(6.5, 0, 6.5, 9.5, 16, 9.5);
    private static final double[][] STREET_SHAFT = {
            Shape.b(6.75, 0, 7.25, 9.25, 16, 8.75), Shape.b(7.25, 0, 6.75, 8.75, 16, 9.25)
    };
    private final boolean mountable;

    public SignalMountBlock(Properties properties, double[]... boxes) {
        this(properties, true, boxes);
    }

    protected SignalMountBlock(Properties properties, boolean mountable, double[]... boxes) {
        super(properties, mountable ? withShaft(boxes) : boxes);
        this.mountable = mountable;
    }

    private static double[][] withShaft(double[][] boxes) {
        double[][] result = Arrays.copyOf(boxes, boxes.length + 1);
        result[boxes.length] = SHAFT;
        return result;
    }

    static double[][] poleBoxes(boolean streetLight) {
        return streetLight ? STREET_SHAFT : new double[][]{SHAFT};
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return mountable && context.replacingClickedOnBlock() && context.getClickedFace().getAxis().isHorizontal()
                && context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof Pole pole && !pole.streetLight
                ? state.setValue(FACING, context.getClickedFace()) : state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!mountable || !player.isCreative() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            BlockState pole = SamidareContent.BLOCKS_BY_ID.get("road_signal_pole").get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING));
            level.setBlockAndUpdate(pos, pole);
            var sound = pole.getSoundType(level, pos, player);
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public static final class Pole extends FacingBlock {
        final boolean streetLight;

        public Pole(Properties properties) {
            this(properties, false);
        }

        public Pole(Properties properties, boolean streetLight) {
            super(properties, poleBoxes(streetLight));
            this.streetLight = streetLight;
        }

        @Override
        protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
            return context.replacingClickedOnBlock() && context.getClickedFace().getAxis().isHorizontal()
                    && context.getItemInHand().getItem() instanceof BlockItem item
                    && (item.getBlock() instanceof RoadSignBlock
                            || !streetLight && item.getBlock() instanceof SignalMountBlock device && device.mountable);
        }
    }
}
