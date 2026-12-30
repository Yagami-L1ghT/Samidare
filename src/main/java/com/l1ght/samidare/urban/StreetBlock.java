package com.l1ght.samidare.urban;

import com.l1ght.samidare.block.EdgePlacement;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.MultiBlockItem;
import com.l1ght.samidare.block.OrientedOutline;
import com.l1ght.samidare.block.PanelChunkRefresh;
import com.l1ght.samidare.block.RoadSignalBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A street block with exclusive, grid-aligned occupancy, using the normal block-item path. */
public final class StreetBlock extends MultiBlock {
    public enum WallSource implements com.l1ght.samidare.block.Props.Named {
        AUTO, LEFT, RIGHT, BELOW, ABOVE, NATIVE;
    }
    public static final EnumProperty<WallSource> WALL_SOURCE = EnumProperty.create("wall_source", WallSource.class);
    public static boolean isAccessConnector(BlockState state) {
        return state.getBlock() instanceof StreetBlock street && ExteriorAccess.handles(street.id);
    }

    public boolean isDoorLanding() {
        return spec.connection() != null && spec.connection().type().equals("exterior_landing");
    }

    public static void refreshAccessNear(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        if (before == after || !level.getServer().isSameThread()) return;
        var panels = PanelChunkRefresh.of(level);
        boolean connector = isAccessConnector(before) || isAccessConnector(after);
        if (connector) {
            if (before.getBlock() == after.getBlock() && before.getValue(FACING) == after.getValue(FACING)
                    && ExteriorAccess.sameProfile((StreetBlock) before.getBlock(), before, after)) return;
        } else if (!panels.nearLanding(pos)) return;

        var chunk = panels.readyChunk(level, pos);
        if (chunk == null) return;
        // Only landings have a dependency on a non-Samidare door or the floor below it.
        if (connector || ExteriorAccess.isDoorway(before) || ExteriorAccess.isDoorway(after)
                || ExteriorAccess.isDoorway(chunk.getBlockState(pos.above()))) {
            ExteriorAccess.scheduleEdges(level, pos);
        }
    }
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Direction[] VERTICAL = {Direction.DOWN, Direction.UP};
    private static final Direction[] SCAFFOLD = {Direction.DOWN, Direction.UP, Direction.EAST, Direction.WEST, Direction.SOUTH};
    private static final Direction[] ACROSS = {Direction.EAST, Direction.WEST};
    private static final Direction[] IN_PLANE = {Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST};
    private record Member(StreetKit.Form form, StreetKit.Cell cell, int index) {}

    private final String id;
    private final StreetKit.Spec spec;
    private final IntegerProperty part;
    private final EnumProperty<StreetSignal.Lamp> signalLamp;
    private final List<Member> members;
    private final int[] sharedOutlines;
    private final int[] sharedCollisions;
    private final boolean stackableGate;
    private final java.util.Map<BlockState, VoxelShape> collisionShapes = new java.util.concurrent.ConcurrentHashMap<>();

    public StreetBlock(Properties properties, String id, StreetKit.Spec spec) {
        this(properties, id, spec, spec.forms().stream().mapToInt(form -> form.cells().size()).sum());
    }

    private StreetBlock(Properties properties, String id, StreetKit.Spec spec, int count) {
        this(properties, id, spec, count == 1 ? null : IntegerProperty.create("part", 0, count - 1), StreetSignal.property(id));
    }

    private StreetBlock(Properties properties, String id, StreetKit.Spec spec, IntegerProperty part,
                        EnumProperty<StreetSignal.Lamp> signalLamp) {
        super(properties, 1, 1, options(spec, part, signalLamp));
        this.id = id;
        this.spec = spec;
        stackableGate = id.equals("garden_single_gate");
        this.part = part;
        this.signalLamp = signalLamp;
        var values = new java.util.ArrayList<Member>();
        for (var form : spec.forms())
            for (int n = 0; n < form.cells().size(); n++) values.add(new Member(form, form.cells().get(n), n));
        members = List.copyOf(values);
        // Only canonicalize world-independent, axis-aligned part geometry. The two maps
        // must remain independent: an outline never implies an identical collision.
        boolean shareParts = part != null && !hasDynamicShape() && spec.outline() == null;
        sharedOutlines = shareParts ? Shape.representatives(members.size(), i -> members.get(i).cell().boxes()) : null;
        sharedCollisions = shareParts ? Shape.representatives(members.size(), i -> members.get(i).cell().collision()) : null;
        var state = state(spec.defaultForm(), Direction.NORTH);
        if (signalLamp != null) state = state.setValue(signalLamp, StreetSignal.defaultLamp(spec.defaultForm()));
        if (state.hasProperty(RoadSignalBlock.WIRED)) state = state.setValue(RoadSignalBlock.WIRED, false);
        if (state.hasProperty(WALL_SOURCE)) state = state.setValue(WALL_SOURCE, WallSource.AUTO);
        registerDefaultState(state);
    }

    private static Property<?>[] options(StreetKit.Spec spec, IntegerProperty part, EnumProperty<StreetSignal.Lamp> signalLamp) {
        var properties = StreetSignal.properties(part, signalLamp);
        if (spec.wallSkin() != null) {
            properties = java.util.Arrays.copyOf(properties, properties.length + 1);
            properties[properties.length - 1] = WALL_SOURCE;
        }
        return spec.forms().stream().anyMatch(form -> form.cells().size() > 1) ? withReflection(properties) : properties;
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        var result = super.mirror(state, mirror);
        if (!state.hasProperty(WALL_SOURCE) || mirror == net.minecraft.world.level.block.Mirror.NONE) return result;
        return result.setValue(WALL_SOURCE, switch (state.getValue(WALL_SOURCE)) {
            case LEFT -> WallSource.RIGHT;
            case RIGHT -> WallSource.LEFT;
            default -> state.getValue(WALL_SOURCE);
        });
    }

    @Override
    protected MapCodec<StreetBlock> codec() {
        return simpleCodec(properties -> new StreetBlock(properties, id, spec));
    }

    private Member member(BlockState state) { return members.get(part == null ? 0 : state.getValue(part)); }

    String id() { return id; }
    String form(BlockState state) { return member(state).form().name(); }
    int memberIndex(BlockState state) { return member(state).index(); }

    boolean hasForm(String form) { return spec.forms().stream().anyMatch(value -> value.name().equals(form)); }

    public int mesh(BlockState state) {
        var member = member(state);
        return signalLamp == null ? member.cell().mesh() : StreetSignal.mesh(signalLamp, state.getValue(signalLamp), member.index());
    }

    public boolean cyclesSignal() {
        return signalLamp != null;
    }

