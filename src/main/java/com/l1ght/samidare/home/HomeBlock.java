package com.l1ght.samidare.home;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED;

import com.l1ght.samidare.block.EdgePlacement;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.block.Props;
import com.l1ght.samidare.tabletop.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;

import java.util.*;

/**
 * A packed index identifies only legal (pose, cell) pairs. In particular, the compact bathroom has
 * no unused third row and a folded futon never reserves its foot space.
 */
public class HomeBlock extends MultiBlock {
    final HomeCatalog.Spec spec;
    final DistrictCatalog.Entry district;
    public final String id;
    private final IntegerProperty piece;
    private final int[] mode, part, start, canonical;
    private final Map<String, Integer> keys = new HashMap<>();
    private final BlockPos[][] delta;
    private final boolean multiple;
    private static final Set<String> CONNECTED =
            Set.of(
                    "entry_wall_mirror",
                    "open_kitchen_shelves",
                    "under_cabinet_light",
                    "media_console",
                    "media_wall",
                    "modular_cubby_shelf",
                    "headboard");

    static boolean floor(String id) {
        return id.equals("carpet_tile")
                || id.equals("bath_wash_floor")
                || id.equals("washer_drain_pan");
    }

    private static boolean bed(String id) {
        return id.equals("folding_futon") || id.equals("bunk_bed");
    }

    private static Property<?>[] properties(HomeCatalog.Spec spec, IntegerProperty piece) {
        if (piece == null) return new Property<?>[0];
        if ("district_transom".equals(spec.id())) return new Property<?>[] {piece, Props.HANG};
        if (Escalator.RUN.equals(spec.id())) return new Property<?>[] {piece, Escalator.TRAVEL};
        if (bed(spec.id())) return new Property<?>[] {piece, OCCUPIED};
        if (HomePower.tracksSignal(spec.id()))
            return new Property<?>[] {piece, BlockStateProperties.POWERED};
        return new Property<?>[] {piece};
    }

    HomeBlock(Properties p, HomeCatalog.Spec spec) {
        this(p, spec, pieceProperty(spec));
    }

    private static IntegerProperty pieceProperty(HomeCatalog.Spec spec) {
        int n = Arrays.stream(spec.modes()).mapToInt(m -> m.cells().length).sum();
        return n == 1 ? null : IntegerProperty.create("piece", 0, n - 1);
    }

    private HomeBlock(Properties p, HomeCatalog.Spec spec, IntegerProperty piece) {
        super(lighting(p, spec, piece), 1, 1, properties(spec, piece));
        this.piece = piece;
        this.spec = spec;
        id = spec.id();
        district = DistrictCatalog.ALL.get(id);
        int length = piece == null ? 1 : piece.getPossibleValues().size();
        start = new int[spec.modes().length];
        part = new int[length];
        mode = new int[length];
        canonical = new int[spec.shapes().length];
        Arrays.fill(canonical, -1);
        delta = new BlockPos[4][length];
        int k = 0;
        for (int j = 0; j < start.length; j++) {
            var m = spec.modes()[j];
            start[j] = k;
            if (keys.put(m.key(), j) != null)
                throw new IllegalArgumentException(id + ":" + m.key());
            for (int i = 0; i < m.cells().length; i++, k++) {
                var c = m.cells()[i];
                mode[k] = j;
                part[k] = i;
                if (canonical[c[3]] < 0) canonical[c[3]] = k;
                for (Direction f : Direction.Plane.HORIZONTAL)
                    delta[f.get2DDataValue()][k] =
                            BlockPos.ZERO
                                    .relative(f.getCounterClockWise(), c[0])
                                    .above(c[1])
                                    .relative(f, c[2]);
                if (i == 0 && !delta[0][k].equals(BlockPos.ZERO))
                    throw new IllegalArgumentException("Missing anchor: " + id);
            }
        }
        multiple = length > start.length;
        var state = atPiece(defaultBlockState(), 0);
        if (id.equals("district_transom")) state = state.setValue(Props.HANG, Props.Hang.CENTER);
        if (Escalator.RUN.equals(id)) state = state.setValue(Escalator.TRAVEL, Escalator.Travel.STOPPED);
        if (bed(id)) state = state.setValue(OCCUPIED, false);
        if (state.hasProperty(BlockStateProperties.POWERED))
            state = state.setValue(BlockStateProperties.POWERED, false);
        registerDefaultState(with(state, HomeActions.initial(id)));
    }

