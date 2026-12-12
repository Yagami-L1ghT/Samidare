package com.l1ght.samidare.urban;

import com.l1ght.samidare.block.BuildingDoorBlock;
import com.l1ght.samidare.block.MultiBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

final class ExteriorAccess {
    private static final String STAIR = "apartment_stair_core_";
    private static final String STEP = STAIR + "run_low";
    private static final String FLIGHT = STAIR + "flight";
    private static final String LANDING = STAIR + "platform";
    private static final String DECK = "apartment_access_deck_";
    private static final String BALCONY = "apartment_parapet_balcony_";
    private static final String BRIDGE_STEP = "footbridge_stair_lower";
    private static final String BRIDGE_UPPER = "footbridge_stair_block";
    private static final String BRIDGE_LANDING = "footbridge_landing_half";
    private static final String BRIDGE_TOP = "footbridge_landing_top";
    private static final String BRIDGE_DECK = "footbridge_walk_deck";
    private static final String BRIDGE_SHOE = "footbridge_stair_shoe";
    private static final Direction[] EDGES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    static boolean handles(String id) {
        return id.startsWith(STAIR) || id.startsWith(DECK) || id.startsWith(BALCONY) || bridgeAccess(id);
    }

    static boolean hasPlacementItem(String id) {
        return isStep(id) || isLanding(id) || adjustableDeck(id);
    }

    private static boolean bridgeAccess(String id) {
        return switch (id) {
            case BRIDGE_STEP, BRIDGE_UPPER, BRIDGE_LANDING, BRIDGE_TOP, BRIDGE_DECK, BRIDGE_SHOE -> true;
            default -> false;
        };
    }

    private static boolean isStep(String id) {
        return id.equals(STEP) || id.equals(BRIDGE_STEP);
    }

    private static boolean isLanding(String id) {
        return id.equals(LANDING) || id.equals(BRIDGE_LANDING);
    }

    private static boolean adjustableDeck(String id) {
        return id.equals(DECK + "rear") || id.equals(DECK + "drain")
                || id.equals(BALCONY + "solid") || id.equals(BALCONY + "slotted") || id.equals(BALCONY + "rail");
    }

