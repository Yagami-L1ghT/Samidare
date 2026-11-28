package com.l1ght.samidare.board;

import com.l1ght.samidare.block.Conn;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public class WritableSignBlock extends FacingBlock implements EntityBlock {
    public enum Run { NONE, HORIZONTAL, VERTICAL }

    public static final int MAX_RUN = 32;
    public final Run run;
    public final boolean powered;
    public final double[] face;
    public double[] plane;
    public int ink = Board.PALETTE[10];

    public WritableSignBlock(Properties properties, Run run, boolean powered, double[] face) {
        super(properties, face);
        this.run = run;
        this.powered = powered;
        this.face = face;
        BlockState state = defaultBlockState();
        if (run != Run.NONE) state = state.setValue(Props.CONN4, Props.Conn.SINGLE);
        if (powered) state = state.setValue(BlockStateProperties.LIT, false);
        registerDefaultState(state);
    }

    public static boolean writable(String id) {
        return id.startsWith("nameplate_") || id.equals("shop_sign_horizontal") || id.equals("shop_sign_vertical")
                || id.equals("building_number") || id.equals("floor_sign") || id.equals("menu_board") || id.startsWith("sign_blank_") || id.equals("lightbox_blank");
    }

    public WritableSignBlock plane(String id) {
        plane = switch (id) {
            case "menu_board" -> new double[]{2, 2, 14.9, 14, 14, 16};
            case "building_number" -> new double[]{5.4, 4.6, 14.9, 10.6, 11.4, 16};
            case "floor_sign" -> new double[]{4.4, 5.6, 14.9, 11.6, 10.4, 16};
            case "lightbox_blank" -> new double[]{1.8, 4.3, 12.5, 14.2, 11.7, 16};
            default -> null;
        };
        if (id.equals("menu_board") || id.equals("building_number") || id.equals("floor_sign")) ink = Board.PALETTE[13];
        return this;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Props.CONN4, BlockStateProperties.LIT);
    }

    @Override
    protected double[][] boxes(BlockState state) {
        if (run == Run.NONE) return boxes;
        double[] b = face;
        Props.Conn conn = state.getValue(Props.CONN4);
        boolean lo = conn == Props.Conn.LEFT || conn == Props.Conn.MIDDLE, hi = conn == Props.Conn.RIGHT || conn == Props.Conn.MIDDLE;
        if (run == Run.HORIZONTAL) return new double[][]{{lo ? 0 : b[0], b[1], b[2], hi ? 16 : b[3], b[4], b[5]}};
        return new double[][]{{b[0], lo ? 0 : b[1], b[2], b[3], hi ? 16 : b[4], b[5]}};
    }

    public Direction forward(BlockState state) {
        return run == Run.VERTICAL ? Direction.DOWN : state.getValue(FACING).getCounterClockWise();
    }

    public boolean linked(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        BlockState other = level.getBlockState(pos.relative(side));
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING);
    }

    public BlockPos anchor(BlockGetter level, BlockPos pos, BlockState state) {
        if (run == Run.NONE) return pos;
        Direction back = forward(state).getOpposite();
        for (int i = 0; i < MAX_RUN && linked(level, pos, state, back); i++) pos = pos.relative(back);
        return pos;
    }

    public int length(BlockGetter level, BlockPos anchor, BlockState state) {
        if (run == Run.NONE) return 1;
        Direction next = forward(state);
        int n = 1;
        while (n < MAX_RUN && linked(level, anchor.relative(next, n - 1), state, next)) n++;
        return n;
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        if (run == Run.NONE) return state;
        if (run == Run.HORIZONTAL) return state.setValue(Props.CONN4, Conn.line(level, pos, this, state.getValue(FACING)));
        return state.setValue(Props.CONN4, Props.Conn.of(linked(level, pos, state, Direction.UP), linked(level, pos, state, Direction.DOWN)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (context.getClickedFace().getAxis().isHorizontal()) state = state.setValue(FACING, context.getClickedFace());
        return connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return connect(state, level, pos);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        var sign = new WritableSignBlockEntity(pos, state);
        sign.color = ink;
        return sign;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (powered && !player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                boolean lit = !state.getValue(BlockStateProperties.LIT);
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .4f, lit ? 1.2f : .9f);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player instanceof ServerPlayer serverPlayer) SignTextPackets.open(serverPlayer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
