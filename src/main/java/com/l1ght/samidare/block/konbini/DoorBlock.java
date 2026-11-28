package com.l1ght.samidare.block.konbini;

import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.block.Shape;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

public class DoorBlock extends MultiBlock {
    public enum Kind { AUTO, SLIDING, SWING }

    private static final double[][] AUTO = {Shape.b(0, 0, 7.25, 16, 32, 8.75)};
    private static final double[][] SLIDE = {Shape.b(0, 0, 7.05, 16, 32, 8.95)};
    private static final double[][] SLIDE_LEFT = {Shape.b(14.5, 0, 7.05, 16, 32, 8.95)};
    private static final double[][] SLIDE_RIGHT = {Shape.b(0, 0, 7.05, 1.5, 32, 8.95)};
    private static final double[][] SWING = {Shape.b(0, 0, 6.3, 16, 32, 9.7)};
    private static final double[][] L_IN = {Shape.b(13.6, 0, 7.3, 16, 32, 16)};
    private static final double[][] L_OUT = {Shape.b(13.6, 0, 0, 16, 32, 8.7)};
    private static final double[][] R_IN = {Shape.b(0, 0, 7.3, 2.4, 32, 16)};
    private static final double[][] R_OUT = {Shape.b(0, 0, 0, 2.4, 32, 8.7)};

    public final Kind kind;

    public DoorBlock(Properties p, Kind kind) {
        super(p, 1, 2, AUTO);
        this.kind = kind;
        registerDefaultState(defaultBlockState()
                .setValue(BlockStateProperties.OPEN, false)
                .setValue(Props.SWING, Props.Swing.CLOSED)
                .setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(BlockStateProperties.OPEN, Props.SWING, BlockStateProperties.DOOR_HINGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c);
        if (s == null) return null;
        Direction f = s.getValue(FACING);
        double side = (c.getClickLocation().x - c.getClickedPos().getX() - 0.5) * f.getStepZ()
                - (c.getClickLocation().z - c.getClickedPos().getZ() - 0.5) * f.getStepX();
        return s.setValue(BlockStateProperties.DOOR_HINGE, side < 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (kind == Kind.AUTO) return InteractionResult.PASS;
        if (kind == Kind.SLIDING && pl.isShiftKeyDown() && !s.getValue(BlockStateProperties.OPEN)) {
            if (!l.isClientSide) {
                DoorHingeSide next = s.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.LEFT
                        ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT;
                setAll(l, s, p, member -> member.setValue(BlockStateProperties.DOOR_HINGE, next));
                pl.displayClientMessage(net.minecraft.network.chat.Component.translatable(next == DoorHingeSide.LEFT
                        ? "samidare.door.slide_left" : "samidare.door.slide_right"), true);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if (!l.isClientSide) {
            boolean open;
            if (kind == Kind.SLIDING) {
                open = !s.getValue(BlockStateProperties.OPEN);
                setAll(l, s, p, o -> o.setValue(BlockStateProperties.OPEN, open));
            } else {
                Direction f = s.getValue(FACING);
                double front = (pl.getX() - p.getX() - 0.5) * f.getStepX() + (pl.getZ() - p.getZ() - 0.5) * f.getStepZ();
                Props.Swing next = s.getValue(Props.SWING) != Props.Swing.CLOSED ? Props.Swing.CLOSED
                        : front > 0 ? Props.Swing.OPEN_IN : Props.Swing.OPEN_OUT;
                open = next != Props.Swing.CLOSED;
                setAll(l, s, p, o -> o.setValue(Props.SWING, next));
            }
            l.playSound(null, p, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 1.2f);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override
    protected double[][] boxes(BlockState s) {
        return switch (kind) {
            case AUTO -> AUTO;
            case SLIDING -> !s.getValue(BlockStateProperties.OPEN) ? SLIDE
                    : s.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.LEFT ? SLIDE_LEFT : SLIDE_RIGHT;
            case SWING -> {
                boolean left = s.getValue(BlockStateProperties.DOOR_HINGE) == DoorHingeSide.LEFT;
                yield switch (s.getValue(Props.SWING)) {
                    case CLOSED -> SWING;
                    case OPEN_IN -> left ? L_IN : R_IN;
                    case OPEN_OUT -> left ? L_OUT : R_OUT;
                };
            }
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return kind == Kind.SWING && s.getValue(Props.SWING) != Props.Swing.CLOSED ? Shapes.empty() : getShape(s, l, p, c);
    }
}