    // A static single-cell object needs only FACING. Keep all older index assignments intact.
    private int pieceIndex(BlockState s) {
        return piece == null ? 0 : s.getValue(piece);
    }

    private BlockState atPiece(BlockState s, int i) {
        return piece == null ? s : s.setValue(piece, i);
    }

    public double[] districtSurface(BlockState s) {
        if (district == null || district.surface() == null || cell(s)[1] != 0) return null;
        var top = district.surface().clone();
        if (district.action().equals("lift")) top[4] += 3 * mode(s);
        return top;
    }

    public double specDepth(BlockState s) {
        double max = 0;
        for (var box : spec.shapes()[cell(s)[3]]) max = Math.max(max, box[5]);
        return max + .01;
    }

    public boolean multiple() {
        return multiple;
    }

    public int mode(BlockState s) {
        return mode[pieceIndex(s)];
    }

    public int count() {
        return start.length;
    }

    public String key(BlockState s) {
        return spec.modes()[mode(s)].key();
    }

    public int[] cell(BlockState s) {
        return spec.modes()[mode(s)].cells()[colOf(s)];
    }

    int index(String key) {
        return Objects.requireNonNull(keys.get(key), id + ":" + key);
    }

    public BlockState with(BlockState s, int next) {
        return atPiece(s,
                start[next] + Math.min(colOf(s), spec.modes()[next].cells().length - 1));
    }

    public BlockState with(BlockState s, String name) {
        return with(s, index(name));
    }

    // Vanilla captures light while the Block superclass is constructing its states.
    // Don't read this.piece or any other uninitialised instance field from that callback.
    private static Properties lighting(Properties p, HomeCatalog.Spec spec, IntegerProperty piece) {
        if (piece == null) return p;
        var entry = DistrictCatalog.ALL.get(spec.id());
        if (entry != null && entry.light() == 0) return p;
        int[] light = new int[piece.getPossibleValues().size()];
        int index = 0;
        for (var m : spec.modes()) {
            for (int i = 0; i < m.cells().length; i++) {
                light[index] = entry == null ? HomePower.light(spec.id(), m.key(), i)
                        : index != 0 && i == 0 ? entry.light() : 0;
                index++;
            }
        }
        return p.lightLevel(s -> light[s.getValue(piece)]);
    }

    @Override
    public int colOf(BlockState s) {
        return part[pieceIndex(s)];
    }

    @Override
    public BlockState memberAt(BlockState s, int i) {
        return atPiece(s, start[mode(s)] + i);
    }

    @Override
    public BlockPos anchorPos(BlockState s, BlockPos pos) {
        return pos.subtract(delta[s.getValue(FACING).get2DDataValue()][pieceIndex(s)]);
    }

    @Override
    public List<BlockPos> cells(Direction front, BlockPos pos) {
        return cells(defaultBlockState().setValue(FACING, front), pos);
    }

    @Override
    public List<BlockPos> cells(BlockState s, BlockPos pos) {
        int m = mode(s), n = spec.modes()[m].cells().length;
        if (n == 1) return List.of(pos);
        var grid = delta[s.getValue(FACING).get2DDataValue()];
        var result = new ArrayList<BlockPos>(n);
        for (int i = 0; i < n; i++) result.add(pos.offset(grid[start[m] + i]));
        return result;
    }

    @Override
    public boolean memberMatches(BlockState s, BlockState group, BlockPos p, BlockPos anchor) {
        return super.memberMatches(s, group, p, anchor)
                && spec.modes()[mode(s)].cells().length == spec.modes()[mode(group)].cells().length;
    }