    public void refreshSignal(ServerLevel level, BlockPos pos, BlockState state) {
        var root = anchorPos(state, pos);
        if (!root.equals(pos)) {
            if (level.hasChunkAt(root) && level.getBlockState(root).is(this)) level.scheduleTick(root, this, 1);
            return;
        }
        var positions = cells(state, root);
        if (positions.stream().anyMatch(cell -> !level.hasChunkAt(cell))) {
            level.scheduleTick(root, this, 20);
            return;
        }
        int tick = RoadSignalBlock.cycleTick(level.getGameTime(), state.getValue(FACING));
        boolean wired = state.getValue(RoadSignalBlock.WIRED);
        var lamp = wired ? positions.stream().anyMatch(level::hasNeighborSignal) ? StreetSignal.Lamp.GREEN : StreetSignal.Lamp.RED
                : StreetSignal.lamp(signalLamp, tick);
        for (var cell : positions) {
            var old = level.getBlockState(cell);
            if (!memberMatches(old, state, cell, root)) continue;
            var next = old.setValue(signalLamp, lamp).setValue(RoadSignalBlock.WIRED, wired);
            if (old != next) level.setBlock(cell, next, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        }
        if (!wired) level.scheduleTick(root.immutable(), this, StreetSignal.untilChange(signalLamp, tick));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation orientation, boolean moved) {
        if (cyclesSignal() && level instanceof ServerLevel server && state.getValue(RoadSignalBlock.WIRED)) {
            BlockPos root = anchorPos(state, pos);
            if (level.hasChunkAt(root) && level.getBlockState(root).is(this)) refreshSignal(server, root, level.getBlockState(root));
        }
    }

    public String wallSkin() { return spec.wallSkin(); }

    public int turns(BlockState state) { return UrbanParts.turns(state.getValue(FACING)); }

    public BlockItem createItem() {
        return superseded() || ExteriorAccess.hasPlacementItem(id) || UtilityStay.handles(id)
                ? new StreetPlacement.Item(this) : new MultiBlockItem(this);
    }

    public boolean hasStructure() {
        return !superseded() && spec.forms().stream().anyMatch(form -> form.cells().size() > 1);
    }

    boolean superseded() { return spec.successor() != null; }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        if (!superseded()) return super.getCloneItemStack(level, pos, state, includeData);
        return successorItem();
    }

