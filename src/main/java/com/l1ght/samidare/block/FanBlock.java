package com.l1ght.samidare.block;

import com.l1ght.samidare.block.FanBlock;
import net.minecraft.world.phys.AABB;
import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FanBlock extends UsableFurnitureBlock.Appliance implements EntityBlock {
    public final boolean outdoor;

    public FanBlock(Properties properties, boolean outdoor, double[]... boxes) {
        super(properties, "fan", boxes);
        this.outdoor = outdoor;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RotorEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (outdoor && !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) == null) level.setBlockEntity(newBlockEntity(pos, state));
        if (outdoor) return UsableFurnitureBlock.toggle(level, pos, "fan",
                () -> level.setBlock(pos, state.cycle(BlockStateProperties.LIT), UPDATE_ALL));
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    public static final class Outdoor extends FanBlock {
        public static final BooleanProperty ON_PLINTH = BooleanProperty.create("on_plinth");
        public static final String PLINTH_MODEL_SUFFIX = "_on_plinth";
        public static final double PLINTH_MODEL_Y = AcSupportBlock.PLINTH_HEIGHT - 16;

        public Outdoor(Properties properties) {
            super(properties, true, Shape.b(.62, .72, .865, 15.82, 13.6, 14.33),
                    Shape.b(1.32, 0, 2.04, 3.87, .72, 13.82), Shape.b(12.57, 0, 2.04, 15.12, .72, 13.82));
            registerDefaultState(defaultBlockState().setValue(ON_PLINTH, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(ON_PLINTH);
        }

        public static boolean onPlinth(BlockState state) {
            return state.getBlock() instanceof Outdoor && state.getValue(ON_PLINTH);
        }

        public static double verticalOffset(BlockState state) {
            return onPlinth(state) ? PLINTH_MODEL_Y / 16 : 0;
        }

        private static BlockState aligned(BlockState state, BlockState below) {
            if (below.getBlock() instanceof AcSupportBlock support) {
                return state.setValue(ON_PLINTH, support.isPlinth()).setValue(FACING, below.getValue(FACING));
            }
            return state.setValue(ON_PLINTH, false);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return aligned(super.getStateForPlacement(context), context.getLevel().getBlockState(context.getClickedPos().below()));
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            return side == Direction.DOWN ? aligned(state, neighbor) : super.updateShape(state, side, neighbor, level, pos, neighborPos);
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            // Refresh an existing unit when its block entity is loaded from an older world.
            BlockState updated = aligned(state, level.getBlockState(pos.below()));
            if (updated != state) level.setBlockAndUpdate(pos, updated);
        }

        @Override
        protected VoxelShape computeShape(BlockState state) {
            return super.computeShape(state).move(0, verticalOffset(state), 0);
        }
    }

    public static final class RotorEntity extends BlockEntity {
        @Override
        public AABB getRenderBoundingBox() {
            return new AABB(this.getBlockPos())
                    .move(0, FanBlock.Outdoor.verticalOffset(this.getBlockState()), 0);
        }

        public RotorEntity(BlockPos pos, BlockState state) {
            super(SamidareContent.FAN_BE.get(), pos, state);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel server && getBlockState().getBlock() instanceof Outdoor outdoor) {
                server.scheduleTick(worldPosition, outdoor, 1);
            }
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
