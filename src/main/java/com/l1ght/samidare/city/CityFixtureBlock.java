package com.l1ght.samidare.city;

import com.l1ght.samidare.tabletop.Tabletop;
import com.l1ght.samidare.tabletop.SurfaceStore;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.tabletop.SurfaceActions;

import com.l1ght.samidare.block.BasinWater;
import com.l1ght.samidare.block.EdgeLineBlock;
import com.l1ght.samidare.block.EdgePlacement;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CityFixtureBlock extends MultiBlock implements EntityBlock, BasinWater.Fixture {
    private static final BooleanProperty CEILING = BooleanProperty.create("hanging");
    static final BooleanProperty POWERED = BooleanProperty.create("powered");
    private static final String EDITED_SUFFIX = "_edited";
    private final CityFixtures.Spec spec;
    private final CityFixtures.Layout layout;
    private final Footprint footprint;
    private final Footprint legacyFootprint;
    private final List<String> playablePoses;
    private final IntegerProperty partProperty;
    private final IntegerProperty poseProperty;
    private final Map<ShapeKey, VoxelShape> shapes = new ConcurrentHashMap<>();
    private record ShapeKey(int geometry, Direction rotation, int details) {}
    private record Footprint(CityFixtures.Layout grid, List<Integer> parts) {
        static Footprint of(CityFixtures.Layout grid, List<Integer> parts) {
            return new Footprint(grid, parts == null
                    ? IntStream.range(0, grid.cells()).boxed().toList() : List.copyOf(parts));
        }

        int root() { return parts.getFirst(); }

        BlockPos offset(int part, Direction front) {
            return grid.offset(part, front).subtract(grid.offset(root(), front));
        }
    }
    public record Visual(String pose, Direction facing, int details) {}

    public CityFixtureBlock(Properties properties, CityFixtures.Spec spec) {
        this(properties, spec, property("part", spec.legacyCells() + spec.cells()), property("pose", spec.sequence().size()));
    }

    private CityFixtureBlock(Properties properties, CityFixtures.Spec spec, IntegerProperty part, IntegerProperty pose) {
        super(withLight(properties.dynamicShape(), spec, part, pose),
                1, 1, properties(spec, part, pose));
        this.spec = spec;
        this.layout = spec.layout();
        this.footprint = Footprint.of(layout, spec.placement_parts());
        this.legacyFootprint = spec.legacy_layout() == null ? null
                : Footprint.of(spec.legacy_layout(), spec.legacy_placement_parts());
        this.playablePoses = spec.editable() ? spec.sequence().stream().filter(p -> !p.endsWith(EDITED_SUFFIX)).toList()
                : spec.sequence();
        this.partProperty = part;
        this.poseProperty = pose;
        BlockState initial = defaultBlockState();
        if (part != null) initial = initial.setValue(part, spec.legacyCells() + footprint.root());
        if (initial.hasProperty(CEILING)) initial = initial.setValue(CEILING, false);
        if (initial.hasProperty(POWERED)) initial = initial.setValue(POWERED, false);
        if (initial.hasProperty(BlockStateProperties.OCCUPIED)) initial = initial.setValue(BlockStateProperties.OCCUPIED, false);
        registerDefaultState(initial);
    }

    private static IntegerProperty property(String name, int size) {
        return size > 1 ? IntegerProperty.create(name, 0, size - 1) : null;
    }

    private static Property<?>[] properties(CityFixtures.Spec spec, IntegerProperty part, IntegerProperty pose) {
        var list = new ArrayList<Property<?>>();
        if (part != null) list.add(part);
        if (pose != null) list.add(pose);
        if (spec.mount().equals("wall_ceiling")) list.add(CEILING);
        if (spec.id().equals("station_platform_gate")) list.add(POWERED);
        if (spec.id().equals("hospital_nursing_bed")) list.add(BlockStateProperties.OCCUPIED);
        return list.toArray(Property<?>[]::new);
    }

    @Override
    protected MapCodec<CityFixtureBlock> codec() {
        return simpleCodec(properties -> new CityFixtureBlock(properties, spec));
    }

    public CityFixtures.Spec spec() {
        return spec;
    }

    private int storedPart(BlockState state) {
        return partProperty == null ? 0 : state.getValue(partProperty);
    }

    private boolean legacy(BlockState state) {
        return storedPart(state) < spec.legacyCells();
    }

    public CityFixtures.Layout layout(BlockState state) {
        return legacy(state) ? spec.legacy_layout() : layout;
    }

    private Footprint footprint(BlockState state) {
        return legacy(state) ? legacyFootprint : footprint;
    }

    public int part(BlockState state) {
        return storedPart(state) - (legacy(state) ? 0 : spec.legacyCells());
    }

    public boolean isVacantMember(BlockState state) {
        var placement = footprint(state);
        return placement.parts().size() < placement.grid().cells() && !placement.parts().contains(part(state));
    }

    public String pose(BlockState state) {
        String stored = spec.sequence().get(poseProperty == null ? 0 : state.getValue(poseProperty));
        // Preserve old state indices while treating the edited artwork as a view of the same pose.
        return spec.editable() && stored.endsWith(EDITED_SUFFIX)
                ? stored.substring(0, stored.length() - EDITED_SUFFIX.length()) : stored;
    }

    List<String> playablePoses() { return playablePoses; }

    public String modelPose(BlockState state) {
        return legacy(state) ? "legacy_" + pose(state) : pose(state);
    }

    public BlockState withPose(BlockState state, String pose) {
        int index = spec.sequence().indexOf(pose);
        if (index < 0) throw new IllegalArgumentException(spec.id() + ": " + pose);
        return poseProperty == null ? state : state.setValue(poseProperty, index);
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        return withPart(state, footprint(state).parts().get(index));
    }

    private BlockState withPart(BlockState state, int index) {
        // Saved part indices keep their coordinates. New layouts use a disjoint range.
        int start = legacy(state) ? 0 : spec.legacyCells();
        return partProperty == null ? state : state.setValue(partProperty, start + index);
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        return pos.subtract(footprint(state).offset(part(state), state.getValue(FACING)));
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        return positions(footprint, facing, anchor);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        return positions(footprint(state), state.getValue(FACING), anchor);
    }

    private static List<BlockPos> positions(Footprint footprint, Direction facing, BlockPos anchor) {
        var out = new ArrayList<BlockPos>(footprint.parts().size());
        for (int part : footprint.parts()) out.add(anchor.offset(footprint.offset(part, facing)));
        return out;
    }

    @Override
    public boolean memberMatches(BlockState state, BlockState group, BlockPos pos, BlockPos anchor) {
        return state.is(this) && !isVacantMember(state) && legacy(state) == legacy(group)
                && super.memberMatches(state, group, pos, anchor);
    }

    @Override
    public boolean isComplete(Level level, BlockState state, BlockPos anchor) {
        var placement = footprint(state);
        for (int index : placement.parts()) {
            BlockPos p = anchor.offset(placement.offset(index, state.getValue(FACING)));
            if (!level.hasChunkAt(p)) return false;
            BlockState member = level.getBlockState(p);
            if (!memberMatches(member, state, p, anchor) || part(member) != index) return false;
        }
        return true;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        var result = super.mirror(state, mirror);
        int index = part(state);
        var layout = layout(state);
        return mirror == Mirror.NONE ? result : withPart(result, index + layout.width() - 1 - 2 * layout.x(index));
    }

    @Override
    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (spec.id().equals("station_platform_gate") && face.getAxis().isHorizontal()
                && !context.replacingClickedOnBlock()) {
            BlockPos end = context.getClickedPos();
            BlockState attachment = context.getLevel().getBlockState(end.relative(face.getOpposite()));
            if (EdgeLineBlock.platformWall(attachment) || attachment.is(this) && platformGateEnd(attachment, face)) {
                Direction front = attachment.getValue(FACING);
                if (face.getAxis() != front.getAxis()) {
                    // The leftmost gate cell is the saved anchor. At a left-hand
                    // join its other cell, not its anchor, touches the existing run.
                    BlockPos anchor = face == front.getCounterClockWise() ? end.relative(face, layout.width() - 1) : end;
                    var snapped = new GatePlacement(context, anchor, front);
                    return snapped.getClickedPos().equals(anchor) && snapped.canPlace() ? snapped : null;
                }
            }
        }
        if (face == Direction.DOWN && spec.mount().contains("ceiling")) {
            BlockPos anchor = context.getClickedPos().below(spec.height() - 1);
            var adjusted = BlockPlaceContext.at(context, anchor, Direction.DOWN);
            return adjusted.getClickedPos().equals(anchor) && adjusted.canPlace() ? adjusted : null;
        }
        if (spec.mount().equals("ceiling") || spec.mount().startsWith("wall") && !face.getAxis().isHorizontal()) return null;
        return context;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        Direction face = context.getClickedFace();
        if (state.hasProperty(CEILING)) state = state.setValue(CEILING, face == Direction.DOWN);
        if (wall(state)) state = state.setValue(FACING, EdgePlacement.mountedFront(context));
        if (context instanceof GatePlacement snapped) return state.setValue(FACING, snapped.front);
        if (spec.id().equals("station_platform_gate")) {
            BlockState initial = state;
            state = EdgePlacement.extend(context, initial, (neighbor, side) ->
                            side == neighbor.getValue(FACING).getClockWise()
                                    && (EdgeLineBlock.platformWall(neighbor) || neighbor.is(this) && platformGateEnd(neighbor, side)),
                    neighbor -> initial.setValue(FACING, neighbor.getValue(FACING)));
        }
        return state;
    }

    private static final class GatePlacement extends BlockPlaceContext {
        final Direction front;

        GatePlacement(BlockPlaceContext original, BlockPos anchor, Direction front) {
            super(original.getLevel(), original.getPlayer(), original.getHand(), original.getItemInHand(),
                    new BlockHitResult(Vec3.atBottomCenterOf(anchor), Direction.UP, anchor, false));
            this.front = front;
        }
    }

    private boolean ceiling(BlockState state) {
        return spec.mount().equals("ceiling") || state.hasProperty(CEILING) && state.getValue(CEILING);
    }

    private boolean wall(BlockState state) {
        return spec.mount().equals("wall") || spec.mount().equals("wall_ceiling") && !ceiling(state);
    }

    private Direction supportSide(BlockState state, int part) {
        var layout = layout(state);
        if (ceiling(state)) return layout.y(part) == layout.height() - 1 ? Direction.UP : null;
        if (wall(state)) return layout.z(part) == layout.depth() - 1 ? state.getValue(FACING).getOpposite() : null;
        return layout.y(part) == 0 ? Direction.DOWN : null;
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, BlockState state) {
        var placement = footprint(state);
        double top = -1;
        for (int index : placement.parts()) {
            Direction side = supportSide(state, index);
            if (side == null) continue;
            BlockPos support = anchor.offset(placement.offset(index, state.getValue(FACING))).relative(side);
            if (!level.hasChunkAt(support)) return false;
            BlockState base = level.getBlockState(support);
            if (side == Direction.DOWN && Tabletop.isDevice(state)) {
                double h = Tabletop.isTable(base) ? SurfaceDevices.height(state,base) : 16;
                if (h < 0 || top >= 0 && top != h || !SurfaceActions.clearOfProps(level,support,withPart(state,index))) return false;
                top = h;
                if (Tabletop.isTable(base)) continue;
            }
            if (!base.isFaceSturdy(level, support, side.getOpposite(), SupportType.CENTER)) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (isVacantMember(state)) return state;
        if (side == Direction.DOWN && SurfaceDevices.height(state,neighbor) > 0) return state;
        return side == supportSide(state, part(state)) &&
                !neighbor.isFaceSturdy(level, neighborPos, side.getOpposite(), SupportType.CENTER)
                ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return isVacantMember(state) || super.canBeReplaced(state, context);
    }

    @Override
    public void samidare$removed(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        // Removing a placeholder from an old save must not take the real goal with it.
        if (!isVacantMember(state)) super.samidare$removed(state, level, pos, replacement, moved);
    }

    public CityFixtureEntity data(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(anchorPos(state, pos)) instanceof CityFixtureEntity data ? data : null;
    }

    public boolean platformGateEnd(BlockState state, Direction towardWall) {
        if (!spec.id().equals("station_platform_gate")) return false;
        Direction front = state.getValue(FACING);
        return towardWall == (part(state) == 0 ? front.getCounterClockWise() : front.getClockWise());
    }

    public Visual appearance(BlockGetter level, BlockPos pos, BlockState state) {
        var front = state.getValue(FACING);
        String pose = modelPose(state);
        return switch (spec.id()) {
            case "park_sandbox" -> new Visual("sand_surface", Direction.NORTH, CityConnections.sandbox(this, level, pos));
            case "station_waiting_seat" -> new Visual(CityConnections.waitingSeat(this, level, pos, state), front, 0);
            case "laundry_folding_table" -> new Visual(CityConnections.ends(this, level, pos, state), front, 0);
            case "station_platform_gate" -> new Visual(CityConnections.gate(this, level, pos, state, pose.equals("open")), front, 0);
            case "clinic_privacy_curtain" -> CityConnections.curtain(this, level, pos, state, pose.equals("open"));
            default -> {
                if (spec.mount().equals("wall_ceiling") && ceiling(state)) pose = "hanging_" + pose;
                if (spec.editable()) {
                    CityFixtureEntity data = data(level, pos, state);
                    String edited = pose + EDITED_SUFFIX;
                    if (data != null && data.hasCustomText() && spec.pose_shapes().containsKey(edited)) pose = edited;
                }
                yield new Visual(pose, front, 0);
            }
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Visual model = appearance(level, pos, state);
        VoxelShape fixed = shape(part(state), model);
        if (!spec.id().equals("clinic_privacy_curtain")) return SurfaceDevices.move(state,level,pos,fixed);
        String pose = model.pose();
        int y = layout(state).y(part(state));
        boolean gathered = pose.startsWith("open");
        double x0 = !gathered ? .5 : pose.endsWith("joined_left") || pose.endsWith("corner_right") ? 11.8 : .6;
        double x1 = !gathered ? 15.5 : x0 + 3.5;
        double[][] cloth = pose.contains("corner") && !gathered
                ? new double[][]{Shape.b(pose.endsWith("left") ? 0 : 8, 3.66, 7.1,
                        pose.endsWith("left") ? 8 : 16, 30, 8.9), Shape.b(7.1, 3.66, 0, 8.9, 30, 8)}
                : new double[][]{Shape.b(x0, 3.66, 7.1, x1, 30, 8.9)};
        return Shapes.or(fixed, Shape.clipped(cloth, model.facing(), 0, y * 16, 0));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var base = shape(part(state), appearance(level, pos, state));
        if (level == net.minecraft.world.level.EmptyBlockGetter.INSTANCE) return base;
        return Tabletop.isTable(state) ? SurfaceStore.collision(state,level,pos,base) : SurfaceDevices.move(state,level,pos,base);
    }

    private VoxelShape shape(int part, Visual model) {
        int geometry = spec.id().equals("park_sandbox") ? -1 : spec.pose_shapes().get(model.pose())[part];
        return shapes.computeIfAbsent(new ShapeKey(geometry, model.facing(), model.details()), key -> {
            if (spec.id().equals("park_sandbox")) {
                VoxelShape result = Shape.unclipped(spec.boxes("sand_surface", 0), Direction.NORTH);
                int mask = model.details();
                for (int i = 0; i < 4; i++) {
                    int neighbor = (i + 3) % 4;
                    Direction direction = CityConnections.SIDES[i];
                    if ((mask & 1 << i) != 0) result = Shapes.or(result, Shape.unclipped(spec.boxes("wood_edge", 0), direction));
                    String corner = (mask & (1 << i | 1 << neighbor)) != 0 ? "wood_corner"
                            : (mask & 1 << (neighbor + 4)) != 0 ? "inside_corner" : null;
                    if (corner != null) result = Shapes.or(result, Shape.unclipped(spec.boxes(corner, 0), direction));
                }
                return result.optimize();
            }
            return collisionGeometry(spec.shapes()[key.geometry], key.rotation);
        });
    }

    private static VoxelShape collisionGeometry(double[][] boxes, Direction rotation) {
        VoxelShape result = Shapes.empty();
        int turns = Shape.rotY(rotation) / 90;
        for (double[] b : boxes) {
            double x0 = b[0], x1 = b[3], z0 = b[2], z1 = b[5];
            for (int i = 0; i < turns; i++) {
                double low = x0, high = x1;
                x0 = 16-z1;
                x1 = 16-z0;
                z0 = low;
                z1 = high;
            }
            result = Shapes.joinUnoptimized(result, Block.box(x0,b[1],z0,x1,b[4],z1), BooleanOp.OR);
        }
        return result;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem && hit.getDirection() == Direction.UP && !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return CityFixtureUses.use(this, state, level, pos, player, hit);
    }

    @Override
    public boolean isBed(BlockState state, BlockGetter level, BlockPos pos, LivingEntity entity) {
        return spec.id().equals("hospital_nursing_bed") && part(state) == 1;
    }

    @Override
    public Direction getBedDirection(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(FACING).getOpposite();
    }

    void writePose(ServerLevel level, BlockPos anchor, BlockState state, String pose) {
        for (BlockPos p : cells(state, anchor)) {
            BlockState old = level.getBlockState(p);
            if (memberMatches(old, state, p, anchor)) level.setBlock(p, withPose(old, pose), Block.UPDATE_CLIENTS);
        }
        if (isSignalSource(state)) level.updateNeighborsAt(anchor, this);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (part(state) != footprint(state).root()) return;
        if (spec.id().equals("station_platform_gate") && CityFixtureUses.gateAlreadyUpdated(level, pos)) return;
        if (!isComplete(level, state, pos)) {
            if (cells(state, pos).stream().anyMatch(p -> !level.hasChunkAt(p))) level.scheduleTick(pos, this, 20);
            return;
        }
        CityFixtureUses.tick(this, state, level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()
                && spec.id().equals("station_platform_gate")) level.scheduleTick(anchorPos(state, pos), this, 1);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, net.minecraft.world.level.redstone.Orientation orientation, boolean moving) {
        if (!level.isClientSide() && spec.id().equals("station_platform_gate")) level.scheduleTick(anchorPos(state, pos), this, 1);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return spec.id().equals("station_ic_reader") || spec.id().equals("hospital_nurse_call");
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return isSignalSource(state) && (pose(state).equals("accepted") || pose(state).equals("calling")) ? 15 : 0;
    }

    // State emission is computed before super() returns. Read only the constructor inputs here.
    private static Properties withLight(Properties properties, CityFixtures.Spec spec,
                                        IntegerProperty part, IntegerProperty pose) {
        if (spec.id().equals("yakitori_charcoal_grill")) {
            int embers = spec.sequence().indexOf("embers");
            return properties.lightLevel(s -> s.getValue(pose) == embers ? 8 : 0);
        }
        if (spec.id().equals("purikura_booth")) {
            var grid = spec.layout();
            int oldSize = spec.legacyCells();
            return properties.lightLevel(s -> {
                int cell = s.getValue(part);
                int row = cell < oldSize ? spec.legacy_layout().y(cell) : grid.y(cell - oldSize);
                return row == 1 && spec.sequence().get(s.getValue(pose)).endsWith("lit") ? 10 : 0;
            });
        }
        return properties;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        if (spec != null && pose(state).equals("flowing")) {
            if (spec.id().equals("public_drinking_fountain")) return BasinWater.state(BasinWater.Basin.CITY_FOUNTAIN, state.getValue(FACING));
            if (spec.id().equals("school_lab_bench") && layout(state).x(part(state)) == 1) {
                return BasinWater.state(BasinWater.Basin.CITY_LAB_SINK, state.getValue(FACING));
            }
        }
        return super.getFluidState(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        if (spec == null) return super.propagatesSkylightDown(state);
        // The lighting worker can reach a fixture while adjacent chunks are still loading.
        // Its opacity depends on the fixed fixture body, which can be read directly from the state.
        String pose = modelPose(state);
        if (spec.mount().equals("wall_ceiling") && ceiling(state)) pose = "hanging_" + pose;
        var body = shape(part(state), new Visual(pose, state.getValue(FACING), 0));
        boolean basin = spec.id().equals("school_lab_bench");
        return !Block.isShapeFullBlock(body) && (basin || state.getFluidState().isEmpty());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return spec.needsEntity() && part(state) == footprint(state).root() ? new CityFixtureEntity(pos, state) : null;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        Vec3 p = CityFixtures.local(entity.position(), anchorPos(state, pos), state.getValue(FACING));
        return switch (spec.id()) {
            case "park_slide" -> legacy(state)
                    ? p.z >= 40 && p.z <= 49 && p.x >= 2 && p.x <= 14 && p.y <= 20
                    : p.z >= 65 && p.z < 80 && p.x >= 5 && p.x <= 27 && p.y <= 30.7;
            case "park_climbing_bridge" -> legacy(state)
                    ? p.z > 1 && p.z < 15 && p.y < 22 && p.x > 0 && p.x < 48
                    : p.z > 5 && p.z < 27 && p.y < 39 && (p.x > 0 && p.x < 12 || p.x > 68 && p.x < 80);
            default -> false;
        };
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (spec.id().equals("park_slide") && entity instanceof Player player && !player.isShiftKeyDown()) {
            Direction facing = state.getValue(FACING);
            Vec3 p = CityFixtures.local(entity.position(), anchorPos(state, pos), facing);
            boolean onChute = legacy(state)
                    ? p.x > 3 && p.x < 13 && p.z > 3 && p.z < 34 && p.y < 21
                    : p.x > 6 && p.x < 26 && p.z > 3 && p.z < 57 && p.y < 32;
            if (onChute) {
                var motion = entity.getDeltaMovement();
                double along = motion.x * facing.getStepX() + motion.z * facing.getStepZ();
                if (along < .21) entity.setDeltaMovement(motion.add(facing.getStepX() * .065, 0, facing.getStepZ() * .065));
            }
        }
        super.stepOn(level, pos, state, entity);
    }
}
