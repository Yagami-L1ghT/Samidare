package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ParasolBlock extends MultiBlock {
    public enum Color implements Props.Named {
        RED(""), GREEN("_green"), NAVY("_navy");

        private final String suffix;

        Color(String suffix) {
            this.suffix = suffix;
        }

        public String suffix() {
            return suffix;
        }
    }

    public enum Piece implements Props.Named {
        BASE(0, false), POLE(1, false), CANOPY_CLOSED(2, false),
        BASE_OPEN(0, true), POLE_OPEN(1, true), CANOPY_C1_Z1(2, true),
        CANOPY_C0_Z0(0, 0), CANOPY_C0_Z1(0, 1), CANOPY_C0_Z2(0, 2), CANOPY_C1_Z0(1, 0),
        CANOPY_C1_Z2(1, 2), CANOPY_C2_Z0(2, 0), CANOPY_C2_Z1(2, 1), CANOPY_C2_Z2(2, 2);

        final int row, x, z;
        final boolean open;

        Piece(int row, boolean open) { this(row, 1, 1, open); }
        Piece(int x, int z) { this(2, x, z, true); }
        Piece(int row, int x, int z, boolean open) {
            this.row = row;
            this.x = x;
            this.z = z;
            this.open = open;
        }

        boolean center() { return x == 1 && z == 1; }

        private BlockPos offset(BlockPos anchor, Direction facing) {
            return anchor.above(row).relative(facing.getClockWise(), x - 1).relative(facing.getOpposite(), z - 1);
        }

        public static Piece fromLegacy(int row, int x, int z, boolean open) {
            if (row < 2) return row == 0 ? (open ? BASE_OPEN : BASE) : (open ? POLE_OPEN : POLE);
            if (x == 1 && z == 1) return open ? CANOPY_C1_Z1 : CANOPY_CLOSED;
            // Older builds briefly used open=false for existing outer cells while folding.
            for (Piece piece : OUTER) if (piece.x == x && piece.z == z) return piece;
            return open ? CANOPY_C1_Z1 : CANOPY_CLOSED;
        }
    }

    public static final EnumProperty<Color> COLOR = EnumProperty.create("color", Color.class);
    public static final EnumProperty<Piece> PART = EnumProperty.create("part", Piece.class);
    private static final List<Piece> OUTER = List.of(Piece.CANOPY_C0_Z0, Piece.CANOPY_C0_Z1, Piece.CANOPY_C0_Z2,
            Piece.CANOPY_C1_Z0, Piece.CANOPY_C1_Z2, Piece.CANOPY_C2_Z0, Piece.CANOPY_C2_Z1, Piece.CANOPY_C2_Z2);
    private static final List<Piece> CLOSED_PARTS = List.of(Piece.BASE, Piece.POLE, Piece.CANOPY_CLOSED);
    private static final List<Piece> OPEN_PARTS = java.util.stream.Stream.concat(
            java.util.stream.Stream.of(Piece.BASE_OPEN, Piece.POLE_OPEN, Piece.CANOPY_C1_Z1), OUTER.stream()).toList();
    private static final double[][] BASE = {
            Shape.b(1.35, 0, 1.35, 14.65, 2.2, 14.65),
            Shape.b(6.5, 2.2, 6.5, 9.5, 16, 9.5)
    };
    private static final double[][] POLE = {Shape.b(7.1, 0, 7.1, 8.9, 16, 8.9)};
    private static final double[][] CLOSED = {Shape.b(5.8, 0, 5.8, 10.2, 16, 10.2)};
    private static final double[][] CENTER = {
            Shape.b(6, 0, 6, 10, 12, 10), Shape.b(0, 7.5, 0, 16, 12.5, 16)
    };

    public ParasolBlock(Properties properties) {
        super(properties, 1, 3);
        registerDefaultState(defaultBlockState().setValue(PART, Piece.BASE).setValue(COLOR, Color.RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, COLOR);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        var facing = state.getValue(FACING);
        return parts(state).stream().map(piece -> piece.offset(anchor, facing)).toList();
    }

    private static List<Piece> parts(BlockState state) {
        return state.getValue(PART).open ? OPEN_PARTS : CLOSED_PARTS;
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return state.setValue(PART, parts(state).get(index));
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Piece piece = state.getValue(PART);
        return pos.below(piece.row).relative(facing.getClockWise(), 1 - piece.x).relative(facing.getOpposite(), 1 - piece.z);
    }

    @Override
    public boolean memberMatches(BlockState state, BlockState group, BlockPos pos, BlockPos anchor) {
        return super.memberMatches(state, group, pos, anchor) && state.getValue(PART).open == group.getValue(PART).open;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        return state.getValue(PART).row == 0 && side == Direction.DOWN
                && !neighbor.isFaceSturdy(level, neighborPos, Direction.UP, SupportType.CENTER)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        BlockState out = super.mirror(state, mirror);
        Piece piece = state.getValue(PART);
        return mirror == net.minecraft.world.level.block.Mirror.NONE || piece.center() ? out
                : out.setValue(PART, Piece.fromLegacy(piece.row, 2 - piece.x, piece.z, true));
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!level.isClientSide() && !replacement.is(this) && !state.getValue(PART).center()) {
            BlockPos anchor = anchorPos(state, pos);
            if (level.hasChunkAt(anchor)) {
                var root = level.getBlockState(anchor);
                // Folding (or rolling back a blocked opening) changes the core first.
                // Removing one wing from an open umbrella still removes the complete assembly.
                if (root.is(this) && root.getValue(PART) == Piece.BASE && root.getValue(FACING) == state.getValue(FACING)) return;
            }
        }
        super.samidare$removed(state, level, pos, replacement, moved);
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        Piece part = state.getValue(PART);
        return state.setValue(COLOR, Color.RED).setValue(PART, switch (part) {
            case BASE_OPEN -> Piece.BASE;
            case POLE_OPEN -> Piece.POLE;
            default -> part;
        });
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Piece piece = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        if (piece.row == 0) return Shape.of(BASE, facing, 0, 0);
        if (piece.row == 1) return Shape.of(POLE, facing, 0, 0);
        if (piece.center()) {
            return Shape.of(piece.open ? CENTER : CLOSED, facing, 0, 0);
        }
        int x = piece.x, z = piece.z;
        return Shape.of(new double[][]{Shape.b(x == 0 ? 2 : 0, 0, z == 0 ? 2 : 0,
                x == 2 ? 14 : 16, x == 1 || z == 1 ? 8.5 : 7.5, z == 2 ? 14 : 16)}, facing, 0, 0);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockPos anchor = anchorPos(state, pos);
        if (!isComplete(level, state, anchor)) return InteractionResult.FAIL;
        if (player.isShiftKeyDown()) {
            setAll(level, state, pos, member -> member.cycle(COLOR));
            return InteractionResult.CONSUME;
        }
        boolean open = state.getValue(PART).open;
        if (!open && !openCanopy(level, anchor, level.getBlockState(anchor.above(2)), player, hit.getDirection())) {
            return InteractionResult.FAIL;
        }
        List<Piece> core = open ? CLOSED_PARTS : OPEN_PARTS;
        for (int row = 0; row <= 2; row++) {
            BlockPos part = anchor.above(row);
            level.setBlock(part, level.getBlockState(part).setValue(PART, core.get(row)), UPDATE_ALL);
        }
        if (open) {
            for (Piece piece : OUTER) {
                var part = piece.offset(anchor, state.getValue(FACING));
                if (memberMatches(level.getBlockState(part), state, part, anchor)) MultiBlock.removeMember(level, part);
            }
        }
        return InteractionResult.CONSUME;
    }

    private boolean openCanopy(Level level, BlockPos anchor, BlockState canopy, Player player, Direction face) {
        Direction facing = canopy.getValue(FACING);
        var positions = new ArrayList<BlockPos>(8);
        var states = new ArrayList<BlockState>(8);
        for (Piece part : OUTER) {
            BlockPos pos = part.offset(anchor, facing);
            BlockState piece = canopy.setValue(PART, part);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, ItemStack.EMPTY)
                    || !level.isEmptyBlock(pos) || !level.isUnobstructed(piece, pos, CollisionContext.empty())) return false;
            positions.add(pos);
            states.add(piece);
        }
        for (int i = 0; i < positions.size(); i++) {
            if (!level.setBlock(positions.get(i), states.get(i), UPDATE_ALL)) {
                for (int j = 0; j < i; j++) MultiBlock.removeMember(level, positions.get(j));
                return false;
            }
        }
        return true;
    }

    public static String model(BlockState state) {
        Piece piece = state.getValue(PART);
        String part = switch (piece.row) {
            case 0 -> "base";
            case 1 -> "pole";
            default -> piece.getSerializedName();
        };
        return "outdoor_parasol_" + part + state.getValue(COLOR).suffix();
    }
}