    @Override
    protected BlockState shapeKey(BlockState s) {
        var key = atPiece(defaultBlockState().setValue(FACING, s.getValue(FACING)), canonical[cell(s)[3]]);
        return id.equals("district_transom") ? key.setValue(Props.HANG, s.getValue(Props.HANG)) : key;
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        var facing = s.getValue(FACING);
        int shape = cell(s)[3];
        var bounds = spec.shapes()[shape];
        if (!id.equals("district_transom")) return Shape.unclipped(bounds, facing.getOpposite());
        if (shape == 2 || shape == 3) {
            // The original coarse box extended behind the hinge. Follow the outward tilt
            // instead, so the inward mounting never blocks the room behind the window.
            boolean left = shape == 2;
            int x0 = left ? 1 : 0, x1 = left ? 16 : 15;
            bounds = new double[][] {
                    {0, 0, 6, 16, 1, 9}, {0, 15, 6, 16, 16, 9},
                    {left ? 0 : 15, 1, 6, left ? 1 : 16, 15, 9},
                    {x0, 10, 7, x1, 15, 10}, {x0, 6, 9, x1, 10, 11.75},
                    {x0, 1.75, 10.5, x1, 6, 13.5}, {left ? 14 : 0, 2, 13, left ? 16 : 2, 3.75, 14.25}
            };
        }
        var depth = s.getValue(Props.HANG);
        double delta = depth == Props.Hang.OUTER ? 7.0 / 16 : depth == Props.Hang.WALL ? -6.0 / 16 : 0;
        return Shape.unclipped(bounds, facing.getOpposite())
                .move(facing.getStepX() * delta, 0, facing.getStepZ() * delta);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext ctx) {
        var base = super.getShape(s, l, p, ctx);
        if (!Joinery.shaped(id)) return base;
        return Joinery.outline(s, Joinery.layout(l, p, s), base);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState s, BlockGetter l, BlockPos p, CollisionContext ctx) {
        if (Escalator.part(id) && ctx instanceof EntityCollisionContext context
                && context.getEntity() instanceof Player) {
            var deck = Escalator.deck(this, s, l, p);
            if (deck != null) return deck;
        }
        if (id.equals("shower_curtain")) return Shapes.empty();
        if (id.equals("folding_room_divider") && cell(s)[1] == 1 && !key(s).endsWith("closed"))
            return Shape.unclipped(
                    new double[][] {spec.shapes()[cell(s)[3]][0]},
                    s.getValue(FACING).getOpposite());
        return super.getCollisionShape(s, l, p, ctx);
    }

    @Override
    protected BlockState mirror(BlockState s, Mirror mirror) {
        if (mirror == Mirror.NONE) return s;
        var next = s.setValue(FACING, mirror.mirror(s.getValue(FACING)));
        if (id.equals(ToolRail.ID)) return with(next, ToolRail.mirror(mode(s)));
        if (id.equals("district_reach_in") && mode(s) != 0) next = with(next, 3 - mode(s));
        var c = cell(s);
        String k = key(next);
        String flipped =
                k.contains("left") ? k.replace("left", "right") : k.replace("right", "left");
        if (keys.containsKey(flipped)) next = with(next, flipped);
        if (district != null || id.equals("bunk_bed") || id.equals("unit_bath")) {
            int[][] cells = spec.modes()[mode(next)].cells();
            for (int i = 0; i < cells.length; i++)
                if (cells[i][0] == (district == null ? 1 : district.maxX()) - c[0] && cells[i][1] == c[1] && cells[i][2] == c[2])
                    return memberAt(next, i);
        }
        return next;
    }

