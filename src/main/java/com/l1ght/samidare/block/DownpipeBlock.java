package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import static com.l1ght.samidare.block.Shape.b;

public class DownpipeBlock extends FacingBlock {
    public enum Part { VERTICAL, OFFSET, SHOE, GUTTER, ELBOW, HORIZONTAL, CORNER, SLEEVE }

    private final Part part;

    public DownpipeBlock(Properties properties, Part part, double[]... boxes) {
        super(properties, boxes);
        this.part = part;
    }

    public static DownpipeBlock create(Properties properties, String id, double[][] boxes) {
        return switch (id) {
            case "downpipe_elbow" -> new Elbow(properties);
            case "downpipe_offset" -> new DownpipeBlock(properties, Part.OFFSET, boxes);
            case "downpipe_shoe" -> new DownpipeBlock(properties, Part.SHOE, boxes);
            case "gutter_outlet" -> new DownpipeBlock(properties, Part.GUTTER, boxes);
            case "downpipe_horizontal_corner" -> new DownpipeBlock(properties, Part.CORNER, boxes);
            case "wall_base_sleeve" -> new DownpipeBlock(properties, Part.SLEEVE, boxes);
            default -> new DownpipeBlock(properties, id.startsWith("downpipe_horizontal") ? Part.HORIZONTAL : Part.VERTICAL, boxes);
        };
    }

    private boolean horizontal() {
        return part == Part.HORIZONTAL || part == Part.CORNER;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (part == Part.CORNER && mirror != Mirror.NONE) {
            return state.setValue(FACING, mirror.mirror(state.getValue(FACING).getClockWise()));
        }
        return super.mirror(state, mirror);
    }

    private static Direction verticalFacing(BlockState state, Direction port) {
        if (!(state.getBlock() instanceof DownpipeBlock pipe)) return null;
        Direction facing = state.getValue(FACING);
        return switch (pipe.part) {
            case VERTICAL -> facing;
            case OFFSET -> port == Direction.UP ? facing : facing.getOpposite();
            case SHOE -> port == Direction.UP ? facing : null;
            case GUTTER -> port == Direction.DOWN ? facing : null;
            case ELBOW -> (state.getValue(Elbow.INVERTED) ? Direction.DOWN : Direction.UP) == port ? facing : null;
            default -> null;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        BlockState support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        if (face.getAxis().isHorizontal()) {
            if (part == Part.SLEEVE) return state.setValue(FACING, face);
            if (horizontal()) {
                Direction facing = state.getValue(FACING);
                if (support.getBlock() instanceof DownpipeBlock) facing = face.getOpposite();
                else if (facing.getAxis() == face.getAxis()) facing = face.getClockWise();
                return state.setValue(FACING, facing);
            }
            if (part == Part.VERTICAL || part == Part.OFFSET || part == Part.SHOE || part == Part.GUTTER) return state.setValue(FACING, face);
        } else if (!horizontal() && part != Part.ELBOW && part != Part.SLEEVE) {
            Direction facing = verticalFacing(support, face);
            if (facing != null) return state.setValue(FACING, part == Part.OFFSET && face == Direction.DOWN ? facing.getOpposite() : facing);
        }
        return state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!horizontal() || !player.mayBuild() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        return adjust(level, pos, state.setValue(FACING, state.getValue(FACING).getClockWise()));
    }

    private static InteractionResult adjust(Level level, BlockPos pos, BlockState state) {
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state);
            var sound = state.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Elbow extends DownpipeBlock {
        public enum Outlet implements Props.Named {
            FRONT, RIGHT, BACK, LEFT;

            Direction direction(Direction facing) {
                return switch (this) {
                    case FRONT -> facing;
                    case RIGHT -> facing.getClockWise();
                    case BACK -> facing.getOpposite();
                    case LEFT -> facing.getCounterClockWise();
                };
            }
        }

        public static final EnumProperty<Outlet> OUTLET = EnumProperty.create("outlet", Outlet.class);
        public static final BooleanProperty INVERTED = BooleanProperty.create("inverted");

        Elbow(Properties properties) {
            super(properties, Part.ELBOW);
            registerDefaultState(defaultBlockState().setValue(OUTLET, Outlet.FRONT).setValue(INVERTED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(OUTLET, INVERTED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            Direction face = context.getClickedFace();
            BlockState state = super.getStateForPlacement(context);
            BlockState support = level.getBlockState(pos.relative(face.getOpposite()));
            Direction above = verticalFacing(level.getBlockState(pos.above()), Direction.DOWN);
            Direction below = verticalFacing(level.getBlockState(pos.below()), Direction.UP);
            boolean inverted = face == Direction.UP || above == null && below != null;
            Direction backplate = inverted ? below : above;
            if (backplate == null && support.getBlock() instanceof DownpipeBlock pipe && pipe.part == Part.SLEEVE)
                backplate = support.getValue(FACING);
            if (backplate == null) backplate = state.getValue(FACING);
            Outlet outlet = Outlet.FRONT;
            if (face.getAxis().isHorizontal() && support.getBlock() instanceof DownpipeBlock) {
                for (Outlet candidate : Outlet.values()) {
                    if (candidate.direction(backplate) == face.getOpposite()) outlet = candidate;
                }
            }
            return state.setValue(FACING, backplate).setValue(INVERTED, inverted).setValue(OUTLET, outlet);
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            BlockState result = super.mirror(state, mirror);
            if (mirror == Mirror.NONE) return result;
            return result.setValue(OUTLET, switch (state.getValue(OUTLET)) {
                case LEFT -> Outlet.RIGHT;
                case RIGHT -> Outlet.LEFT;
                default -> state.getValue(OUTLET);
            });
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.mayBuild() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            return adjust(level, pos, player.isShiftKeyDown() ? state.cycle(OUTLET) : state.cycle(INVERTED));
        }

        @Override
        protected double[][] boxes(BlockState state) {
            boolean inverted = state.getValue(INVERTED);
            var pieces = new ArrayList<double[]>(List.of(
                    b(6.4, inverted ? 0 : 8, 9.4, 9.6, inverted ? 8 : 16, 12.6),
                    b(6.1, 6.6, 9.1, 9.9, 9.4, 12.9)));
            switch (state.getValue(OUTLET)) {
                case FRONT -> pieces.add(b(6.4, 6.4, 0, 9.6, 9.6, 11));
                case BACK -> pieces.add(b(6.4, 6.4, 11, 9.6, 9.6, 16));
                case LEFT, RIGHT -> {
                    boolean right = state.getValue(OUTLET) == Outlet.RIGHT;
                    pieces.add(b(6.4, 6.4, 8, 9.6, 9.6, 11));
                    pieces.add(b(right ? 8 : 0, 6.4, 6.4, right ? 16 : 8, 9.6, 9.6));
                }
            }
            return pieces.toArray(double[][]::new);
        }

        public static String model(BlockState state) {
            Outlet outlet = state.getValue(OUTLET);
            boolean inverted = state.getValue(INVERTED);
            return "downpipe_elbow" + (outlet == Outlet.FRONT && !inverted ? ""
                    : "_" + outlet.getSerializedName() + (inverted ? "_inverted" : ""));
        }
    }
}
