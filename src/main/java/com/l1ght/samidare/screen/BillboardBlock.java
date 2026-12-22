package com.l1ght.samidare.screen;

import com.l1ght.samidare.block.ExportedMultiBlock;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public class BillboardBlock extends ExportedMultiBlock implements EntityBlock {
    public record Plane(double z, double x0, double y0, double x1, double y1, String preset) {}

    public static Plane plane(String id) {
        return switch (id) {
            case "electronic_display" -> new Plane(14.6, 3.0, 0.7, 29.0, 15.3, "preset_3");
            case "billboard_small" -> new Plane(13, 1.4, 1.4, 30.6, 14.6, "preset_2");
            case "billboard_medium" -> new Plane(12.5, 1.7, 3.2, 46.3, 29.8, "preset_1");
            case "billboard_large" -> new Plane(12.5, 1.9, 5.1, 62.1, 45.6, "preset_0");
            case "public_info_screen_wall" -> new Plane(13.18, 1.5, 3, 30.5, 14, "preset_1");
            default -> null;
        };
    }

    public static BillboardBlock create(Properties properties, int width, int height, IntFunction<double[][]> outlines, Plane plane) {
        properties.lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 12 : 0);
        return new BillboardBlock(properties, width, height, outlines, plane);
    }

    public final Plane plane;

    public BillboardBlock(Properties properties, int width, int height, IntFunction<double[][]> outlines, Plane plane) {
        super(properties, width, height, outlines);
        this.plane = plane;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        if (face.getAxis().isHorizontal() && rearSupport(context.getLevel(), context.getClickedPos(), face, null, null)) {
            return state.setValue(FACING, face);
        }
        return state;
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        return rearSupport(level, anchor, facing, null, null) || floorSupport(level, anchor, facing, null, null);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        Direction facing = state.getValue(FACING);
        if (side != facing.getOpposite() && (side != Direction.DOWN || rowOf(state) != 0)) return state;
        BlockPos anchor = anchorPos(state, pos);
        return rearSupport(level, anchor, facing, neighborPos, neighbor)
                || floorSupport(level, anchor, facing, neighborPos, neighbor) ? state : Blocks.AIR.defaultBlockState();
    }

    private boolean rearSupport(net.minecraft.world.level.LevelReader level, BlockPos anchor, Direction facing, BlockPos changed, BlockState replacement) {
        for (BlockPos cell : cells(facing, anchor)) {
            if (!sturdy(level, cell.relative(facing.getOpposite()), facing, changed, replacement)) return false;
        }
        return true;
    }

    private boolean floorSupport(net.minecraft.world.level.LevelReader level, BlockPos anchor, Direction facing, BlockPos changed, BlockState replacement) {
        for (int col = 0; col < w; col++) {
            BlockPos foot = anchor.relative(facing.getClockWise(), col).below();
            if (!sturdy(level, foot, Direction.UP, changed, replacement)) return false;
        }
        return true;
    }

    private static boolean sturdy(net.minecraft.world.level.LevelReader level, BlockPos pos, Direction side, BlockPos changed, BlockState replacement) {
        return !level.hasChunkAt(pos) || (pos.equals(changed) ? replacement : level.getBlockState(pos))
                .isFaceSturdy(level, pos, side, SupportType.CENTER);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (!anchor(state)) return null;
        var screen = new ScreenBlockEntity(pos, state);
        screen.image = plane.preset();
        screen.w = screen.h = 1;
        return screen;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer serverPlayer) ScreenPackets.open(serverPlayer, pos);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

}
