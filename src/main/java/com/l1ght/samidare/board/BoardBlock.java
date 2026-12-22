package com.l1ght.samidare.board;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BoardBlock extends FacingBlock implements EntityBlock, com.l1ght.samidare.port.Removal {
    public static final BooleanProperty BACKGROUND = BooleanProperty.create("background");
    public static final BooleanProperty GLOWING = BooleanProperty.create("glowing");
    public final Board.Kind kind;

    public BoardBlock(Properties p, Board.Kind kind) {
        super(p, Shape.b(0, 0, 15, 16, 16, 16));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(BACKGROUND, true).setValue(GLOWING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BACKGROUND, GLOWING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getClickedFace();
        return f.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, f) : super.getStateForPlacement(c);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoardBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind == Board.Kind.SIGN && !state.getValue(BACKGROUND) ? Shapes.empty()
                : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
        if (pl instanceof ServerPlayer serverPlayer) BoardPackets.open(serverPlayer, p);
        return (l.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean moved) {
        if (!l.isClientSide() && !old.is(this)) l.scheduleTick(p, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof BoardBlockEntity lead) Board.migrateArtwork(level, state, lead);
        Board.Rect rect = Board.refresh(level, pos, kind);
        if (kind == Board.Kind.SIGN && rect.full() && level.getBlockEntity(rect.topLeft()) instanceof BoardBlockEntity board) {
            Board.syncSign(level, rect, board);
        }
    }

    @Override
    public void samidare$removed(BlockState s, Level l, BlockPos p, BlockState ns, boolean moved) {
        if (!l.isClientSide() && !ns.is(this) && l.getBlockEntity(p) instanceof BoardBlockEntity lead) {
            Board.migrateArtwork(l, s, lead);
        }
        if (l.isClientSide() || ns.is(this)) return;
        Direction r = Board.right(s.getValue(FACING));
        for (BlockPos n : new BlockPos[]{p.relative(r), p.relative(r.getOpposite()), p.above(), p.below()}) {
            if (!l.hasChunkAt(n)) continue;
            BlockState o = l.getBlockState(n);
            if (o.is(this) && o.getValue(FACING) == s.getValue(FACING)) l.scheduleTick(n, this, 1);
        }
    }
}
