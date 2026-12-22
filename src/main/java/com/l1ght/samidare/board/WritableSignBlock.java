package com.l1ght.samidare.board;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.urban.StreetBlock;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WritableSignBlock extends FacingBlock implements EntityBlock, com.l1ght.samidare.port.Removal {
    public static final String TOFU = "fujiwara_tofu_fascia";
    public static final String HOUSE_CAPTION = "手づくりの店";
    public static final String HOUSE_NAME = "藤原豆腐店";
    public static final String HOUSE_PRINT = HOUSE_CAPTION + "\n" + HOUSE_NAME;
    private boolean tofu;

    public boolean isTofu() { return tofu; }

    public enum Run { NONE, HORIZONTAL, VERTICAL }

    public static final int MAX_RUN = 32;
    public final Run run;
    public final boolean powered;
    public final double[] face;
    public double[] plane;
    private boolean nameplate;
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
        return TOFU.equals(id) || id.startsWith("nameplate_") || id.equals("shop_sign_horizontal") || id.equals("shop_sign_vertical")
                || id.equals("building_number") || id.equals("floor_sign") || id.equals("menu_board") || id.startsWith("sign_blank_") || id.equals("lightbox_blank");
    }

    public WritableSignBlock plane(String id) {
        tofu = TOFU.equals(id);
        if (tofu) registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT, true));
        nameplate = id.startsWith("nameplate_");
        plane = switch (id) {
            // The end caps are wider and deeper than the actual insert. Keep even aligned italics inside it.
            case TOFU -> new double[]{1, 1, 7, 15, 9, 16};
            case "shop_sign_horizontal" -> new double[]{1.6, 2.6, 13.3, 14.4, 13.4, 16};
            case "shop_sign_vertical" -> new double[]{2.6, 1.6, 13.3, 13.4, 14.4, 16};
            case "menu_board" -> new double[]{2, 2, 14.9, 14, 14, 16};
            case "building_number" -> new double[]{5.4, 4.6, 14.9, 10.6, 11.4, 16};
            case "floor_sign" -> new double[]{4.4, 5.6, 14.9, 11.6, 10.4, 16};
            case "lightbox_blank" -> new double[]{1.8, 4.3, 12.5, 14.2, 11.7, 16};
            default -> null;
        };
        if (id.equals("menu_board") || id.equals("building_number") || id.equals("floor_sign")) ink = Board.PALETTE[13];
        return this;
    }

    public double mountInset(BlockGetter level, BlockPos pos, BlockState state) {
        if (!nameplate) return 0;
        Direction front = state.getValue(FACING);
        BlockPos backing = pos.relative(front.getOpposite());
        BlockState support = level.getBlockState(backing);
        if (!(support.getBlock() instanceof StreetBlock wall) || !wall.connectsGardenWall()) return 0;
        VoxelShape shape = support.getShape(level, backing);
        Direction transverse = front.getClockWise();
        double across0 = (transverse.getAxisDirection() == Direction.AxisDirection.POSITIVE ? face[0] : 16 - face[3]) / 16;
        double across1 = (transverse.getAxisDirection() == Direction.AxisDirection.POSITIVE ? face[3] : 16 - face[0]) / 16;
        double inset = 1;
        // Backed by the closest part of the wall that overlaps the sign's footprint.
        for (var box : shape.toAabbs()) {
            if (box.maxY <= face[1] / 16 || box.minY >= face[4] / 16
                    || box.max(transverse.getAxis()) <= across0 || box.min(transverse.getAxis()) >= across1) continue;
            var axis = front.getAxis();
            double depth = front.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - box.max(axis) : box.min(axis);
            inset = Math.min(inset, depth);
        }
        return inset < 1 ? Math.max(0, inset - .0005) : 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var shape = super.getShape(state, level, pos, context);
        double inset = mountInset(level, pos, state);
        if (inset == 0) return shape;
        var back = state.getValue(FACING).getOpposite();
        return shape.move(inset * back.getStepX(), 0, inset * back.getStepZ());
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
        var next = pos.relative(side);
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(next)) return false;
        BlockState other = level.getBlockState(next);
        if (!other.is(this) || other.getValue(FACING) != state.getValue(FACING)) return false;
        return compatible(content(level, pos), content(level, next));
    }

    private static WritableSignBlockEntity content(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WritableSignBlockEntity sign && !sign.text.isEmpty() ? sign : null;
    }

    private static boolean compatible(WritableSignBlockEntity a, WritableSignBlockEntity b) {
        return a == null || b == null || a.sameContent(b);
    }

    public BlockPos anchor(BlockGetter level, BlockPos pos, BlockState state) {
        if (run == Run.NONE) return pos;
        Direction back = forward(state).getOpposite();
        var artwork = content(level, pos);
        for (int i = 1; i < MAX_RUN && linked(level, pos, state, back); i++) {
            var candidate = pos.relative(back);
            var sign = content(level, candidate);
            if (!compatible(artwork, sign)) break;
            if (sign != null) artwork = sign;
            pos = candidate;
        }
        return pos;
    }

    public int length(BlockGetter level, BlockPos anchor, BlockState state) {
        if (run == Run.NONE) return 1;
        Direction next = forward(state);
        int n = 1;
        var artwork = content(level, anchor);
        while (n < MAX_RUN && linked(level, anchor.relative(next, n - 1), state, next)) {
            var sign = content(level, anchor.relative(next, n));
            if (!compatible(artwork, sign)) break;
            if (sign != null) artwork = sign;
            n++;
        }
        return n;
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        if (run == Run.NONE) return state;
        if (run == Run.HORIZONTAL) {
            var front = state.getValue(FACING);
            return state.setValue(Props.CONN4, Props.Conn.of(linked(level, pos, state, front.getClockWise()),
                    linked(level, pos, state, front.getCounterClockWise())));
        }
        return state.setValue(Props.CONN4, Props.Conn.of(linked(level, pos, state, Direction.UP), linked(level, pos, state, Direction.DOWN)));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (context.getClickedFace().getAxis().isHorizontal()) state = state.setValue(FACING, context.getClickedFace());
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (tofu) {
            var along = forward(state);
            var side = linked(level, pos, state, along.getOpposite()) ? along.getOpposite() : along;
            if (linked(level, pos, state, side)) state = state.setValue(BlockStateProperties.LIT,
                    level.getBlockState(pos.relative(side)).getValue(BlockStateProperties.LIT));
        }
        return connect(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return connect(state, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state, level, pos, previous, moved);
        if (!level.isClientSide() && run != Run.NONE && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide() && run != Run.NONE && !replacement.is(this) && !moved) {
            var artwork = content(level, pos);
            var along = forward(state);
            for (var side : new Direction[]{along, along.getOpposite()}) {
                for (int index = 1; index < MAX_RUN; index++) {
                    var at = pos.relative(side, index);
                    if (!level.hasChunkAt(at)) break;
                    var neighbor = level.getBlockState(at);
                    if (!neighbor.is(this) || neighbor.getValue(FACING) != state.getValue(FACING)
                            || !(level.getBlockEntity(at) instanceof WritableSignBlockEntity sign)) break;
                    if (artwork == null || !sign.text.isEmpty()) break;
                    sign.copyContent(artwork);
                }
                var at = pos.relative(side);
                if (level.hasChunkAt(at) && level.getBlockState(at).is(this)) level.scheduleTick(at, this, 1);
            }
        }
    }

    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        var root = anchor(level, pos, state);
        int length = length(level, root, state);
        var direction = forward(state);
        if (tofu) setLamp(level, root, direction, length, level.getBlockState(root).getValue(BlockStateProperties.LIT));
        WritableSignBlockEntity source = null;
        for (int i = 0; i < length; i++) {
            source = content(level, root.relative(direction, i));
            if (source != null) break;
        }
        if (source != null) applyContent(level, root, state, length, source);
    }

    private void setLamp(Level level, BlockPos root, Direction along, int length, boolean lit) {
        for (int i = 0; i < length; i++) {
            var pos = root.relative(along, i);
            var state = level.getBlockState(pos);
            if (state.is(this) && state.getValue(BlockStateProperties.LIT) != lit)
                level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
    }

    void applyContent(Level level, BlockPos root, BlockState state, int length, WritableSignBlockEntity artwork) {
        var along = forward(state);
        for (int i = 0; i < length; i++) {
            var at = root.relative(along, i);
            if (level.getBlockEntity(at) instanceof WritableSignBlockEntity sign && sign != artwork) sign.copyContent(artwork);
        }
        for (int i = -1; i <= length; i++) {
            var at = root.relative(along, i);
            if (!level.hasChunkAt(at)) continue;
            var part = level.getBlockState(at);
            if (!part.is(this) || part.getValue(FACING) != state.getValue(FACING)) continue;
            var connected = connect(part, level, at);
            if (part != connected) level.setBlock(at, connected, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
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
            if (!level.isClientSide()) {
                boolean lit = !state.getValue(BlockStateProperties.LIT);
                if (tofu) {
                    var root = anchor(level, pos, state);
                    int count = length(level, root, state);
                    var along = forward(state);
                    if (!player.mayBuild()) return InteractionResult.FAIL;
                    for (int i = 0; i < count; i++)
                        if (!level.mayInteract(player, root.relative(along, i))) return InteractionResult.FAIL;
                    setLamp(level, root, along, count, lit);
                } else level.setBlock(pos, state.setValue(BlockStateProperties.LIT, lit), UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .4f, lit ? 1.2f : .9f);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        if (player instanceof ServerPlayer serverPlayer) SignTextPackets.open(serverPlayer, pos);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