    ItemStack successorItem() {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                "samidare", spec.successor())));
    }

    public BlockState state(String form, Direction facing) {
        var state = defaultBlockState().setValue(FACING, facing);
        if (form == null) return state;
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).form().name().equals(form)) return part == null ? state : state.setValue(part, i);
        }
        throw new IllegalArgumentException("Unknown form " + form + " for " + id);
    }

    public boolean sameAccessProfile(BlockState expected, BlockState actual) {
        return ExteriorAccess.sameProfile(this, expected, actual);
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        return pos.subtract(memberOffset(state, member(state).cell().offset(state.getValue(FACING))));
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        return cells(defaultBlockState().setValue(FACING, facing), anchor);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        Direction facing = state.getValue(FACING);
        return member(state).form().cells().stream().map(cell -> anchor.offset(memberOffset(state, cell.offset(facing)))).toList();
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return part == null ? state : state.setValue(part, state.getValue(part) - member(state).index() + index);
    }

    @Override
    public boolean memberMatches(BlockState state, BlockState group, BlockPos pos, BlockPos anchor) {
        return super.memberMatches(state, group, pos, anchor)
                && (connectsTallWindow() || spec.mount().equals("exterior_flight") || member(state).form() == member(group).form());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context instanceof StreetPlacement.Context snapped) {
            return connect(snapped.state, context.getLevel(), context.getClickedPos());
        }
        var state = super.getStateForPlacement(context);
        if (id.startsWith("city_mark_")) state = MarkingPorts.match(this, state, context);
        if (spec.southFront()) state = state.setValue(FACING, EdgePlacement.front(context).getOpposite());
        boolean beam = spec.connection() != null && spec.connection().type().equals("w_beam");
        if (id.equals("footbridge_edge_panel") || beam) {
            BlockState initial = state;
            state = EdgePlacement.extend(context, initial, (neighbor, side) -> neighbor.is(this)
                            || beam && neighbor.getBlock() instanceof StreetBlock rail
                            && rail.spec.connection() != null && rail.spec.connection().type().equals("w_beam"),
                    neighbor -> initial.setValue(FACING, neighbor.getValue(FACING)));
        }
        if (id.equals("junction_gantry_crossbar")) {
            BlockState initial = state;
            state = EdgePlacement.extend(context, initial, StreetBlock::gantryPointsTo,
                    neighbor -> initial.setValue(FACING, neighbor.getValue(FACING)));
        } else if (id.equals("junction_gantry_head")) {
            // Aim down the span on the first post; turn back to meet an existing beam.
            Direction span = context.getHorizontalDirection();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var pos = context.getClickedPos().relative(side);
                if (context.getLevel().hasChunkAt(pos)
                        && gantryPointsTo(context.getLevel().getBlockState(pos), side.getOpposite())) {
                    span = side;
                    break;
                }
            }
            state = state.setValue(FACING, span.getCounterClockWise());
        }
        if (isDiagonalFacade()) state = state.setValue(FACING, diagonalFacing(context));
        if (ExteriorAccess.handles(id)) state = ExteriorAccess.place(this, state, context);
        Direction face = context.getClickedFace();
        if (stackableGate && face == Direction.UP) {
            var lower = context.getLevel().getBlockState(context.getClickedPos().below());
            if (lower.is(this)) {
                if (form(lower).startsWith("upper_")) return null;
                return state(gateOpen(lower) ? "upper_open" : "upper_closed", lower.getValue(FACING));
            }
        }
        if (spec.connection() != null && spec.connection().group().equals("fuel_canopy")) {
            return connect(state.setValue(FACING, Direction.NORTH), context.getLevel(), context.getClickedPos());
        }
        if (face.getAxis().isHorizontal() && (spec.mount().equals("diagonal_face") || hasForm("wall_mount"))) {
            BlockState backing = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            boolean diagonal = spec.mount().equals("diagonal_face") && backing.getBlock() instanceof StreetBlock wall
                    && wall.isDiagonalFacade();
            if (diagonal) {
                Direction wallFacing = backing.getValue(FACING);
                if (face == wallFacing.getOpposite() || face == wallFacing.getCounterClockWise()) {
                    // The canopy and the corner screen use the same two exposed faces.
                    // Follow the backing, not the viewing angle, on both sides of the chamfer.
                    return connect(state(hasForm("cinema") ? "cinema" : spec.defaultForm(), wallFacing),
                            context.getLevel(), context.getClickedPos());
                }
                return null;
            }
            if (hasForm("wall_mount")) return state("wall_mount", face);
        }
        if ((spec.mount().equals("ground") || spec.mount().equals("edge") || spec.mount().equals("fuel_island_module"))
                && face != Direction.UP && !(id.equals("footbridge_edge_panel") && face.getAxis().isHorizontal()
                && context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite())).is(this)
                && state.getValue(FACING).getAxis() != face.getAxis())) {
            return null;
        } else if (spec.mount().equals("yard_gate") && face.getAxis().isHorizontal()) {
            BlockState support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (!isYardMasonry(support)) return null;
            Direction facing = state.getValue(FACING);
            if (isFitting(support, "garden_pier") && support.getValue(FACING).getAxis() != face.getAxis()) {
                facing = support.getValue(FACING);
            } else if (facing.getAxis() == face.getAxis()) {
                facing = face.getCounterClockWise();
            }
            state = state.setValue(FACING, facing);
        } else if (spec.mount().equals("stair")) {
            // Keep looking in the direction of ascent when placing farther up the flight.
            state = state.setValue(FACING, context.getHorizontalDirection());
        } else if (spec.mount().equals("flag")) {
            if (!face.getAxis().isHorizontal()) return null;
            state = state.setValue(FACING, face.getCounterClockWise());
        } else if (spec.mount().equals("signal_head")) {
            var arm = context.getLevel().getBlockState(context.getClickedPos().above());
            if (face != Direction.DOWN || !isFitting(arm, "signal_arm")) return null;
            var facing = context.getHorizontalDirection();
            state = state.setValue(FACING, signalArmAlong(arm, facing) ? facing : arm.getValue(FACING));
        } else if (isFitting(state, "signal_arm") && face.getAxis().isHorizontal()) {
            var support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (isSignalPole(support) || signalArmAlong(support, face.getCounterClockWise())) {
                state = state.setValue(FACING, face.getCounterClockWise());
            }
        } else if (spec.mount().equals("viaduct_sign") && hasForm("gantry_front") && face.getAxis().isHorizontal()) {
            var support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            String bracket = directionBoardBracket(support, face);
            state = bracket.equals("wall") ? state.setValue(FACING, face) : state(bracket, face);
        } else if (spec.mount().equals("scaffold_deck") && face.getAxis().isHorizontal()) {
            state = state.setValue(FACING, face.getOpposite());
        } else if (spec.mount().equals("fuel_trim")) {
            if (!face.getAxis().isHorizontal()) return null;
            state = state.setValue(FACING, face);
        } else if (spec.mount().equals("viaduct_beam_seat") && face.getAxis().isHorizontal()) {
            var backing = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (backing.getBlock() instanceof StreetBlock girder && girder.id.startsWith("viaduct_plate_beam")
                    && backing.getValue(FACING).getAxis() == face.getAxis()) {
                state = state.setValue(FACING, face.getOpposite());
            }
        } else if (UtilityStay.handles(id)) {
            state = UtilityStay.place(this, state, context);
            if (state == null) return null;
        } else if ((spec.mount().equals("utility_shaft") || spec.mount().equals("utility_top")) && face == Direction.UP) {
            var lower = context.getLevel().getBlockState(context.getClickedPos().below());
            if (isUtilityPoleSection(lower)) state = state.setValue(FACING, lower.getValue(FACING));
        } else if (spec.mount().equals("utility_service")) {
            BlockState socket = context.getLevel().getBlockState(context.getClickedPos().below());
            if (socket.getBlock() instanceof StreetBlock fixture && fixture.id.equals("utility_wire_entry")) {
                state = state.setValue(FACING, socket.getValue(FACING));
            }
        } else if (isUtilityWire()) {
            var facing = wireFacing(context);
            if (facing == null) return null;
            state = state.setValue(FACING, facing);
        } else if (isWBeam() && face.getAxis().isHorizontal()) {
            var support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (support.getBlock() instanceof StreetBlock rail && rail.isWBeam()) {
                var front = support.getValue(FACING);
                if (front.getAxis() != face.getAxis()) state = state.setValue(FACING, front);
            }
        } else if (spec.mount().equals("fuel_island_end") || spec.mount().equals("fuel_island_module")) {
            state = state.setValue(FACING, fuelIslandFacing(context, state.getValue(FACING)));
        } else if ((spec.mount().equals("wall") || spec.mount().equals("wall_or_floor") || spec.mount().equals("pole")
                || spec.mount().equals("viaduct_fascia") || spec.mount().equals("viaduct_sign")
                || spec.mount().equals("wall_optional")
                || spec.mount().equals("footbridge_nameplate") || spec.mount().equals("wash_wall") || spec.mount().equals("roof_access")
                || spec.mount().equals("porch_canopy") || spec.mount().equals("sash_face") || spec.mount().equals("scaffold_face")
                || spec.mount().equals("scaffold_tie")
                || spec.mount().equals("fuel_fascia"))
                && face.getAxis().isHorizontal()) {
            var support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (!spec.mount().equals("wall_or_floor") || !support.isAir())
                state = state.setValue(FACING, EdgePlacement.mountedFront(context));
        }
        return connect(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public boolean hasSupport(Level level, BlockPos pos, Direction facing) {
        return supported(level, pos, facing);
    }

    @Override
    public boolean hasSupport(Level level, BlockPos pos, BlockState state) {
        return canSurvive(state, level, pos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos anchor = anchorPos(state, pos);
        Direction front = state.getValue(FACING);
        if (stackableGate && form(state).startsWith("upper_")) {
            return gateHalf(level.getBlockState(pos.below()), front, false);
        }
        if (form(state).equals("wall_mount")) return sturdy(level, anchor.relative(front.getOpposite()), front);
        if (reflected(state) && spec.mount().equals("flag")) {
            return carpSocket(level.getBlockState(anchor.relative(front.getClockWise())), front.getCounterClockWise());
        }
        if (reflected(state) && spec.mount().equals("signal_head")) {
            return signalArmAlong(level.getBlockState(anchor.above()), front)
                    && signalArmAlong(level.getBlockState(anchor.above().relative(front.getCounterClockWise())), front);
        }
        if (spec.mount().equals("utility_stay")) return UtilityStay.cableSupported(level, anchor, front, form(state));
        return supported(level, anchor, front);
    }

    private boolean supported(LevelReader level, BlockPos anchor, Direction facing) {
        return switch (spec.mount()) {
            case "flag" -> carpSocket(level.getBlockState(anchor.relative(facing.getCounterClockWise())), facing.getClockWise());
            case "wheel" -> isFitting(level.getBlockState(anchor.below()), "carp_pole");
            case "pole" -> isSignalPole(level.getBlockState(anchor.relative(facing.getOpposite())));
            case "signal_head" -> signalArmAlong(level.getBlockState(anchor.above()), facing)
                    && signalArmAlong(level.getBlockState(anchor.above().relative(facing.getClockWise())), facing);
            case "wall", "roof_access" -> sturdy(level, anchor.relative(facing.getOpposite()), facing);
            case "scaffold_face" -> isFitting(level.getBlockState(anchor.relative(facing.getOpposite())), "site_scaffold");
            case "scaffold_deck" -> isFitting(level.getBlockState(anchor.relative(facing)), "site_scaffold")
                    || sturdy(level, anchor.below(), Direction.UP);
            case "scaffold_tie" -> sturdy(level, anchor.relative(facing.getOpposite()), facing)
                    && isFitting(level.getBlockState(anchor.relative(facing)), "site_scaffold");
            case "utility_service" -> {
                var socket = level.getBlockState(anchor.below());
                var pole = level.getBlockState(anchor.relative(facing));
                yield socket.getBlock() instanceof StreetBlock connector && connector.id.equals("utility_wire_entry")
                        && socket.getValue(FACING) == facing && pole.getBlock() instanceof StreetBlock mast
                        && (mast.id.startsWith("urban_utility_pole_") && mast.member(pole).cell().at()[1] == 3
                            || mast.id.equals("utility_pole") || mast.id.equals("utility_pole_steps")
                            || mast.id.equals("utility_pole_transformer"));
            }
            case "utility_shaft", "utility_top" -> isUtilityPoleSection(level.getBlockState(anchor.below()))
                    || sturdy(level, anchor.below(), Direction.UP);
            case "utility_stay_ground" -> sturdy(level, anchor.below(), Direction.UP);
            case "ridge_aerial" -> {
                String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(anchor.below()).getBlock()).getPath();
                yield name.startsWith("kawara_") && name.endsWith("_ridge_low");
            }
            case "porch_canopy" -> {
                var backing = anchor.relative(facing.getOpposite());
                yield sturdy(level, backing, facing) || sturdy(level, backing.above(), facing);
            }
            case "sash_face" -> {
                var backing = anchor.relative(facing.getOpposite());
                var base = level.getBlockState(backing);
                yield base.getBlock() instanceof StreetBlock street && street.wallSkin() != null
                            && base.getValue(FACING) == facing
                        || sturdy(level, backing, facing);
            }
            case "wall_or_floor" -> sturdy(level, anchor.relative(facing.getOpposite()), facing)
                    || sturdy(level, anchor.below(), Direction.UP);
            case "viaduct_fascia" -> {
                BlockPos backing = anchor.relative(facing.getOpposite());
                BlockState support = level.getBlockState(backing);
                yield support.getBlock() instanceof StreetBlock block && block.id.startsWith("viaduct_plate_beam")
                        || sturdy(level, backing, facing);
            }
            case "viaduct_sign" -> {
                yield supportsDirectionBoard(level, anchor.relative(facing.getOpposite()), facing)
                        || sturdy(level, anchor.below(), Direction.UP);
            }
            case "diagonal_face" -> {
                yield diagonalBacking(level.getBlockState(anchor.relative(facing)), facing)
                        || diagonalBacking(level.getBlockState(anchor.relative(facing.getClockWise())), facing);
            }
            case "ceiling" -> sturdy(level, anchor.above(), Direction.DOWN);
            case "ground", "fuel_island_end", "fuel_island_module" -> sturdy(level, anchor.below(), Direction.UP);
            case "yard_gate" -> sturdy(level, anchor.below(), Direction.UP)
                    || isYardMasonry(level.getBlockState(anchor.relative(facing.getClockWise())))
                    || isYardMasonry(level.getBlockState(anchor.relative(facing.getCounterClockWise())));
            case "edge" -> isFootbridgeDeck(level.getBlockState(anchor.below())) || sturdy(level, anchor.below(), Direction.UP);
            case "footbridge_ceiling" -> isFootbridgeDeck(level.getBlockState(anchor.above()));
            case "fuel_roof_ceiling" -> isFuelCanopy(level.getBlockState(anchor.above()));
            case "fuel_trim" -> isFuelCanopy(level.getBlockState(anchor.relative(facing.getOpposite())));
            case "fuel_fascia" -> {
                BlockPos backing = anchor.relative(facing.getOpposite());
                BlockPos end = backing.relative(facing.getOpposite());
                yield isFuelCanopy(level.getBlockState(backing))
                        || level.getBlockState(backing).isAir() && isFuelCanopy(level.getBlockState(end));
            }
            case "wash_wall" -> sturdy(level, anchor.relative(facing.getOpposite()), facing);
            case "footbridge_nameplate" -> {
                BlockPos backing = anchor.relative(facing.getOpposite());
                yield isFootbridgeDeck(level.getBlockState(backing)) || sturdy(level, backing, facing);
            }
            default -> true;
        };
    }

    private static boolean carpSocket(BlockState state, Direction outward) {
        return isFitting(state, "carp_pole") || state.getBlock() instanceof StreetBlock line
                && line.id.equals("koinobori_crossline") && state.getValue(FACING).getAxis() != outward.getAxis();
    }

    private static boolean sturdy(LevelReader level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face, SupportType.CENTER);
    }

    public static boolean supportsDirectionBoard(LevelReader level, BlockPos backing, Direction front) {
        var state = level.getBlockState(backing);
        return state.getBlock() instanceof StreetBlock block && block.id.equals("viaduct_sign_tray")
                || signalArmAlong(state, front) || isGantryBeam(state, front) || sturdy(level, backing, front);
    }

    public static String directionBoardBracket(BlockState backing, Direction front) {
        // A centred 5px beam needs the 8px bracket on either face, regardless
        // of which end was used to extend the run. The old gantry is offset.
        if (modularGantryBeam(backing) && backing.getValue(FACING).getAxis() == front.getAxis()) return "gantry_back";
        if (isGantryBeam(backing, front)) return backing.getValue(FACING) == front ? "gantry_front" : "gantry_back";
        if (signalArmAlong(backing, front)) return "signal_arm";
        return "wall";
    }

    private static boolean diagonalBacking(BlockState state, Direction facing) {
        return state.getBlock() instanceof StreetBlock block && block.isDiagonalFacade()
                && state.getValue(FACING) == facing;
    }

    private boolean isDiagonalFacade() {
        return id.contains("_diagonal_wall") || id.contains("_diagonal_window")
                || id.endsWith("_diagonal_floor") || id.equals("commercial_diagonal_entry");
    }

    private static Direction diagonalFacing(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        var level = context.getLevel();
        for (var side : VERTICAL) {
            var neighbor = level.getBlockState(pos.relative(side));
            if (neighbor.getBlock() instanceof StreetBlock wall && wall.isDiagonalFacade()) {
                return neighbor.getValue(FACING);
            }
        }
        // Local north places the exposed half of this profile towards south-west.
        float yaw = context.getPlayer() == null ? context.getHorizontalDirection().toYRot() : context.getRotation();
        Direction front = Direction.fromYRot(yaw - 45);
        for (var facing : new Direction[]{front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise()}) {
            var offset = UrbanParts.rotate(new BlockPos(1, 0, 1), UrbanParts.turns(facing));
            if (diagonalBacking(level.getBlockState(pos.offset(offset)), facing)
                    || diagonalBacking(level.getBlockState(pos.subtract(offset)), facing)) return facing;
        }
        return front;
    }

    private static boolean isFootbridgeDeck(BlockState support) {
        return support.getBlock() instanceof StreetBlock block && (block.id.equals("footbridge_walk_deck")
                || block.id.equals("footbridge_landing_top"));
    }

    private static boolean isFitting(BlockState state, String group) {
        return state.getBlock() instanceof StreetBlock block && block.spec.connection() != null
                && block.spec.connection().group().equals(group);
    }

    private static boolean isYardMasonry(BlockState state) {
        return state.getBlock() instanceof StreetBlock wall && wall.connectsGardenWall();
    }

    public boolean connectsGardenWall() {
        var rule = spec.connection();
        return rule != null && (rule.type().equals("yard_wall") || rule.type().equals("yard_pier"));
    }

    private static boolean isYardGateEdge(BlockState state, Direction side) {
        return state.getBlock() instanceof StreetBlock gate && gate.spec.mount().equals("yard_gate")
                && state.getValue(FACING).getAxis() != side.getAxis();
    }

    private static int yardMask(BlockGetter level, BlockPos pos, Direction facing, boolean pier) {
        int mask = 0;
        int turns = UrbanParts.turns(facing);
        for (int i = 0; i < HORIZONTAL.length; i++) {
            Direction side = UrbanParts.rotate(HORIZONTAL[i], turns);
            BlockPos adjacent = pos.relative(side);
            // Reuse a saved edge while the chunk on its other side is still loading.
            if (level instanceof LevelReader reader && !reader.hasChunkAt(adjacent)) continue;
            BlockState neighbor = level.getBlockState(adjacent);
            if (isYardMasonry(neighbor) || isYardGateEdge(neighbor, side)) mask |= 1 << i;
        }
        if (!pier && isYardMasonry(level.getBlockState(pos.below()))) mask |= 16;
        if (isYardMasonry(level.getBlockState(pos.above()))) mask |= pier ? 16 : 32;
        return mask;
    }

    private boolean isUtilityWire() {
        return spec.connection() != null && spec.connection().type().equals("utility_wire");
    }

    private boolean isWirePoleTop(BlockState state, String wire) {
        if (id.equals("utility_pole_top")) return true;
        if (!id.startsWith("urban_utility_pole_") || member(state).cell().at()[1] != 4) return false;
        return !wire.equals("utility_wire_block_two_level")
                || id.equals("urban_utility_pole_double_level") || id.equals("urban_utility_pole_transformer");
    }

    private int wireEnd(BlockState neighbor, Direction facing) {
        if (!(neighbor.getBlock() instanceof StreetBlock block)) return 0;
        // The explicitly labeled branch fitting has a central junction, but cannot terminate a second tier
        // or supply the off-centre conductors of two- and three-wire runs.
        if (spec.connection().group().equals("utility_wire_block_1") && block.id.equals("utility_wire_branch_branch")) return 1;
        if (neighbor.getValue(FACING).getAxis() != facing.getAxis()) return 0;
        if (isFitting(neighbor, spec.connection().group())) return 1;
        return block.isWirePoleTop(neighbor, spec.connection().group()) ? 2 : 0;
    }

    private Direction wireFacing(BlockPlaceContext context) {
        var face = context.getClickedFace();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var group = spec.connection().group();
        if (face.getAxis().isHorizontal()) {
            var support = level.getBlockState(pos.relative(face.getOpposite()));
            if (support.getBlock() instanceof StreetBlock block
                    && (isFitting(support, group) || block.isWirePoleTop(support, group))) {
                var facing = support.getValue(FACING);
                return facing.getAxis() != face.getAxis() ? facing : null;
            }
            if (isUtilityPoleSection(support)) return null;
        }
        var axis = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection();
        var facing = axis.getClockWise();
        for (Direction candidate : new Direction[]{facing, facing.getClockWise()}) {
            if (wireEnd(level.getBlockState(pos.relative(candidate.getClockWise())), candidate) > 0
                    || wireEnd(level.getBlockState(pos.relative(candidate.getCounterClockWise())), candidate) > 0) return candidate;
        }
        return facing;
    }

    static boolean isUtilityPoleSection(BlockState state) {
        if (!(state.getBlock() instanceof StreetBlock pole)) return false;
        return pole.id.startsWith("urban_utility_pole_") || switch (pole.id) {
            case "utility_pole", "utility_pole_base", "utility_pole_steps", "utility_pole_transformer", "utility_pole_top" -> true;
            default -> false;
        };
    }

    private static boolean transformerBelow(BlockGetter level, BlockPos pos, Direction facing) {
        for (var at = pos.below(); at.getY() >= level.getMinY(); at = at.below()) {
            var state = level.getBlockState(at);
            if (!(state.getBlock() instanceof StreetBlock pole) || state.getValue(FACING) != facing
                    || !pole.spec.mount().equals("utility_shaft")) return false;
            if (pole.id.equals("utility_pole_transformer")) return true;
        }
        return false;
    }

    private static void refreshPoleHead(Level level, BlockPos pos) {
        for (var at = pos.above(); at.getY() < level.getMaxY() + 1; at = at.above()) {
            if (!level.hasChunkAt(at) || !(level.getBlockState(at).getBlock() instanceof StreetBlock pole)
                    || !pole.hasForm("transformer")) return;
            level.scheduleTick(at, pole, 1);
            if (pole.spec.mount().equals("utility_top")) return;
        }
    }

    private Direction fuelIslandFacing(BlockPlaceContext context, Direction facing) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        boolean turn = false;
        for (Direction side : HORIZONTAL) {
            if (!hasFuelIslandEdge(level.getBlockState(pos.relative(side)), side.getOpposite())) continue;
            if (spec.mount().equals("fuel_island_end")) return side.getCounterClockWise();
            if (side.getAxis() != facing.getAxis()) return facing;
            turn = true;
        }
        return turn ? facing.getClockWise() : facing;
    }

    private static boolean hasFuelIslandEdge(BlockState state, Direction towards) {
        if (!(state.getBlock() instanceof StreetBlock block) || block.member(state).index() != 0) return false;
        Direction facing = state.getValue(FACING);
        return switch (block.spec.mount()) {
            case "fuel_island_end" -> facing.getClockWise() == towards;
            case "fuel_island_module" -> facing.getAxis() != towards.getAxis();
            default -> isFitting(state, "fuel_island");
        };
    }

    private static boolean isFuelCanopy(BlockState state) {
        return state.getBlock() instanceof StreetBlock block
                && (block.id.equals("fuel_station_canopy_red") || block.id.equals("fuel_station_canopy_white"));
    }

    private boolean isWBeam() {
        return spec.mount().equals("w_beam_terminal")
                || spec.connection() != null && spec.connection().type().equals("w_beam");
    }

    private boolean acceptsWBeam(BlockState state, Direction front, Direction port) {
        if (!(state.getBlock() instanceof StreetBlock rail) || !rail.isWBeam()) return false;
        if (!rail.spec.mount().equals("w_beam_terminal")) return state.getValue(FACING) == front;
        return switch (rail.form(state)) {
            case "right" -> state.getValue(FACING) == front && port == front.getCounterClockWise();
            case "left" -> state.getValue(FACING) == front && port == front.getClockWise();
            default -> state.getValue(FACING) == front.getCounterClockWise() && port == front.getCounterClockWise();
        };
    }

    private BlockState connectWBeam(BlockState state, BlockGetter level, BlockPos pos) {
        var front = state.getValue(FACING);
        var east = front.getClockWise();
        var west = front.getCounterClockWise();
        if (spec.mount().equals("w_beam_terminal")) {
            for (Direction candidate : new Direction[]{front, front.getClockWise(), front.getCounterClockWise(),
                    front.getOpposite()}) {
                var right = candidate.getClockWise();
                var left = candidate.getCounterClockWise();
                if (isFitting(level.getBlockState(pos.relative(left)), "street_w_beam")
                        && level.getBlockState(pos.relative(left)).getValue(FACING) == candidate) return state("right", candidate);
                if (isFitting(level.getBlockState(pos.relative(right)), "street_w_beam")
                        && level.getBlockState(pos.relative(right)).getValue(FACING) == candidate) return state("left", candidate);
            }
            return state;
        }
        int mask = acceptsWBeam(level.getBlockState(pos.relative(east)), front, west) ? 2 : 0;
        if (acceptsWBeam(level.getBlockState(pos.relative(west)), front, east)) mask |= 8;
        return state(spec.connection().models().get(mask), front);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (cyclesSignal()) {
            var front = state.getValue(FACING);
            boolean detached = spec.mount().equals("signal_head")
                    ? side == Direction.UP && !signalArmAlong(neighbor, front)
                    : side == front.getOpposite() && !isSignalPole(neighbor);
            return detached && level.hasChunkAt(neighborPos) ? Blocks.AIR.defaultBlockState() : state;
        }
        if (member(state).index() != 0) {
            if (spec.mount().equals("signal_head") && !canSurvive(state, level, pos)) {
                ticks.scheduleTick(anchorPos(state, pos), this, 1);
            }
            return connectsTallWindow() || spec.mount().equals("exterior_flight") ? connect(state, level, pos) : state;
        }
        if (!canSurvive(state, level, pos) && (form(state).equals("wall_mount") || switch (spec.mount()) {
            case "flag", "wheel", "pole", "signal_head", "ground", "edge", "ceiling", "diagonal_face", "viaduct_fascia", "viaduct_sign", "footbridge_ceiling", "footbridge_nameplate",
                 "fuel_roof_ceiling", "fuel_island_end", "fuel_island_module", "fuel_fascia", "fuel_trim", "wash_wall",
                 "roof_access", "porch_canopy", "sash_face", "scaffold_face", "scaffold_deck", "scaffold_tie", "ridge_aerial",
                 "utility_service", "utility_stay", "utility_stay_ground", "yard_gate" -> true;
            default -> false;
        })) {
            ticks.scheduleTick(pos, this, 1);
            return state;
        }
        return connect(state, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide() && cyclesSignal() && !previous.is(this)) level.scheduleTick(pos, this, 1);
        if (!level.isClientSide() && isFascia() && !previous.is(this)) scheduleFasciaNeighbors(level, pos, state);
        if (!previous.is(this) && isDoorLanding() && level instanceof ServerLevel server && server.getServer().isSameThread()) {
            PanelChunkRefresh.of(server).landing(pos, true);
        }
        if (!level.isClientSide() && !previous.is(this)) {
            UtilityStay.scheduleLower(level, pos, state);
            if (isUtilityPoleSection(state)) UtilityStay.scheduleAttachments(level, pos);
            if (spec.mount().equals("utility_shaft")) refreshPoleHead(level, pos);
        }
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.samidare$removed(state, level, pos, replacement, moving);
        if (!level.isClientSide() && isFascia() && !replacement.is(this)) scheduleFasciaNeighbors(level, pos, state);
        if (!replacement.is(this) && isDoorLanding() && level instanceof ServerLevel server && server.getServer().isSameThread()) {
            PanelChunkRefresh.of(server).landing(pos, false);
        }
        if (!level.isClientSide() && !replacement.is(this)) {
            UtilityStay.scheduleLower(level, pos, state);
            if (isUtilityPoleSection(state)) UtilityStay.scheduleAttachments(level, pos);
            if (spec.mount().equals("utility_shaft")) refreshPoleHead(level, pos);
        }
    }

    private boolean isFascia() {
        return spec.connection() != null && spec.connection().type().equals("fascia");
    }

    private void scheduleFasciaNeighbors(Level level, BlockPos pos, BlockState state) {
        var facing = state.getValue(FACING);
        for (var side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            for (int step = 1; step <= spec.connection().variations(); step++) {
                var at = pos.relative(side, step);
                if (!level.hasChunkAt(at)) break;
                var neighbor = level.getBlockState(at);
                if (!isFitting(neighbor, spec.connection().group()) || neighbor.getValue(FACING) != facing) break;
                level.scheduleTick(at, neighbor.getBlock(), 1);
            }
        }
    }

    private int fasciaLength(BlockGetter level, BlockPos pos, Direction facing, Direction side) {
        int length = 0;
        for (int step = 1; step <= spec.connection().variations(); step++) {
            var next = level.getBlockState(pos.relative(side, step));
            if (!isFitting(next, spec.connection().group()) || next.getValue(FACING) != facing) break;
            length++;
        }
        return length;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos,
                        net.minecraft.util.RandomSource random) {
        if (cyclesSignal()) refreshSignal(level, pos, state);
        else if (!canSurvive(state, level, pos)) level.destroyBlock(pos, true);
        else if (isFascia() || ExteriorAccess.handles(id) || UtilityStay.handles(id) || hasForm("transformer")) {
            var joined = connect(state, level, pos);
            if (joined != state) level.setBlock(pos, joined, UPDATE_ALL);
        }
    }

    public BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return keepOptions(state, connectProfile(state, level, pos));
    }

    private BlockState keepOptions(BlockState state, BlockState next) {
        if (state.hasProperty(WALL_SOURCE)) next = next.setValue(WALL_SOURCE, state.getValue(WALL_SOURCE));
        return state.hasProperty(REFLECTED) ? next.setValue(REFLECTED, reflected(state)) : next;
    }

    private BlockState connectProfile(BlockState state, BlockGetter level, BlockPos pos) {
        if ((spec.mount().equals("utility_top") || spec.mount().equals("utility_shaft")) && hasForm("transformer")) {
            return state(transformerBelow(level, pos, state.getValue(FACING)) ? "transformer" : "base", state.getValue(FACING));
        }
        if (UtilityStay.handles(id)) return UtilityStay.connect(this, state, level, pos);
        if (isWBeam()) return connectWBeam(state, level, pos);
        if (stackableGate) {
            if (form(state).startsWith("upper_")) return state;
            var front = state.getValue(FACING);
            boolean tall = gateHalf(level.getBlockState(pos.above()), front, true);
            return state((tall ? "lower_" : "") + (gateOpen(state) ? "open" : "closed"), front);
        }
        var rule = spec.connection();
        if (rule == null) return state;
        Direction facing = state.getValue(FACING);
        if (isFascia()) {
            int left = fasciaLength(level, pos, facing, facing.getClockWise());
            int right = fasciaLength(level, pos, facing, facing.getCounterClockWise());
            int width = spec.connection().variations();
            int size = left + right + 1;
            var style = size <= width ? "run_" + size + "_" + left
                    : left < width ? "wide_" + left : right > 0 ? "wide_fill" : "wide_end";
            return state(style, facing);
        }
        if (ExteriorAccess.handles(id)) return ExteriorAccess.connect(this, state, level, pos, rule);
        if (connectsGardenWall()) {
            int mask = yardMask(level, pos, facing, rule.type().equals("yard_pier"));
            if (level instanceof LevelReader reader) {
                int previous = rule.models().indexOf(form(state));
                if (previous >= 0) {
                    for (int i = 0; i < HORIZONTAL.length; i++) {
                        Direction side = UrbanParts.rotate(HORIZONTAL[i], UrbanParts.turns(facing));
                        if (!reader.hasChunkAt(pos.relative(side))) mask |= previous & (1 << i);
                    }
                }
            }
            return state(rule.models().get(mask), facing);
        }
        if (connectsTallWindow()) {
            int mask = 0;
            for (int bit = 0; bit < ACROSS.length; bit++) {
                Direction side = bit == 0 ? facing.getClockWise() : facing.getCounterClockWise();
                if (tallWindowEdge(state, level.getBlockState(pos.relative(side)))) mask |= 1 << bit;
            }
            return memberAt(state(rule.models().get(mask), facing), member(state).index());
        }
        if (member(state).form().cells().size() > 1) return state;
        if (isUtilityWire()) {
            int east = wireEnd(level.getBlockState(pos.relative(facing.getClockWise())), facing);
            int west = wireEnd(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
            return state(rule.models().get(east + 3 * west), facing);
        }
        if (rule.type().equals("signal_arm")) {
            int east = signalArmEnd(level.getBlockState(pos.relative(facing.getClockWise())), facing);
            int west = signalArmEnd(level.getBlockState(pos.relative(facing.getCounterClockWise())), facing);
            BlockState below = level.getBlockState(pos.below());
            boolean hanging = below.getBlock() instanceof StreetBlock head && head.spec.mount().equals("signal_head")
                    && below.getValue(FACING).getAxis() == facing.getAxis();
            return state(rule.models().get(east + 3 * west + (hanging ? 9 : 0)), facing);
        }
        int turns = UrbanParts.turns(facing);
        var type = rule.type();
        var sides = switch (type) {
            case "vertical", "signal_mast" -> VERTICAL;
            case "scaffold" -> SCAFFOLD;
            case "line" -> ACROSS;
            case "sheet" -> IN_PLANE;
            default -> HORIZONTAL;
        };
        int mask = 0;
        for (int i = 0; i < sides.length; i++) {
            var side = UrbanParts.rotate(sides[i], sides[i].getAxis().isHorizontal() ? turns : 0);
            var neighbor = level.getBlockState(pos.relative(side));
            if (type.equals("scaffold") && i == 4) {
                if (neighbor.getBlock() instanceof StreetBlock deck && deck.spec.mount().equals("scaffold_deck")
                        && neighbor.getValue(FACING).getAxis() == facing.getAxis()) mask |= 16;
                continue;
            }
            if ((rule.group().equals("fuel_island") && hasFuelIslandEdge(neighbor, side.getOpposite()))
                    || isGlazingEdge(neighbor, rule.group(), facing, side)
                    || id.equals("utility_wire_branch_branch") && isFitting(neighbor, "utility_wire_block_1")
                            && neighbor.getValue(FACING).getAxis() != side.getAxis()) {
                mask |= 1 << i;
                continue;
            }
            if (!isFitting(neighbor, rule.group())) continue;
            if (type.equals("mask") || type.equals("vertical") || type.equals("signal_mast")) {
                mask |= 1 << i;
            } else {
                if (neighbor.getValue(FACING) == facing || type.equals("scaffold") && side.getAxis().isVertical()
                        && neighbor.getValue(FACING) == facing.getOpposite()) mask |= 1 << i;
            }
        }
        if (type.equals("signal_mast")) {
            for (Direction side : HORIZONTAL) {
                if (signalArmAlong(level.getBlockState(pos.relative(side)), side.getCounterClockWise())) {
                    mask |= 4;
                    break;
                }
            }
        }
        int variants = Math.max(1, rule.variations());
        int variation = variants == 1 ? 0 : Math.floorMod(net.minecraft.util.Mth.getSeed(pos), variants);
        return state(rule.models().get(mask * variants + variation), facing);
    }

    public boolean connectsTallWindow() {
        return spec.connection() != null && spec.connection().type().equals("tall_window");
    }

    public boolean longFasciaCover() { return spec.mount().equals("fuel_trim"); }

    public boolean modularCanopy() {
        return spec.connection() != null && spec.connection().group().equals("fuel_canopy");
    }

    public int fasciaCoverSeams(BlockGetter level, BlockPos pos, BlockState state) {
        int joined = 0;
        boolean upper = form(state).equals("fascia_only");
        if (!upper) return 0;
        var front = state.getValue(FACING);
        for (var side : new Direction[]{front.getClockWise(), front.getCounterClockWise()}) {
            var near = pos.relative(side);
            if (level instanceof LevelReader reader && !reader.hasChunkAt(near)) continue;
            var other = level.getBlockState(near);
            if (other.is(this) && other.getValue(FACING) == front) joined |= 1 << side.get2DDataValue();
        }
        return joined;
    }

    private static boolean isSignalPole(BlockState state) {
        return isFitting(state, "signal_pole") || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("road_signal_pole");
    }

    private static boolean signalArmAlong(BlockState state, Direction facing) {
        return isFitting(state, "signal_arm") && state.getValue(FACING).getAxis() == facing.getAxis();
    }

    private static boolean modularGantryBeam(BlockState state) {
        return state.getBlock() instanceof StreetBlock block
                && (block.id.equals("junction_gantry_crossbar") || block.id.equals("junction_gantry_head"));
    }

    private static boolean gantryPointsTo(BlockState state, Direction end) {
        return modularGantryBeam(state) && state.getValue(FACING).getAxis() != end.getAxis()
                && (((StreetBlock) state.getBlock()).id.equals("junction_gantry_crossbar")
                        || state.getValue(FACING).getClockWise() == end);
    }

    private static boolean isGantryBeam(BlockState state, Direction facing) {
        if (modularGantryBeam(state)) return state.getValue(FACING).getAxis() == facing.getAxis();
        return state.getBlock() instanceof StreetBlock gantry && gantry.id.equals("junction_overhead_gantry_block")
                && gantry.member(state).cell().at()[1] == 5 && state.getValue(FACING).getAxis() == facing.getAxis();
    }

    private static int signalArmEnd(BlockState neighbor, Direction facing) {
        if (isSignalPole(neighbor)) return 2;
        return signalArmAlong(neighbor, facing) ? 1 : 0;
    }

    private boolean tallWindowEdge(BlockState state, BlockState neighbor) {
        return isFitting(neighbor, spec.connection().group())
                && neighbor.getValue(FACING) == state.getValue(FACING)
                && ((StreetBlock) neighbor.getBlock()).member(neighbor).index() == member(state).index();
    }

    private static boolean isGlazingEdge(BlockState neighbor, String group, Direction facing, Direction side) {
        if (!(neighbor.getBlock() instanceof StreetBlock block)) return false;
        String mount = block.spec.mount();
        Direction primary = neighbor.getValue(FACING);
        if (group.equals("curtain_glazing") && mount.equals("curtain_awning")) {
            return primary == facing && block.form(neighbor).equals("closed");
        }
        if ((group.equals("curtain_glazing") && mount.equals("curtain_corner"))
                || (group.equals("ribbon_glazing") && mount.equals("ribbon_corner"))) {
            return facing == primary && side == primary.getCounterClockWise()
                    || facing == primary.getClockWise() && side == primary;
        }
        return false;
    }

    @Override
    protected BlockState shapeKey(BlockState state) {
        return geometryKey(state, sharedOutlines);
    }

    private BlockState geometryKey(BlockState state, int[] indices) {
        if (hasDynamicShape() || spec.outline() != null) return state;
        // The lamp, its power source and the wall texture only change appearance.
        // Keep block identity, facing and reflection in both bounded per-block caches.
        if (signalLamp != null) state = state.setValue(signalLamp, StreetSignal.Lamp.RED)
                .setValue(RoadSignalBlock.WIRED, false);
        if (spec.wallSkin() != null) state = state.setValue(WALL_SOURCE, WallSource.AUTO);
        return indices == null ? state : state.setValue(part, indices[state.getValue(part)]);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        var facing = state.getValue(FACING);
        if (spec.outline() != null) {
            var pieces = new java.util.ArrayList<OrientedOutline.Piece>();
            for (var strip : spec.outline()) {
                pieces.add(new OrientedOutline.Piece(strip, Direction.Axis.Z, -strip[6], strip[7], strip[8], strip[9]));
            }
            return new OrientedOutline(Shape.unclipped(member(state).cell().boxes(), facing), pieces, facing);
        }
        if (spec.full()) return Shapes.block();
        var cell = member(state).cell();
        if (!spec.ghost() && cell.collision() == null && !id.equals("commercial_shop_noren_block")) {
            return Shape.streetFallback(cell.boxes(), facing);
        }
        return Shape.unclipped(cell.boxes(), facing);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (spec.ghost() || id.equals("commercial_shop_noren_block")) return Shapes.empty();
        double[][] collision = member(state).cell().collision();
        if (collision == null) return super.getCollisionShape(state, level, pos, context);
        if (collision.length == 0) return Shapes.empty();
        BlockState shape = geometryKey(state, sharedCollisions);
        return collisionShapes.computeIfAbsent(shape, key -> reflectShape(key, Shape.streetCollision(collision, key.getValue(FACING))));
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, net.minecraft.world.entity.LivingEntity entity) {
        return id.equals("commercial_service_access_block") || id.startsWith("scaffold_ladder_")
                || id.startsWith("scaffold_walk_plank_hatch_") && form(state).equals("hatch_open");
    }

    @Override
    protected boolean canPrune(BlockState state) {
        var cell = member(state).cell();
        return id.startsWith("street_tree_") && cell.at()[1] > 0 && cell.collision() != null && cell.collision().length == 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                             Player player, InteractionHand hand, BlockHitResult hit) {
        if (cyclesSignal() && stack.is(net.minecraft.world.item.Items.REDSTONE) && player.mayBuild()) {
            if (level instanceof ServerLevel server) {
                var root = anchorPos(state, pos);
                if (!isComplete(level, state, root) || cells(state, root).stream().anyMatch(cell -> !level.mayInteract(player, cell))) {
                    return InteractionResult.FAIL;
                }
                boolean wired = !state.getValue(RoadSignalBlock.WIRED);
                var rootState = level.getBlockState(root).setValue(RoadSignalBlock.WIRED, wired);
                level.setBlock(root, rootState, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
                refreshSignal(server, root, rootState);
                RoadSignalBlock.modeMessage(player, wired);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        if ((wallSkin() != null && stack.getItem() instanceof BlockItem) || (stackableGate && stack.is(asItem())
                && hit.getDirection() == Direction.UP)) {
            return InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.hasProperty(WALL_SOURCE) && player.isShiftKeyDown() && player.mayBuild()
                && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            if (!level.isClientSide() && level.mayInteract(player, pos)) {
                var next = state.cycle(WALL_SOURCE);
                level.setBlock(pos, next, UPDATE_CLIENTS);
                player.sendOverlayMessage(Component.translatable("message.samidare.wall_source."
                        + next.getValue(WALL_SOURCE).getSerializedName()));
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        var interaction = spec.interaction();
        if (interaction == null || !player.mayBuild()) return InteractionResult.PASS;
        boolean sneaking = player.isShiftKeyDown();
        if (sneaking && (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty())) return InteractionResult.PASS;
        if (stackableGate) return sneaking ? InteractionResult.PASS : useStackableGate(state, level, pos, player);
        String target = interaction.get((sneaking ? "sneak/" : "") + form(state));
        if (target == null) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            var next = keepOptions(state, state(target, state.getValue(FACING)));
            var anchor = anchorPos(state, pos);
            var cells = cells(state, anchor);
            if (!Objects.equals(cells(next, anchor), cells) || !isComplete(level, state, anchor)) return InteractionResult.FAIL;
            for (int i = 0; i < cells.size(); i++) {
                var replacement = memberAt(next, i);
                if (!spec.ghost() && !level.isUnobstructed(replacement, cells.get(i), CollisionContext.empty())) return InteractionResult.FAIL;
            }
            for (int i = 0; i < cells.size(); i++) level.setBlock(cells.get(i), memberAt(next, i), UPDATE_ALL);
            if (spec.mount().equals("yard_gate") || id.endsWith("_entry") || id.equals("commercial_chamfer_door")) {
                playDoor(level, pos, target.equals("open"), id.equals("apartment_cedar_entry") || id.equals("retail_wood_entry"));
            } else {
                var sound = next.getSoundType(level, pos, player);
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, .6f, 1.1f);
            }
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private boolean gateHalf(BlockState state, Direction front, boolean upper) {
        return state.is(this) && state.getValue(FACING) == front && form(state).startsWith("upper_") == upper;
    }

    private boolean gateOpen(BlockState state) {
        return form(state).endsWith("open");
    }

    private InteractionResult useStackableGate(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide()) {
            var front = state.getValue(FACING);
            var lower = form(state).startsWith("upper_") ? pos.below() : pos;
            var upper = lower.above();
            var base = level.getBlockState(lower);
            if (!gateHalf(base, front, false) || !level.mayInteract(player, lower)) return InteractionResult.FAIL;
            boolean tall = gateHalf(level.getBlockState(upper), front, true);
            if (tall && !level.mayInteract(player, upper)) return InteractionResult.FAIL;
            boolean open = !gateOpen(base);
            var shape = open ? "open" : "closed";
            var nextLower = state((tall ? "lower_" : "") + shape, front);
            var nextUpper = tall ? state("upper_" + shape, front) : null;
            if (!level.isUnobstructed(nextLower, lower, CollisionContext.empty())
                    || tall && !level.isUnobstructed(nextUpper, upper, CollisionContext.empty())) return InteractionResult.FAIL;
            level.setBlock(lower, nextLower, UPDATE_ALL);
            if (tall) level.setBlock(upper, nextUpper, UPDATE_ALL);
            playDoor(level, lower, open, false);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private static void playDoor(Level level, BlockPos pos, boolean open, boolean wood) {
        level.playSound(null, pos, wood ? (open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE)
                : (open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE), SoundSource.BLOCKS, .65f, 1);
    }
}
