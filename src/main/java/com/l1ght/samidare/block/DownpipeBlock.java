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
    public enum Part { VERTICAL, OFFSET, SHOE, GUTTER, ELBOW, HORIZONTAL, CORNER, REVERSE, TEE, CAP, RISER, REDUCER, NARROW, SLEEVE }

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
            case "downpipe_horizontal_corner_reverse" -> new DownpipeBlock(properties, Part.REVERSE, boxes);
            case "downpipe_horizontal_tee" -> new DownpipeBlock(properties, Part.TEE, boxes);
            case "downpipe_horizontal_end" -> new DownpipeBlock(properties, Part.CAP, boxes);
            case "downpipe_horizontal_riser" -> new DownpipeBlock(properties, Part.RISER, boxes);
            case "downpipe_horizontal_reducer" -> new DownpipeBlock(properties, Part.REDUCER, boxes);
            case "downpipe_horizontal_narrow" -> new DownpipeBlock(properties, Part.NARROW, boxes);
            case "wall_base_sleeve", "wall_base_sleeve_back" -> new DownpipeBlock(properties, Part.SLEEVE, boxes);
            default -> new DownpipeBlock(properties, id.startsWith("downpipe_horizontal") ? Part.HORIZONTAL : Part.VERTICAL, boxes);
        };
    }

    private boolean horizontal() {
        return switch (part) {
            case HORIZONTAL, CORNER, REVERSE, TEE, CAP, RISER, REDUCER, NARROW -> true;
            default -> false;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (part == Part.CORNER && mirror != Mirror.NONE) {
            return state.setValue(FACING, mirror.mirror(state.getValue(FACING).getClockWise()));
        }
        if (part == Part.REVERSE && mirror != Mirror.NONE) {
            return state.setValue(FACING, mirror.mirror(state.getValue(FACING).getCounterClockWise()));
        }
        return super.mirror(state, mirror);
    }

    private static Direction verticalFacing(BlockState state, Direction port) {
        if (!port.getAxis().isVertical()) return null;
        if (!(state.getBlock() instanceof DownpipeBlock pipe)) return null;
        Direction facing = state.getValue(FACING);
        return switch (pipe.part) {
            case VERTICAL -> facing;
            case OFFSET -> port == Direction.UP ? facing : facing.getOpposite();
            case SHOE -> port == Direction.UP ? facing : null;
            case GUTTER -> port == Direction.DOWN ? facing : null;
            case ELBOW -> (state.getValue(Elbow.INVERTED) ? Direction.DOWN : Direction.UP) == port ? facing : null;
            case RISER -> port == Direction.DOWN ? facing : null;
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
                if (support.getBlock() instanceof DownpipeBlock pipe && pipe.hasPort(support, face)) facing = face.getOpposite();
                else if (facing.getAxis() == face.getAxis()) facing = face.getClockWise();
                return orient(context, state.setValue(FACING, facing));
            }
            if (part == Part.VERTICAL || part == Part.OFFSET || part == Part.SHOE || part == Part.GUTTER) return state.setValue(FACING, face);
        } else if (!horizontal() && part != Part.ELBOW && part != Part.SLEEVE) {
            Direction facing = verticalFacing(support, face);
            if (facing != null) return state.setValue(FACING, part == Part.OFFSET && face == Direction.DOWN ? facing.getOpposite() : facing);
        }
        return horizontal() ? orient(context, state) : state;
    }

    private BlockState orient(BlockPlaceContext context, BlockState preferred) {
        BlockPos pos = context.getClickedPos();
        Direction clicked = context.getClickedFace().getOpposite();
        var level = context.getLevel();
        BlockState best = preferred;
        int bestScore = -1;
        Direction facing = preferred.getValue(FACING);
        for (int turn = 0; turn < 4; turn++, facing = facing.getClockWise()) {
            BlockState candidate = preferred.setValue(FACING, facing);
            int score = 0;
            for (Direction side : Direction.values()) {
                if (!hasPort(candidate, side)) continue;
                BlockState adj = level.getBlockState(pos.relative(side));
                if (adj.getBlock() instanceof DownpipeBlock pipe && pipe.hasPort(adj, side.getOpposite())
                        && (side.getAxis().isVertical()
                                ? verticalFacing(candidate, side) == verticalFacing(adj, side.getOpposite())
                                : narrow(candidate, side) == pipe.narrow(adj, side.getOpposite()))) {
                    score += side == clicked ? 8 : 2;
                }
            }
            if (score > bestScore) {
                best = candidate;
                bestScore = score;
            }
        }
        return best;
    }

    private boolean hasPort(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return switch (part) {
            case HORIZONTAL, SLEEVE, REDUCER, NARROW -> facing.getAxis() == side.getAxis();
            case CORNER -> side == facing || side == facing.getClockWise();
            case REVERSE -> side == facing || side == facing.getCounterClockWise();
            case TEE -> side == facing || side.getAxis() != facing.getAxis() && side.getAxis().isHorizontal();
            case CAP -> side == facing;
            case RISER -> side == facing || side == Direction.DOWN;
            case ELBOW -> state.getValue(Elbow.OUTLET).direction(facing) == side || verticalFacing(state, side) != null;
            default -> side.getAxis().isVertical() && verticalFacing(state, side) != null;
        };
    }

    private boolean narrow(BlockState state, Direction side) {
        return part == Part.NARROW || part == Part.REDUCER && side == state.getValue(FACING).getOpposite();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!horizontal() || !player.mayBuild() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        return adjust(level, pos, state.setValue(FACING, state.getValue(FACING).getClockWise()));
    }

    private static InteractionResult adjust(Level level, BlockPos pos, BlockState state) {
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state);
            var sound = state.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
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
            if (face.getAxis().isHorizontal() && support.getBlock() instanceof DownpipeBlock pipe && pipe.hasPort(support, face)) {
                for (Outlet candidate : Outlet.values()) {
                    if (candidate.direction(backplate) == face.getOpposite()) outlet = candidate;
                }
            } else {
                for (Outlet candidate : Outlet.values()) {
                    Direction side = candidate.direction(backplate);
                    BlockState neighbor = level.getBlockState(pos.relative(side));
                    if (neighbor.getBlock() instanceof DownpipeBlock pipe && pipe.hasPort(neighbor, side.getOpposite())) {
                        outlet = candidate;
                        break;
                    }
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
