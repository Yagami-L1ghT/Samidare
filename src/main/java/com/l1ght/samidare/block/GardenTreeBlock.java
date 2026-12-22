package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.ParkAssets;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GardenTreeBlock extends MultiBlock {
    private static final List<String> FITTINGS = List.of("garden_tree_pit_open", "garden_tree_support_double_stake", "garden_tree_support_bamboo");

    public record Part(int x, int y, int z, String model, double[] outline, double[] trunk) {
        private BlockPos rotatedOffset(Direction facing) {
            Direction right = facing.getClockWise();
            return new BlockPos(
                    x * right.getStepX() - z * facing.getStepX(), y,
                    x * right.getStepZ() - z * facing.getStepZ());
        }
    }

    private final List<Part> parts;
    private final IntegerProperty partIndex;
    private final int[] sharedOutlines;
    private final int[] sharedTrunks;
    private final Map<BlockState, VoxelShape> trunkShapes = new ConcurrentHashMap<>();

    public GardenTreeBlock(Properties properties, List<Part> parts) {
        // The existing indices keep their saved meaning. Extra indices vary only the base.
        this(properties, parts, IntegerProperty.create("part", 0, parts.size() + FITTINGS.size() - 1));
    }

    private GardenTreeBlock(Properties properties, List<Part> parts, IntegerProperty partIndex) {
        super(properties, 1, 1, withReflection(partIndex));
        this.parts = List.copyOf(parts);
        this.partIndex = partIndex;
        sharedOutlines = Shape.representatives(parts.size(), index -> new double[][]{parts.get(index).outline()});
        sharedTrunks = Shape.representatives(parts.size(), index -> new double[][]{parts.get(index).trunk()});
        registerDefaultState(defaultBlockState().setValue(partIndex, 0));
    }

    private Part part(BlockState state) {
        int index = state.getValue(partIndex);
        return index < parts.size() ? parts.get(index) : parts.getFirst();
    }

    private String fitting(BlockState state) {
        int index = state.getValue(partIndex) - parts.size();
        return index < 0 ? null : FITTINGS.get(index);
    }

    public String model(BlockState state) {
        String fitting = fitting(state);
        return part(state).model() + (fitting == null ? "" : "_" + fitting.substring("garden_tree_".length()));
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        return pos.subtract(memberOffset(state, part(state).rotatedOffset(state.getValue(FACING))));
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        return parts.stream().map(part -> anchor.offset(part.rotatedOffset(facing))).toList();
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(partIndex, index);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction direction,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return part(state) == parts.getFirst()
                ? super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random) : state;
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        int index = state.getValue(partIndex);
        return index < parts.size() ? state.setValue(partIndex, sharedOutlines[index]) : state;
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Direction facing = state.getValue(FACING);
        var trunk = Shape.clipped(new double[][]{part(state).outline()}, facing, 0, 0, 0);
        String fitting = fitting(state);
        if (fitting == null) return trunk;
        var boxes = ParkAssets.FITTINGS.stream().filter(spec -> spec.id().equals(fitting)).findFirst().orElseThrow().boxes();
        return Shapes.or(trunk, Shape.clipped(boxes, facing, 0, 0, 0)).optimize();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // The lower trunk blocks walking. The branches and foliage can be approached from below.
        double[] trunk = part(state).trunk();
        if (trunk == null) return Shapes.empty();
        int index = state.getValue(partIndex);
        BlockState shape = state.setValue(partIndex, sharedTrunks[index < parts.size() ? index : 0]);
        return trunkShapes.computeIfAbsent(shape, key -> reflectShape(key,
                Shape.clipped(new double[][]{trunk}, key.getValue(FACING), 0, 0, 0)));
    }

    @Override
    protected boolean canPrune(BlockState state) {
        return part(state) != parts.getFirst() && part(state).trunk() == null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof BlockItem item)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        BlockState next = withFitting(state, item.getBlock());
        if (next == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (state != next && !level.isClientSide() && level.setBlock(pos, next, UPDATE_CLIENTS)) {
            if (!player.isCreative()) dropFitting(level, pos, state);
            stack.consume(1, player);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    public BlockState withFitting(BlockState state, Block fitting) {
        if (part(state) != parts.getFirst()) return null;
        int index = FITTINGS.indexOf(BuiltInRegistries.BLOCK.getKey(fitting).getPath());
        return index >= 0 && fitting == SamidareContent.BLOCKS_BY_ID.get(FITTINGS.get(index)).get()
                ? state.setValue(partIndex, parts.size() + index) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || fitting(state) == null) return InteractionResult.PASS;
        if (!level.isClientSide() && level.setBlock(pos, state.setValue(partIndex, 0), UPDATE_CLIENTS) && !player.isCreative()) {
            dropFitting(level, pos, state);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative()) {
            BlockPos base = anchorPos(state, pos);
            BlockState baseState = level.getBlockState(base);
            if (baseState.is(this) && fitting(baseState) != null) level.setBlock(base, baseState.setValue(partIndex, 0), UPDATE_CLIENTS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide() && !replacement.is(this)) dropFitting(level, pos, state);
        super.samidare$removed(state, level, pos, replacement, moved);
    }

    private void dropFitting(Level level, BlockPos pos, BlockState state) {
        String id = fitting(state);
        if (id != null) popResource(level, pos, new ItemStack(SamidareContent.ITEMS_BY_ID.get(id).get()));
    }
}
