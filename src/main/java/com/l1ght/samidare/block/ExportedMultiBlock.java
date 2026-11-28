package com.l1ght.samidare.block;

import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ExportedMultiBlock extends MultiBlock {
    private final IntFunction<double[][]> outlines;

    public ExportedMultiBlock(Properties properties, int width, int height, IntFunction<double[][]> outlines) {
        super(properties, width, height);
        this.outlines = outlines;
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(FACING).getCounterClockWise(), state.getValue(col()))
                .below(MultiBlock.rowOf(state));
    }

    @Override
    public java.util.List<BlockPos> cells(Direction facing, BlockPos anchor) {
        return super.cells(facing.getOpposite(), anchor);
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        return super.hasSupport(level, anchor, facing.getOpposite());
    }

    @Override
    protected double[][] boxes(BlockState state) {
        return outlines.apply(state.getValue(col()) + w * MultiBlock.rowOf(state));
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shape.unclipped(boxes(state), state.getValue(FACING));
    }

    public static final net.minecraft.world.level.block.state.properties.BooleanProperty LOCKED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("locked");

    public static final class Lockable extends Gate {
        public Lockable(Properties properties, int width, int height, double closedDepth) {
            super(properties, width, height, closedDepth);
            registerDefaultState(defaultBlockState().setValue(LOCKED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LOCKED);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            boolean open = state.getValue(BlockStateProperties.OPEN);
            if (player.isShiftKeyDown() && !open) {
                if (!level.isClientSide) {
                    boolean locked = !state.getValue(LOCKED);
                    setAll(level, state, pos, member -> member.setValue(LOCKED, locked));
                    level.playSound(null, pos, locked ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                            SoundSource.BLOCKS, .5f, 1.6f);
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            locked ? "message.samidare.door_locked" : "message.samidare.door_unlocked"), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (state.getValue(LOCKED) && !open) {
                if (!level.isClientSide) {
                    level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, .3f, 1.8f);
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.samidare.door_is_locked"), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return super.useWithoutItem(state, level, pos, player, hit);
        }
    }

    public static final class Lit extends Gate {
        public Lit(Properties properties, int width, int height, double closedDepth) {
            super(properties, width, height, closedDepth);
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BlockStateProperties.LIT);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
            if (!level.isClientSide) {
                boolean lit = !state.getValue(BlockStateProperties.LIT);
                setAll(level, state, pos, member -> member.setValue(BlockStateProperties.LIT, lit));
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .4f, lit ? 1.2f : .9f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    public static class Gate extends ExportedMultiBlock {
        private final boolean serviceDoor;

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            super.onPlace(state, level, pos, previous, moving);
            if (!serviceDoor && !level.isClientSide && !previous.is(this)) level.scheduleTick(pos, this, 1);
        }

        @Override
        protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                net.minecraft.util.RandomSource random) {
            if (!serviceDoor) PanelChunkRefresh.refreshPlacement(level, pos);
        }

        private final double closedDepth;
        private boolean sliding;
        private double[][] openBoxes;

        public Gate sliding() {
            sliding = true;
            return this;
        }

        public Gate opened(double[]... boxes) {
            openBoxes = boxes;
            return this;
        }

        public Gate(Properties properties, int width, int height, double closedDepth) {
            super(properties, width, height, index -> new double[0][]);
            this.serviceDoor = closedDepth > 0;
            this.closedDepth = closedDepth;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN, false)
                    .setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BlockStateProperties.OPEN, BlockStateProperties.DOOR_HINGE);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = super.getStateForPlacement(context);
            if (!serviceDoor) return state;
            Direction right = state.getValue(FACING).getClockWise();
            BlockPos pos = context.getClickedPos();
            var hit = context.getClickLocation();
            double side = (hit.x - pos.getX() - .5) * right.getStepX() + (hit.z - pos.getZ() - .5) * right.getStepZ();
            return state.setValue(BlockStateProperties.DOOR_HINGE, side < 0 ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide) {
                boolean open = !state.getValue(BlockStateProperties.OPEN);
                setAll(level, state, pos, member -> member.setValue(BlockStateProperties.OPEN, open));
                level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                        SoundSource.BLOCKS, .6f, 1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected double[][] boxes(BlockState state) {
            boolean open = state.getValue(BlockStateProperties.OPEN);
            if (open && openBoxes != null) return openBoxes;
            if (serviceDoor) {
                if (!open) return new double[][]{Shape.b(0, 0, 0, 16, 16, closedDepth)};
                if (w == 2) {
                    boolean first = state.getValue(col()) == 0;
                    if (sliding) return new double[][]{Shape.b(first ? 0 : 7.2, 0, 0, first ? 8.8 : 16, 16, closedDepth)};
                    boolean bottom = MultiBlock.rowOf(state) == 0;
                    return new double[][]{
                            Shape.b(first ? 0 : 15.2, 0, -.4, first ? .8 : 16, 16, 2.2),
                            Shape.b(first ? .4 : 13.4, bottom ? .2 : 0, 1.6,
                                    first ? 2.6 : 15.6, bottom ? 16 : 15.2, 16.7),
                            Shape.b(0, bottom ? 0 : 15.2, -.4, 16, bottom ? .2 : 16, 2.2)
                    };
                }
                boolean west = state.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.RIGHT;
                return new double[][]{Shape.b(west ? 0 : 13, 0, 0, west ? 3 : 16, 16, 16)};
            }
            if (!open) return new double[][]{Shape.b(0, 0, 6.3, 16, 16, 9.7)};
            if (h == 1) return new double[][]{Shape.b(-.3, 0, 6.9, 2.5, 15.8, 23.2)};
            boolean west = w == 2 && state.getValue(col()) == 0;
            return new double[][]{Shape.b(west ? 0 : 12.5, 0, 6.3, west ? 3.5 : 16, 16, 22.6)};
        }

        public boolean connectsMesh(BlockState state, int height, int row, Direction side) {
            if (serviceDoor || height != 1 && (height < h || row != MultiBlock.rowOf(state))) return false;
            Direction east = state.getValue(FACING).getClockWise();
            return side == east && state.getValue(col()) == w - 1
                    || side == east.getOpposite() && state.getValue(col()) == 0;
        }
    }
}
