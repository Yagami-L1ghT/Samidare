package com.l1ght.samidare.screen;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "samidare")
public class ScreenBlock extends FacingBlock implements EntityBlock, com.l1ght.samidare.port.Removal {
    public static final BooleanProperty UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN, LIT = BlockStateProperties.LIT;
    public static final BooleanProperty CW = BooleanProperty.create("cw"), CCW = BooleanProperty.create("ccw");
    public static final int MAX_CELLS = 4096;
    private static final Map<ServerLevel, Set<BlockPos>> DIRTY = new WeakHashMap<>();

    public record Layout(int width, int height, boolean complete, BlockPos topLeft, Map<BlockPos, int[]> cells) {}

    public ScreenBlock(Properties properties) {
        super(properties, Shape.b(0, 0, 13.6, 16, 16, 16));
        registerDefaultState(defaultBlockState().setValue(UP, false).setValue(DOWN, false).setValue(CW, false)
                .setValue(CCW, false).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UP, DOWN, CW, CCW, LIT);
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    private boolean screen(BlockGetter level, BlockPos pos, Direction facing) {
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        return state.is(this) && state.getValue(FACING) == facing;
    }

    public BlockPos side(BlockGetter level, BlockPos pos, Direction facing, Direction side) {
        BlockPos flat = pos.relative(side);
        if (screen(level, flat, facing)) return flat;
        BlockPos corner = flat.relative(facing.getOpposite());
        return screen(level, corner, side) ? corner : null;
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return state.setValue(UP, screen(level, pos.above(), facing)).setValue(DOWN, screen(level, pos.below(), facing))
                .setValue(CCW, side(level, pos, facing, right(facing)) != null)
                .setValue(CW, side(level, pos, facing, facing.getClockWise()) != null);
    }

    public Layout layout(BlockGetter level, BlockPos start) {
        Map<BlockPos, int[]> cells = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        cells.put(start, new int[]{0, 0});
        queue.add(start);
        ScreenBlockEntity artwork = artwork(level, start);
        int minU = 0, maxU = 0, minV = 0, maxV = 0;
        while (!queue.isEmpty() && cells.size() <= MAX_CELLS) {
            BlockPos pos = queue.poll();
            int[] uv = cells.get(pos);
            Direction facing = level.getBlockState(pos).getValue(FACING);
            BlockPos[] next = {screen(level, pos.above(), facing) ? pos.above() : null, screen(level, pos.below(), facing) ? pos.below() : null,
                    side(level, pos, facing, right(facing)), side(level, pos, facing, facing.getClockWise())};
            int[][] step = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};
            for (int i = 0; i < 4; i++) {
                if (next[i] == null || cells.containsKey(next[i])) continue;
                ScreenBlockEntity candidate = artwork(level, next[i]);
                if (candidate != null) {
                    // Blank tiles can extend a work; joining two different works never replaces either.
                    if (artwork != null && !compatible(artwork, candidate)) continue;
                    artwork = candidate;
                }
                int u = uv[0] + step[i][0], v = uv[1] + step[i][1];
                minU = Math.min(minU, u); maxU = Math.max(maxU, u);
                minV = Math.min(minV, v); maxV = Math.max(maxV, v);
                cells.put(next[i], new int[]{u, v});
                queue.add(next[i]);
            }
        }
        int width = maxU - minU + 1, height = maxV - minV + 1;
        Set<Long> seen = new HashSet<>();
        BlockPos topLeft = start;
        for (var entry : cells.entrySet()) {
            int[] uv = entry.getValue();
            uv[0] -= minU;
            uv[1] = maxV - uv[1];
            seen.add((long) uv[0] << 32 | uv[1]);
            if (uv[0] == 0 && uv[1] == 0) topLeft = entry.getKey();
        }
        boolean complete = cells.size() <= MAX_CELLS && seen.size() == cells.size() && cells.size() == width * height;
        return new Layout(width, height, complete, topLeft, cells);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (context.getClickedFace().getAxis().isHorizontal()) state = state.setValue(FACING, context.getClickedFace());
        return connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return connect(state, level, pos);
    }