    public static Vec3 local(BlockState s, BlockPos p, Vec3 hit) {
        return SurfaceGeometry.unrotate(
                hit.subtract(Vec3.atLowerCornerOf(p)).scale(16), s.getValue(FACING).getOpposite());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f =
                spec.mount().equals("wall")
                        ? EdgePlacement.mountedFront(c)
                        : EdgePlacement.front(c);
        var level = c.getLevel();
        var pos = c.getClickedPos();
        var prev = pos.relative(c.getClickedFace().getOpposite());
        var other = level.hasChunkAt(prev) ? level.getBlockState(prev) : null;
        var s = defaultBlockState();
        if (other != null && other.is(this) && CONNECTED.contains(id)) {
            s = other;
            if (s.hasProperty(BlockStateProperties.POWERED))
                s = s.setValue(BlockStateProperties.POWERED, false);
        } else {
            if ((id.equals("stick_vacuum") || id.equals("bath_dryer") || id.equals("shampoo_caddy"))
                    && c.getClickedFace().getAxis().isHorizontal()) f = c.getClickedFace();
            if (id.equals("microwave_oven")
                    && other != null
                    && Tabletop.id(other).equals("microwave_hutch")) f = other.getValue(FACING);
            s = s.setValue(FACING, f);
            boolean alt = c.isSecondaryUseActive();
            s =
                    switch (id) {
                        case "unit_bath" ->
                                with(
                                        s,
                                        (alt ? "long_" : "compact_")
                                                + (local(s, pos, c.getClickLocation()).x > 8
                                                        ? "right"
                                                        : "left")
                                                + "_closed_empty");
                        case "drawer_chest" -> with(s, alt ? 4 : 0);
                        case "microwave_hutch" -> with(s, alt ? 1 : 0);
                        case "folding_futon" -> with(s, alt ? 1 : 0);
                        case "stick_vacuum" ->
                                with(
                                        s,
                                        (alt ? 2 : 0)
                                                + (c.getClickedFace().getAxis().isHorizontal()
                                                        ? 1
                                                        : 0));
                        case "bath_dryer" ->
                                with(s, c.getClickedFace().getAxis().isHorizontal() ? 5 : 2);
                        case "door_contact" ->
                                with(s, c.getClickedFace().getAxis().isHorizontal() ? 0 : 1);
                        case "shampoo_caddy" ->
                                with(
                                        s,
                                        level.hasChunkAt(pos.relative(f.getClockWise()))
                                                        && !level.isEmptyBlock(
                                                                pos.relative(f.getClockWise()))
                                                ? 2
                                                : 0);
                        default -> s;
                    };
        }
        return connected(s, level, pos);
    }

