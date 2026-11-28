package com.l1ght.samidare.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class PlanarMultiBlock extends MultiBlock {
    public static final IntegerProperty X = IntegerProperty.create("model_x", 0, 3);
    public static final IntegerProperty Z = IntegerProperty.create("model_z", 0, 3);

    public record Cell(int x, int z) {}

    private final List<Cell> parts;
    private final boolean needsFloor;

    public PlanarMultiBlock(Properties properties, List<Cell> parts, boolean needsFloor, double[] box) {
        super(properties, 1, 1, box);
        this.parts = parts;
        this.needsFloor = needsFloor;
        Cell root = parts.getFirst();
        registerDefaultState(defaultBlockState().setValue(X, root.x()).setValue(Z, root.z()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, X, Z);
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        Cell root = parts.getFirst();
        return parts.stream().map(cell -> anchor.relative(facing.getClockWise(), cell.x() - root.x())
                .relative(facing.getOpposite(), cell.z() - root.z())).toList();
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        Cell cell = parts.get(index);
        return state.setValue(X, cell.x()).setValue(Z, cell.z());
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Cell root = parts.getFirst();
        return pos.relative(facing.getClockWise(), root.x() - state.getValue(X))
                .relative(facing.getOpposite(), root.z() - state.getValue(Z));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        if (!needsFloor) return true;
        for (BlockPos pos : cells(facing, anchor)) {
            BlockPos below = pos.below();
            if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, SupportType.CENTER)) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return needsFloor && side == Direction.DOWN && !neighbor.isFaceSturdy(level, neighborPos, side.getOpposite(), SupportType.CENTER)
                ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape computeShape(BlockState state) {
        return Shape.of(boxes, state.getValue(FACING), 0, 0);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        if (mirror == net.minecraft.world.level.block.Mirror.NONE) return state;
        int max = parts.stream().mapToInt(Cell::x).max().orElse(0);
        boolean symmetric = parts.stream().allMatch(cell -> parts.contains(new Cell(max - cell.x(), cell.z())));
        if (!symmetric) return state;
        return super.mirror(state, mirror).setValue(X, max - state.getValue(X));
    }
}