    static BlockState place(StreetBlock block, BlockState state, BlockPlaceContext context) {
        String id = block.id();
        if (isStep(id)) return state.setValue(FACING, stairFacing(id, context.getHorizontalDirection()));
        var face = context.getClickedFace();
        var facing = state.getValue(FACING);
        if (id.equals(LANDING) && face == Direction.UP) {
            var level = context.getLevel();
            var below = context.getClickedPos().below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, SupportType.FULL)) {
                return block.state("edge_0", facing);
            }
        }
        if (!adjustableDeck(id)) return state;
        boolean floor = face == Direction.UP;
        if (face.getAxis().isHorizontal()) {
            floor = context.getClickLocation().y - context.getClickedPos().getY() < .5;
            if (id.startsWith(BALCONY)) facing = face;
        }
        return block.state((floor ? "floor_" : "") + block.form(state), facing);
    }

    static StreetPlacement snap(StreetBlock block, BlockPlaceContext context) {
        var level = context.getLevel();
        var face = context.getClickedFace();
        var target = context.getClickedPos();
        var clicked = context.replacingClickedOnBlock() ? target : target.relative(face.getOpposite());
        var support = level.getBlockState(clicked);
        String id = block.id();
        if (support.getBlock() instanceof StreetBlock other) {
            int section = section(other, support);
            var front = support.getValue(FACING);
            var ascent = stairFacing(other.id(), front);
            if (face.getAxis().isHorizontal()) {
                if (isLanding(id) || adjustableDeck(id)) {
                    int height = section >= 0 ? stairEdgeHeight(ascent, face, section) : levelHeight(other, support);
                    if (height >= 0) {
                        return landingAt(block, level, target, front, height);
                    }
                } else if (isStep(id) && section >= 0 && bridgeAccess(id) == bridgeAccess(other.id())) {
                    return extendStep(block, clicked, ascent, face, section);
                } else if (isStep(id) && levelHeight(other, support) >= 0) {
                    int height = levelHeight(other, support);
                    boolean bridge = bridgeAccess(id);
                    if (bridge && (other.id().equals(BRIDGE_DECK) || other.id().equals(BRIDGE_TOP)
                            || context.getPlayer() != null && context.getPlayer().isSecondaryUseActive())) {
                        return new StreetPlacement(target.below(height < 8 ? 1 : 0),
                                step(block, face.getOpposite(), height == 8 ? 0 : 1));
                    }
                    return new StreetPlacement(target.above(height == 16 ? 1 : 0),
                            step(block, face, height == 8 ? 1 : 0));
                }
            }
            if (face == Direction.UP && section >= 0 && (isStep(id) || isLanding(id))) {
                double height = 16 * (context.getClickLocation().y - clicked.getY());
                if (height <= 8 * (section + 1) + .01) {
                    if (isStep(id)) {
                        if (bridgeAccess(id) == bridgeAccess(other.id())) {
                            return extendStep(block, clicked, ascent, ascent, section);
                        }
                        return null;
                    }
                    return landingAt(block, level, clicked.relative(ascent), front,
                            stairEdgeHeight(ascent, ascent, section));
                }
            }
        }
        if (!isStep(id) || face != Direction.UP) return null;
        var ascent = context.getHorizontalDirection();
        var facing = stairFacing(id, ascent);
        // A player can also click the pavement under the next tread. Only use
        // neighbours that meet this cell at the right elevation and orientation.
        for (var direction : new Direction[]{facing, facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise()}) {
            for (int dy = -1; dy <= 1; dy++) {
                var pos = target.relative(direction).above(dy);
                var neighbor = level.getBlockState(pos);
                if (!(neighbor.getBlock() instanceof StreetBlock other) || neighbor.getValue(FACING) != facing
                        || bridgeAccess(id) != bridgeAccess(other.id())) continue;
                int section = section(other, neighbor);
                if (section < 0) continue;
                var next = extendStep(block, pos, ascent, direction.getOpposite(), section);
                if (next.pos().equals(target)) return next;
            }
        }
        return null;
    }

    private static StreetPlacement landingAt(StreetBlock block, BlockGetter level, BlockPos target,
                                             Direction front, int height) {
        int dy = Math.max(0, height - 1) / 16;
        int withinBlock = height - 16 * dy;
        var pos = target.above(dy);
        if (bridgeAccess(block.id())) {
            if (withinBlock == 0) withinBlock = 2;
        } else if (withinBlock == 16 && level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP, SupportType.FULL)) {
            // A solid floor already owns this cell. Lay the landing finish on its upper face.
            pos = pos.above();
            withinBlock = 0;
        }
        String form = isLanding(block.id()) ? landingPrefix(block.id(), withinBlock) + "edge_0"
                : deckPrefix(withinBlock) + block.form(block.defaultBlockState());
        return new StreetPlacement(pos, block.state(form, front));
    }

    private static StreetPlacement extendStep(StreetBlock block, BlockPos origin, Direction ascent, Direction side, int section) {
        int next = section + (side == ascent ? 1 : side == ascent.getOpposite() ? -1 : 0);
        return new StreetPlacement(origin.relative(side).above(Math.floorDiv(next, 2)),
                step(block, ascent, Math.floorMod(next, 2)));
    }

    private static BlockState step(StreetBlock block, Direction ascent, int section) {
        return block.state(section == 0 ? "join_0" : "high_join_0", stairFacing(block.id(), ascent));
    }

    private static Direction stairFacing(String id, Direction direction) {
        return bridgeAccess(id) ? direction : direction.getOpposite();
    }

    private static String landingPrefix(String id, int height) {
        if (id.equals(BRIDGE_LANDING)) return height == 16 ? "level_" : height <= 4 ? "floor_" : "";
        return switch (height) {
            case 8 -> "half_";
            case 16 -> "level_";
            default -> "";
        };
    }

    private static String deckPrefix(int height) {
        return switch (height) {
            case 0 -> "floor_";
            case 8 -> "half_";
            default -> "";
        };
    }

    static BlockState connect(StreetBlock block, BlockState state, BlockGetter level, BlockPos pos,
                              StreetKit.Connection rule) {
        var facing = state.getValue(FACING);
        if (rule.type().equals("balcony")) {
            int y = levelHeight(block, state);
            int mask = 0;
            Direction[] sides = {facing.getClockWise(), facing.getCounterClockWise(), facing};
            for (int bit = 0; bit < sides.length; bit++) {
                if (joinsWalkway(level, pos.relative(sides[bit]), sides[bit].getOpposite(), y, false, false)) mask |= 1 << bit;
            }
            var name = rule.models().get(mask);
            return block.state(block.id().endsWith("_grade") ? name : deckPrefix(y) + name, facing);
        }
        if (rule.type().equals("exterior_landing")) {
            int mask = 0;
            int y = levelHeight(block, state);
            for (int bit = 0; bit < EDGES.length; bit++) {
                var side = UrbanParts.rotate(EDGES[bit], UrbanParts.turns(facing));
                if (joinsWalkway(level, pos.relative(side), side.getOpposite(), y, true, bridgeAccess(block.id()))) mask |= 1 << bit;
            }
            String prefix = isLanding(block.id()) ? landingPrefix(block.id(), y) : "";
            return block.state(prefix + rule.models().get(mask), facing);
        }
        if (rule.type().equals("exterior_stair") || rule.type().equals("exterior_flight")) {
            int section = section(block, state);
            int mask = 0;
            for (int bit = 0; bit < 2; bit++) {
                var side = bit == 0 ? facing.getClockWise() : facing.getCounterClockWise();
                if (parallelRun(block.id(), level.getBlockState(pos.relative(side)), facing, section)) {
                    mask |= 1 << bit;
                }
            }
            String prefix = isStep(block.id()) && section == 1 ? "high_" : "";
            var joined = block.memberAt(block.state(prefix + rule.models().get(mask), facing), block.memberIndex(state));
            return state.hasProperty(MultiBlock.REFLECTED)
                    ? joined.setValue(MultiBlock.REFLECTED, MultiBlock.reflected(state)) : joined;
        }
        return state;
    }

    private static boolean parallelRun(String id, BlockState state, Direction facing, int section) {
        return state.getBlock() instanceof StreetBlock street && state.getValue(FACING) == facing
                && bridgeAccess(id) == bridgeAccess(street.id())
                && section(street, state) == section;
    }

    private static int section(StreetBlock block, BlockState state) {
        return switch (block.id()) {
            case FLIGHT -> block.memberIndex(state);
            case STEP, BRIDGE_STEP -> block.form(state).startsWith("high_") ? 1 : 0;
            case STAIR + "run_high", BRIDGE_UPPER -> 1;
            default -> -1;
        };
    }

    static boolean sameProfile(StreetBlock block, BlockState expected, BlockState actual) {
        return section(block, expected) == section(block, actual)
                && levelHeight(block, expected) == levelHeight(block, actual);
    }

    private static int levelHeight(StreetBlock block, BlockState state) {
        if (block.id().startsWith(DECK) || block.id().startsWith(BALCONY)) {
            if (block.id().endsWith("_grade") || block.form(state).startsWith("floor_")) return 0;
            return block.form(state).startsWith("half_") ? 8 : 16;
        }
        return switch (block.id()) {
            case STAIR + "landing_half" -> 8;
            case LANDING -> block.form(state).startsWith("half_") ? 8 : block.form(state).startsWith("level_") ? 16 : 0;
            case STAIR + "platform_access", STAIR + "landing_end" -> 0;
            case BRIDGE_LANDING -> block.form(state).startsWith("level_") ? 16 : block.form(state).startsWith("floor_") ? 2 : 8;
            case BRIDGE_TOP, BRIDGE_DECK -> 16;
            case BRIDGE_SHOE -> 2;
            default -> -1;
        };
    }

    private static int stairEdgeHeight(Direction ascent, Direction edge, int section) {
        int base = 8 * section;
        if (ascent == edge) return base + 8;
        if (ascent.getOpposite() == edge) return base;
        return -1;
    }

    private static boolean joinsWalkway(BlockGetter level, BlockPos pos, Direction towards, int height,
                                        boolean allowFloor, boolean bridge) {
        for (int step = -1; step <= 1; step++) {
            var at = pos.above(step);
            if (level instanceof LevelReader reader && !reader.hasChunkAt(at)) continue;
            var state = level.getBlockState(at);
            int top = -1;
            if (state.getBlock() instanceof StreetBlock street) {
                top = levelHeight(street, state);
                int section = section(street, state);
                if (section >= 0) top = stairEdgeHeight(stairFacing(street.id(), state.getValue(FACING)), towards, section);
            }
            if (top < 0 && allowFloor && state.isFaceSturdy(level, at, Direction.UP, SupportType.FULL)
                    && hasFloorExit(level, at.above(), towards)) {
                top = 16;
            }
            // The thin two-pixel bridge shoe is an intentional transition to ground level only.
            if (top >= 0 && (top + 16 * step == height
                    || bridge && Math.min(top + 16 * step, height) == 0 && Math.max(top + 16 * step, height) == 2)) return true;
        }
        return false;
    }

    private static boolean hasFloorExit(BlockGetter level, BlockPos pos, Direction towards) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                    && state.getValue(DoorBlock.FACING).getAxis() == towards.getAxis();
        }
        if (state.getBlock() instanceof BuildingDoorBlock || state.getBlock() instanceof com.l1ght.samidare.block.konbini.DoorBlock) {
            return MultiBlock.rowOf(state) == 0 && state.getValue(FACING).getAxis() == towards.getAxis();
        }
        if (state.getBlock() instanceof StreetBlock street
                && street.id().startsWith("apartment_") && street.id().endsWith("_entry")) {
            return street.memberIndex(state) == 0 && state.getValue(FACING).getAxis() == towards.getAxis();
        }
        return false;
    }

    static boolean isDoorway(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof BuildingDoorBlock
                || state.getBlock() instanceof com.l1ght.samidare.block.konbini.DoorBlock
                || state.getBlock() instanceof StreetBlock street
                        && street.id().startsWith("apartment_") && street.id().endsWith("_entry");
    }

    static void scheduleEdges(Level level, BlockPos pos) {
        for (var side : EDGES) {
            for (int step = -1; step <= 1; step++) {
                var at = pos.relative(side).above(step);
                if (!level.hasChunkAt(at)) continue;
                if (level.getBlockState(at).getBlock() instanceof StreetBlock street && handles(street.id())) {
                    level.scheduleTick(at, street, 1);
                }
            }
        }
    }

    private ExteriorAccess() {}
}