    private void refreshCorners(Level level, BlockPos pos, Direction facing) {
        for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            BlockPos corner = pos.relative(side).relative(facing.getOpposite());
            if (!level.hasChunkAt(corner)) continue;
            BlockState state = level.getBlockState(corner);
            if (!state.is(this) || state.getValue(FACING) != side) continue;
            BlockState connected = connect(state, level, corner);
            if (connected != state) level.setBlock(corner, connected, UPDATE_ALL);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel server && !old.is(this)) {
            refreshCorners(level, pos, state.getValue(FACING));
            queue(server, pos);
        }
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!(level instanceof ServerLevel server) || next.is(this)) return;
        refreshCorners(level, pos, state.getValue(FACING));
        Direction front = state.getValue(FACING);
        queue(server, pos.above());
        queue(server, pos.below());
        for (var side : new Direction[]{right(front), front.getClockWise()}) {
            queue(server, pos.relative(side));
            queue(server, pos.relative(side).relative(front.getOpposite()));
        }
    }

    private static ScreenBlockEntity artwork(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ScreenBlockEntity screen && !screen.image.isEmpty() ? screen : null;
    }

    private static boolean compatible(ScreenBlockEntity a, ScreenBlockEntity b) {
        return a.image.equals(b.image) && a.precision == b.precision && a.fit == b.fit
                && a.getBlockState().getValue(LIT) == b.getBlockState().getValue(LIT);
    }

    public ScreenBlockEntity source(Level level, Layout layout) {
        var fallback = level.getBlockEntity(layout.topLeft()) instanceof ScreenBlockEntity screen ? screen : null;
        if (fallback != null && !fallback.image.isEmpty()) return fallback;
        for (BlockPos cell : layout.cells().keySet()) {
            if (!(level.getBlockEntity(cell) instanceof ScreenBlockEntity screen)) continue;
            if (!screen.image.isEmpty()) return screen;
            if (fallback == null || cell.equals(layout.topLeft())) fallback = screen;
        }
        return fallback;
    }

    public void apply(Level level, Layout layout, String image, int precision, int fit, boolean lit) {
        for (var entry : layout.cells().entrySet()) {
            BlockPos cell = entry.getKey();
            BlockState state = level.getBlockState(cell);
            if (state.getValue(LIT) != lit) level.setBlock(cell, state.setValue(LIT, lit), UPDATE_ALL);
            if (!(level.getBlockEntity(cell) instanceof ScreenBlockEntity screen)) continue;
            int[] uv = entry.getValue();
            if (layout.complete()) screen.set(image, precision, fit, uv[0], uv[1], layout.width(), layout.height());
            else screen.set(image, precision, fit, 0, 0, 0, 0);
        }
    }

    static void queue(ServerLevel world, BlockPos pos) {
        DIRTY.computeIfAbsent(world, ignored -> new LinkedHashSet<>()).add(pos.immutable());
    }

    @SubscribeEvent
    public static void processLayouts(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        var dirty = DIRTY.get(world);
        if (dirty == null) return;
        // Merge same-sheet work for an entire tick, and spread bulk placements across ticks.
        int remaining = MAX_CELLS;
        while (!dirty.isEmpty() && remaining > 0) {
            var first = dirty.iterator();
            BlockPos pos = first.next();
            first.remove();
            remaining--;
            if (!world.hasChunkAt(pos) || !(world.getBlockState(pos).getBlock() instanceof ScreenBlock screen)) continue;
            var layout = screen.layout(world, pos);
            layout.cells().keySet().forEach(dirty::remove);
            remaining -= layout.cells().size();
            var source = screen.source(world, layout);
            // An incomplete/over-limit wall should not overwrite anyone's saved content.
            if (layout.complete() && source != null) {
                screen.apply(world, layout, source.image, source.precision, source.fit, source.getBlockState().getValue(LIT));
            }
        }
        if (dirty.isEmpty()) DIRTY.remove(world);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScreenBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) ScreenPackets.open(serverPlayer, pos);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
}
