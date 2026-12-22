package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RailBogeyBlock extends Block {
    public static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);
    public static final IntegerProperty MOUNT = IntegerProperty.create("mount", 0, 3);
    public static final EnumProperty<Floor> FLOOR = EnumProperty.create("floor", Floor.class);
    private final String item;

    public enum Floor implements StringRepresentable {
        NONE("none"), TRAM("tram"), SERIES_0("series_0"), N700S("n700s"), GANGWAY("gangway");

        private final String name;

        Floor(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public RailBogeyBlock(Properties properties, String item) {
        super(properties);
        this.item = item;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z)
                .setValue(MOUNT, 0).setValue(FLOOR, Floor.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_AXIS, MOUNT, FLOOR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var support = context.getLevel().getBlockState(context.getClickedPos().below());
        var state = defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, context.getHorizontalDirection().getAxis())
                .setValue(MOUNT, mountOn(support));
        return matchCarFloor(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        var updated = super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
        if (side == Direction.DOWN) return updated.setValue(MOUNT, mountOn(neighbor));
        return side.getAxis() == updated.getValue(BlockStateProperties.HORIZONTAL_AXIS)
                ? refreshCarFloor(updated, level, pos, true) : updated;
    }

    public static int mountOn(BlockState support) {
        if (support.getBlock() instanceof BaseRailBlock) return 2;
        var id = BuiltInRegistries.BLOCK.getKey(support.getBlock());
        return Samidare.MOD_ID.equals(id.getNamespace())
                && (id.getPath().equals("rail_ballast_track") || id.getPath().equals("rail_crossing_panel")) ? 1 : 0;
    }

    static boolean needsFloor(BlockState state) {
        return state.hasProperty(FLOOR) && state.getValue(FLOOR) == Floor.NONE;
    }

    public static BlockState matchCarFloor(BlockState state, LevelReader level, BlockPos pos) {
        if (!needsFloor(state)) return state;
        return refreshCarFloor(state, level, pos, false);
    }

    private static BlockState refreshCarFloor(BlockState state, LevelReader level, BlockPos pos, boolean staticWorld) {
        var axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
        var direction = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        var front = pos.relative(direction);
        var rear = pos.relative(direction.getOpposite());
        if (!level.hasChunkAt(front) || !level.hasChunkAt(rear)) return state;
        var floorBlock = level.getBlockState(front).getBlock();
        if (floorBlock != level.getBlockState(rear).getBlock()) return staticWorld ? state.setValue(FLOOR, Floor.NONE) : state;
        var id = BuiltInRegistries.BLOCK.getKey(floorBlock);
        if (!Samidare.MOD_ID.equals(id.getNamespace())) return staticWorld ? state.setValue(FLOOR, Floor.NONE) : state;
        var floor = switch (id.getPath()) {
            case "tram_kit_floor" -> isEnodenGangway(level, pos, direction) ? Floor.GANGWAY : Floor.TRAM;
            case "shinkansen_s0_floor" -> Floor.SERIES_0;
            case "shinkansen_n700s_floor" -> Floor.N700S;
            default -> Floor.NONE;
        };
        return state.setValue(FLOOR, floor);
    }

    private static boolean isEnodenGangway(LevelReader level, BlockPos pos, Direction along) {
        for (var side : new Direction[]{along.getClockWise(), along.getCounterClockWise()}) {
            var wall = pos.relative(side).above();
            if (!level.hasChunkAt(wall)) continue;
            var block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(wall).getBlock());
            if (Samidare.MOD_ID.equals(block.getNamespace()) && block.getPath().equals("tram_kit_enoden2000_gangway")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        return new ItemStack(SamidareContent.ITEMS_BY_ID.get(item).get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
                ? state.cycle(BlockStateProperties.HORIZONTAL_AXIS) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
