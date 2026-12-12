package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.BooleanOp;

public class MultiBlock extends FacingBlock {
    public final int w, h;
    public static final BooleanProperty REFLECTED = BooleanProperty.create("reflected");
    private final java.util.Map<BlockState, VoxelShape> reflectedShapes = new ConcurrentHashMap<>();

    private record Layout(int width, int height, Property<?>[] extra) {}

    private static final ThreadLocal<Layout> CONSTRUCTING = new ThreadLocal<>();
    private static final Property<?>[] NO_EXTRA_STATES = {};
    private record Removal(Level level, MultiBlock block, BlockPos anchor) {}
    private static final ThreadLocal<Set<Removal>> REMOVING = ThreadLocal.withInitial(HashSet::new);

    protected boolean canPrune(BlockState state) {
        return false;
    }

    public static net.minecraft.world.InteractionResult sneakUse(net.minecraft.world.entity.player.Player player,
            net.minecraft.world.level.Level level, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        var pos = hit.getBlockPos();
        var stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.isShiftKeyDown() || !level.mayInteract(player, pos)
                || !level.getWorldBorder().isWithinBounds(pos)) return net.minecraft.world.InteractionResult.PASS;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof MultiBlock assembly && stack.is(net.minecraft.world.item.Items.SHEARS) && assembly.canPrune(state)
                || state.getBlock() instanceof com.l1ght.samidare.shrine.ShrineRoofBlock roof && stack.is(roof.asItem())
                || state.getBlock() instanceof com.l1ght.samidare.shrine.EmaWallBlock wall && wall.mounted(state, level, player, hit)) {
            var result = state.useItemOn(stack, level, player, hand, hit);
            if (result.consumesAction()) return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !stack.is(net.minecraft.world.item.Items.SHEARS) || !canPrune(state)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel && player.mayBuild() && level.mayInteract(player, pos)
                && player.mayUseItemAt(pos, hit.getDirection(), stack)) {
            var active = REMOVING.get();
            var removal = new Removal(level, this, anchorPos(state, pos));
            if (active.add(removal)) {
                try {
                    if (level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS)) {
                        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, net.minecraft.sounds.SoundSource.BLOCKS, .5f, 1.15f);
                        if (!player.isCreative() && player instanceof net.minecraft.server.level.ServerPlayer server) {
                            stack.hurtAndBreak(1, server, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                        }
                    }
                } finally {
                    active.remove(removal);
                    if (active.isEmpty()) REMOVING.remove();
                }
            }
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // Block calls createBlockStateDefinition before the instance fields are assigned.
    private static Properties layout(Properties p, int w, int h, Property<?>[] extra) {
        CONSTRUCTING.set(new Layout(w, h, extra));
        return p;
    }

    public MultiBlock(Properties p, int w, int h, double[]... boxes) {
        this(p, w, h, NO_EXTRA_STATES, boxes);
    }

    protected MultiBlock(Properties p, int w, int h, Property<?>[] extra, double[]... boxes) {
        super(layout(p, w, h, extra).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK), boxes);
        CONSTRUCTING.remove();
        this.w = w;
        this.h = h;
        BlockState s = defaultBlockState();
        if (s.hasProperty(col())) s = s.setValue(col(), 0);
        if (s.hasProperty(rowProperty(h))) s = s.setValue(rowProperty(h), 0);
        if (s.hasProperty(REFLECTED)) s = s.setValue(REFLECTED, false);
        registerDefaultState(s);
    }

    protected static Property<?>[] withReflection(Property<?>... extra) {
        var out = Arrays.copyOf(extra, extra.length + 1);
        out[extra.length] = REFLECTED;
        return out;
    }

    public static boolean reflected(BlockState state) {
        return state.hasProperty(REFLECTED) && state.getValue(REFLECTED);
    }

    protected static BlockPos memberOffset(BlockState state, BlockPos normal) {
        if (!reflected(state)) return normal;
        return state.getValue(FACING).getAxis() == Direction.Axis.Z
                ? new BlockPos(-normal.getX(), normal.getY(), normal.getZ())
                : new BlockPos(normal.getX(), normal.getY(), -normal.getZ());
    }

    protected static VoxelShape reflectShape(BlockState state, VoxelShape normal) {
        if (!reflected(state) || normal.isEmpty()) return normal;
        boolean flipX = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        VoxelShape result = Shapes.empty();
        for (var box : normal.toAabbs()) {
            var flipped = flipX
                    ? Shapes.box(1 - box.maxX, box.minY, box.minZ, 1 - box.minX, box.maxY, box.maxZ)
                    : Shapes.box(box.minX, box.minY, 1 - box.maxZ, box.maxX, box.maxY, 1 - box.minZ);
            result = Shapes.joinUnoptimized(result, flipped, BooleanOp.OR);
        }
        return result.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!reflected(state)) return super.getShape(state, level, pos, context);
        return reflectedShapes.computeIfAbsent(shapeKey(state),
                s -> reflectShape(s, super.getShape(s.setValue(REFLECTED, false), level, pos, context)));
    }

    public static int rowOf(BlockState s) {
        if (s.hasProperty(Props.ROW2)) return s.getValue(Props.ROW2);
        return s.hasProperty(Props.ROW) ? s.getValue(Props.ROW) : 0;
    }

    public static IntegerProperty rowProperty(int height) {
        return height == 2 ? Props.ROW2 : Props.ROW;
    }

    private static IntegerProperty columnProperty(int width) {
        return switch (width) {
            case 2 -> Props.COL2;
            case 4 -> Props.COL4;
            default -> Props.COL;
        };
    }

    private IntegerProperty col() {
        return columnProperty(w);
    }

    protected boolean hasCol() {
        return true;
    }

    public int colOf(BlockState s) {
        return s.hasProperty(col()) ? s.getValue(col()) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        Layout layout = CONSTRUCTING.get();
        if (layout.width() > 1 && hasCol()) b.add(columnProperty(layout.width()));
        if (layout.height() > 1) b.add(rowProperty(layout.height()));
        b.add(layout.extra());
    }

    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        return context;
    }

    public static Direction west(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static boolean anchor(BlockState s) {
        return (s.getBlock() instanceof MultiBlock m ? m.colOf(s) : s.getValue(Props.COL)) == 0 && rowOf(s) == 0;
    }

    public BlockPos anchorPos(BlockState s, BlockPos p) {
        return p.relative(west(s.getValue(FACING)), -colOf(s)).below(rowOf(s));
    }

    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        List<BlockPos> out = new ArrayList<>(w * h);
        for (int r = 0; r < h; r++)
            for (int c = 0; c < w; c++) out.add(anchor.relative(west(facing), c).above(r));
        return out;
    }

    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        var normal = cells(state.getValue(FACING), anchor);
        return reflected(state) ? normal.stream().map(pos -> anchor.offset(memberOffset(state, pos.subtract(anchor)))).toList()
                : normal;
    }

    public BlockState member(BlockState state, int col, int row) {
        BlockState s = state.hasProperty(col()) ? state.setValue(col(), col) : state;
        IntegerProperty property = rowProperty(h);
        return s.hasProperty(property) ? s.setValue(property, row) : s;
    }

    public BlockState memberAt(BlockState state, int index) {
        return member(state, index % w, index / w);
    }

    public boolean memberMatches(BlockState state, BlockState group, BlockPos p, BlockPos anchor) {
        return state.is(this) && state.getValue(FACING) == group.getValue(FACING)
                && reflected(state) == reflected(group) && anchorPos(state, p).equals(anchor);
    }

    public boolean isComplete(Level level, BlockState state, BlockPos anchor) {
        for (BlockPos pos : cells(state, anchor)) {
            if (!level.hasChunkAt(pos) || !memberMatches(level.getBlockState(pos), state, pos, anchor)) return false;
        }
        return true;
    }

    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        for (int col = 0; col < w; col++) {
            if (!needsSupport(col)) continue;
            BlockPos support = anchor.relative(west(facing), col).below();
            if (!level.getBlockState(support).isFaceSturdy(level, support, Direction.UP, SupportType.CENTER)) return false;
        }
        return true;
    }

    public boolean hasSupport(Level level, BlockPos anchor, BlockState state) {
        return hasSupport(level, anchor, state.getValue(FACING));
    }

    protected boolean needsSupport(int col) {
        return true;
    }

    public void setAll(Level l, BlockState s, BlockPos p, UnaryOperator<BlockState> op) {
        BlockPos anchor = anchorPos(s, p);
        if (!isComplete(l, s, anchor)) return;
        for (BlockPos q : cells(s, anchor)) {
            BlockState o = l.getBlockState(q);
            l.setBlock(q, op.apply(o), UPDATE_ALL);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        super.onRemove(state, level, pos, replacement, moved);
        if (level.isClientSide || replacement.is(this) || moved) return;
        BlockPos anchor = anchorPos(state, pos);
        var removal = new Removal(level, this, anchor);
        var active = REMOVING.get();
        if (!active.add(removal)) return;
        try {
            // Clearing each member calls onRemove again. One pass owns this assembly.
            for (BlockPos other : cells(state, anchor)) {
                if (other.equals(pos) || level.isOutsideBuildHeight(other)) continue;
                if (!level.hasChunkAt(other)) {
                    if (level instanceof ServerLevel server) MultiBlockCleanup.defer(server, other, state, anchor);
                } else if (memberMatches(level.getBlockState(other), state, other, anchor)) {
                    removeMember(level, other);
                }
            }
        } finally {
            active.remove(removal);
            if (active.isEmpty()) REMOVING.remove();
        }
    }

    static void removeMember(Level level, BlockPos pos) {
        boolean boundary = (pos.getX() & 15) == 0 || (pos.getX() & 15) == 15 || (pos.getZ() & 15) == 0 || (pos.getZ() & 15) == 15;
        if (boundary && level instanceof ServerLevel server
                && Direction.Plane.HORIZONTAL.stream().anyMatch(d -> !level.hasChunkAt(pos.relative(d)))) {
            // Vanilla's ordinary neighbor broadcast reads all six neighbours and may load a missing chunk.
            var before = level.getBlockState(pos);
            var air = Blocks.AIR.defaultBlockState();
            int flags = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS;
            if (!level.setBlock(pos, air, flags)) return;
            for (Direction side : Direction.values()) {
                var near = pos.relative(side);
                if (!level.hasChunkAt(near)) continue;
                server.neighborChanged(near, before.getBlock(), pos);
                server.neighborShapeChanged(side.getOpposite(), air, near, pos, UPDATE_CLIENTS | UPDATE_SUPPRESS_DROPS, 32);
            }
        } else {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && rowOf(state) == 0 && needsSupport(colOf(state))
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP, SupportType.CENTER)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        return Shape.of(boxes(s), s.getValue(FACING), -16 * colOf(s), 16 * rowOf(s));
    }



    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        if (mirror == net.minecraft.world.level.block.Mirror.NONE) return state;
        BlockState out = state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
        if (state.hasProperty(REFLECTED)) return out.cycle(REFLECTED);
        return state.hasProperty(col()) ? out.setValue(col(), w - 1 - colOf(state)) : out;
    }
}