    private Boolean joins(BlockState s, net.minecraft.world.level.LevelReader level, BlockPos pos, Direction side) {
        var near = pos.relative(side);
        BlockState t;
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(near.getX() >> 4, near.getZ() >> 4);
            if (chunk == null) return null;
            t = chunk.getBlockState(near);
        } else {
            if (!level.hasChunkAt(near)) return null;
            t = level.getBlockState(near);
        }
        if (!t.is(this) || t.getValue(FACING) != s.getValue(FACING)) return false;
        String a = key(s), b = key(t);
        return a.regionMatches(0, b, 0, a.indexOf('_') + 1);
    }

    BlockState connected(BlockState s, net.minecraft.world.level.LevelReader l, BlockPos p) {
        if (!CONNECTED.contains(id)) return s;
        var f = s.getValue(FACING);
        String k = key(s);
        String prefix = k.substring(0, k.indexOf('_') + 1);
        if (id.equals("entry_wall_mirror")) {
            Boolean u = joins(s, l, p, Direction.UP), d = joins(s, l, p, Direction.DOWN);
            if (u == null || d == null) return s;
            return with(s, prefix + (u ? d ? "middle" : "lower" : d ? "upper" : "single"));
        }
        if (id.equals("under_cabinet_light") && k.startsWith("short")) return s;
        Boolean b = joins(s, l, p, f.getCounterClockWise());
        if (b == null) return s;
        if (id.equals("modular_cubby_shelf")) {
            Boolean up = joins(s, l, p, Direction.UP);
            if (up == null) return s;
            return with(
                    s,
                    prefix
                            + (k.contains("_back_") ? "back_" : "open_")
                            + (b ? up ? "corner" : "right" : up ? "above" : "single"));
        }
        Boolean a = joins(s, l, p, f.getClockWise());
        if (a == null) return s;
        String suffix =
                id.equals("under_cabinet_light")
                        ? k.endsWith("_on") ? "_on" : "_off"
                        : k.endsWith("_open") ? "_open" : "";
        return with(s, prefix + (a ? b ? "middle" : "right" : b ? "left" : "single") + suffix);
    }

    private boolean ground(BlockState s) {
        return spec.mount().equals("floor")
                && !floor(id)
                && !(id.equals("stick_vacuum") && key(s).endsWith("wall"));
    }

    private boolean supported(BlockState s, net.minecraft.world.level.LevelReader l, BlockPos p, BlockState below) {
        if (spec.device() && Tabletop.isTable(below)) return SurfaceDevices.height(s, below) >= 0;
        return below.isFaceSturdy(l, p, Direction.UP, SupportType.CENTER);
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, BlockState s) {
        if (!ground(s)) return true;
        for (var pos : cells(s, anchor)) {
            if (pos.getY() != anchor.getY()) continue;
            var below = pos.below();
            if (!level.hasChunkAt(below) || !supported(s, level, below, level.getBlockState(below)))
                return false;
            if (id.equals("bunk_bed")
                    && (!level.isEmptyBlock(pos.above(2))
                            || level.isOutsideBuildHeight(pos.above(2)))) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction d,
            BlockPos near, BlockState other, net.minecraft.util.RandomSource random) {
        if (d == Direction.DOWN
                && ground(s)
                && cell(s)[1] == 0
                && !supported(s, level, near, other)) return Blocks.AIR.defaultBlockState();
        if (CONNECTED.contains(id)
                && (id.equals("entry_wall_mirror")
                        ? d.getAxis().isVertical()
                        : d.getAxis() == s.getValue(FACING).getClockWise().getAxis()
                                || d == Direction.UP && id.equals("modular_cubby_shelf")))
            return connected(s, level, pos);
        if (id.equals("bath_wash_floor")
                && d == Direction.UP
                && level instanceof ServerLevel server) HomePower.wet(this, s, server, pos, other);
        return s;
    }

    @Override
    protected void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moving) {
        super.onPlace(s, level, p, old, moving);
        if (LinePorts.ROLLER.equals(id) && RollerCargo.drive != null && level instanceof ServerLevel server)
            RollerCargo.drive.invalidate(server);
        if (district == null && level instanceof ServerLevel server && !old.is(this) && colOf(s) == 0)
            HomePower.placed(this, s, server, p);
    }

    @Override
    public void samidare$removed(BlockState s, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (LinePorts.ROLLER.equals(id) && RollerCargo.drive != null && level instanceof ServerLevel server)
            RollerCargo.drive.invalidate(server);
        if (id.equals(ToolRail.ID) && !next.is(this) && !moving && level instanceof ServerLevel server)
            ToolRail.drop(server, pos, mode(s));
        super.samidare$removed(s, level, pos, next, moving);
    }

    @Override
    protected void neighborChanged(
            BlockState s, Level l, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation orientation, boolean moving) {
        if (district == null && l instanceof ServerLevel server && colOf(s) == 0 && block != this)
            HomePower.neighbor(this, s, server, pos);
    }

    @Override
    public void animateTick(BlockState s, Level l, BlockPos pos, RandomSource random) {
        if (colOf(s) != 0) return;
        if (district != null) {
            if (district.action().equals("heat") && mode(s) > 0 && random.nextInt(3) == 0)
                l.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 0, .02, 0);
            return;
        }
        var key = key(s);
        if (id.equals("induction_hob") && s.getLightEmission(l, pos) > 0) {
            var tray = SurfaceStore.read(l, pos, s);
            if (tray == null) return;
            for (var part : tray.geometry(s, l, pos).parts()) {
                int m = mode(s);
                if (m >= 2 && ((m - 2) & (1 << (part.piece().slot() - 1))) == 0) continue;
                var center = part.outline().bounds().getCenter();
                l.addParticle(
                        net.minecraft.core.particles.ParticleTypes.CLOUD,
                        pos.getX() + center.x,
                        pos.getY() + part.outline().bounds().maxY,
                        pos.getZ() + center.z,
                        0,
                        .025,
                        0);
            }
        } else if (id.equals("rice_cooker") && key.contains("cooking")
                || id.equals("electric_kettle") && key.endsWith("_on")) {
            l.addParticle(
                    net.minecraft.core.particles.ParticleTypes.CLOUD,
                    pos.getX() + .5,
                    pos.getY() + .55 + SurfaceDevices.offset(s, l, pos),
                    pos.getZ() + .5,
                    0,
                    .025,
                    0);
        } else if (id.equals("domestic_range_hood") && (key.endsWith("fan") || key.endsWith("both"))
                || id.equals("bath_dryer") && !key.endsWith("off")
                || id.equals("air_purifier") && key.endsWith("on")
                || id.equals("dehumidifier") && (key.endsWith("back") || key.endsWith("front"))) {
            l.playLocalSound(
                    pos.getX() + .5,
                    pos.getY() + .5,
                    pos.getZ() + .5,
                    net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    .045f,
                    .55f,
                    false);
        }
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos pos, RandomSource random) {
        if (colOf(s) == 0) {
            if (id.equals("microwave_hutch")) HomeSurfaces.finishOven(l, pos, s);
            else HomePower.tick(this, s, l, pos);
        }
    }

    @Override
    protected boolean isSignalSource(BlockState s) {
        return "door_contact".equals(id);
    }

    @Override
    protected int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) {
        if (!isSignalSource(s) || mode(s) < 2) return 0;
        // Do not feed the observed door back into its own power input.
        return l.getBlockEntity(p) instanceof HomeMemory m
                        && p.relative(d.getOpposite()).equals(m.target)
                ? 0
                : 15;
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState s,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (id.equals(ToolRail.ID) && !stack.isEmpty())
            return ToolRail.hang(this, s, level, pos, player, stack, hit);
        if (district == null && !stack.isEmpty() && HomeLinks.item(this, s, level, pos, player, hand, hit, stack))
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState s, Level level, BlockPos p, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || player.isSpectator())
            return InteractionResult.PASS;
        if (id.equals(ToolRail.ID)) return ToolRail.take(this, s, level, p, player, hit);
        if (district != null) return DistrictActions.use(this, s, level, p, player);
        if (level instanceof ServerLevel world && player instanceof ServerPlayer user) {
            var anchor = anchorPos(s, p);
            if (!player.mayBuild() || !isComplete(world, s, anchor)) return InteractionResult.FAIL;
            for (var q : cells(s, anchor))
                if (!world.mayInteract(player, q)) return InteractionResult.FAIL;
            HomeActions.use(this, s, world, p, user, hit);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    public boolean isBed(BlockState s, BlockGetter level, BlockPos p, LivingEntity who) {
        return bed(id) && !key(s).endsWith("folded");
    }

    // Bed placement is relative to the actual upper/lower mattress, not vanilla's 9px bed.
    public Vec3 sleeper(BlockState state, BlockPos head) {
        double top = id.equals("folding_futon") ? 3 : cell(state)[1] == 0 ? 6 : 5.5;
        return Vec3.atBottomCenterOf(head).add(0, (top + .03) / 16, 0);
    }

    @Override
    public Direction getBedDirection(BlockState s, LevelReader l, BlockPos p) {
        return id.equals("bunk_bed")
                ? s.getValue(FACING).getClockWise()
                : s.getValue(FACING).getOpposite();
    }

    @Override
    public void setBedOccupied(
            BlockState s, Level level, BlockPos pos, LivingEntity e, boolean taken) {
        if (s.hasProperty(OCCUPIED))
            level.setBlock(pos, s.setValue(OCCUPIED, taken), UPDATE_CLIENTS);
    }

    @Override
    public Optional<ServerPlayer.RespawnPosAngle> getRespawnPosition(
            BlockState s, EntityType<?> type, LevelReader l, BlockPos p, float angle) {
        if (!bed(id) || key(s).endsWith("folded")) return Optional.empty();
        return BedBlock.findStandUpPosition(type, l, p, getBedDirection(s, l, p), angle)
                .map(loc -> new ServerPlayer.RespawnPosAngle(loc, angle, 0f));
    }
}
