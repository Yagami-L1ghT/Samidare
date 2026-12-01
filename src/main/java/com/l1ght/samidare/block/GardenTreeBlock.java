package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.ParkAssets;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
    private final Map<BlockState, VoxelShape> trunkShapes;

    public GardenTreeBlock(Properties properties, List<Part> parts) {
        // The existing indices keep their saved meaning. Extra indices vary only the base.
        this(properties, parts, IntegerProperty.create("part", 0, parts.size() + FITTINGS.size() - 1));
    }

    private GardenTreeBlock(Properties properties, List<Part> parts, IntegerProperty partIndex) {
        super(properties, 1, 1, new Property<?>[]{partIndex});
        this.parts = List.copyOf(parts);
        this.partIndex = partIndex;
        registerDefaultState(defaultBlockState().setValue(partIndex, 0));
        Map<BlockState, VoxelShape> shapes = new HashMap<>();
        for (BlockState state : getStateDefinition().getPossibleStates()) {
            double[] trunk = part(state).trunk();
            if (trunk != null) {
                shapes.put(state, Shape.clipped(new double[][]{trunk}, state.getValue(FACING), 0, 0, 0));
            }
        }
        trunkShapes = Map.copyOf(shapes);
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
        return pos.subtract(part(state).rotatedOffset(state.getValue(FACING)));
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
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return part(state) == parts.getFirst()
                ? super.updateShape(state, direction, neighbor, level, pos, neighborPos) : state;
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
        return trunkShapes.getOrDefault(state, Shapes.empty());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof BlockItem item) || part(state) != parts.getFirst()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        int index = FITTINGS.indexOf(BuiltInRegistries.BLOCK.getKey(item.getBlock()).getPath());
        if (index < 0 || item.getBlock() != SamidareContent.BLOCKS_BY_ID.get(FITTINGS.get(index)).get()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockState next = state.setValue(partIndex, parts.size() + index);
        if (state != next && !level.isClientSide && level.setBlock(pos, next, UPDATE_CLIENTS)) {
            if (!player.isCreative()) dropFitting(level, pos, state);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || fitting(state) == null) return InteractionResult.PASS;
        if (!level.isClientSide && level.setBlock(pos, state.setValue(partIndex, 0), UPDATE_CLIENTS) && !player.isCreative()) {
            dropFitting(level, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            BlockPos base = anchorPos(state, pos);
            BlockState baseState = level.getBlockState(base);
            if (baseState.is(this) && fitting(baseState) != null) level.setBlock(base, baseState.setValue(partIndex, 0), UPDATE_CLIENTS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide && !replacement.is(this)) dropFitting(level, pos, state);
        super.onRemove(state, level, pos, replacement, moved);
    }

    private void dropFitting(Level level, BlockPos pos, BlockState state) {
        String id = fitting(state);
        if (id != null) popResource(level, pos, new ItemStack(SamidareContent.ITEMS_BY_ID.get(id).get()));
    }
}
