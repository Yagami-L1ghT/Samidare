package com.l1ght.samidare.block;

import net.minecraft.world.phys.AABB;
import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.l1ght.samidare.block.FacingBlock.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public final class RoadSignalBlock extends SignalMountBlock implements EntityBlock {
    public static final int PERIOD = 800;
    public static final int VEHICLE_GREEN_END = 300;
    public static final int VEHICLE_YELLOW_END = 360;
    public static final int PEDESTRIAN_STEADY_END = 260;
    public static final BooleanProperty WIRED = BooleanProperty.create("wired");
    public final boolean pedestrian;

    public RoadSignalBlock(Properties properties, boolean pedestrian, double[]... boxes) {
        super(properties, pedestrian, boxes);
        this.pedestrian = pedestrian;
        registerDefaultState(defaultBlockState().setValue(WIRED, false).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WIRED, POWERED);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.REDSTONE) || !player.mayBuild()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide && level.mayInteract(player, pos)) {
            boolean wired = !state.getValue(WIRED);
            level.setBlock(pos, state.setValue(WIRED, wired).setValue(POWERED, wired && level.hasNeighborSignal(pos)), UPDATE_ALL);
            modeMessage(player, wired);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void modeMessage(Player player, boolean wired) {
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.samidare.signal_control."
                + (wired ? "wired" : "automatic")), true);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        if (!level.isClientSide && state.getValue(WIRED)) {
            var next = state.setValue(POWERED, level.hasNeighborSignal(pos));
            if (next != state) level.setBlock(pos, next, UPDATE_CLIENTS);
        }
    }

    public int currentLamp(BlockState state, long time) {
        return state.getValue(WIRED) ? state.getValue(POWERED) ? 0 : pedestrian ? 1 : 2
                : lamp(time, state.getValue(FACING), pedestrian);
    }

    public static int lamp(long time, Direction facing, boolean pedestrian) {
        int t = cycleTick(time, facing);
        if (!pedestrian) {
            if (t < VEHICLE_GREEN_END) return 0;
            if (t < VEHICLE_YELLOW_END) return 1;
            return 2;
        }
        if (t < PEDESTRIAN_STEADY_END) return 0;
        if (t < VEHICLE_GREEN_END) return t / 5 % 2 == 0 ? 0 : -1;
        return 1;
    }

    public static int cycleTick(long time, Direction facing) {
        return Math.floorMod(time + (facing.getAxis() == Direction.Axis.X ? PERIOD / 2 : 0), PERIOD);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    public static final class Entity extends BlockEntity {
        @Override
        public AABB getRenderBoundingBox() {
            return new AABB(this.getBlockPos());
        }

        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.ROAD_SIGNAL_BE.get(), pos, state);
        }
    }
}
