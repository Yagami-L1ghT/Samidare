package com.l1ght.samidare.school;

import com.l1ght.samidare.block.EdgePlacement;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.school.SchoolCatalog.Action;
import com.l1ght.samidare.school.SchoolCatalog.Mount;
import com.l1ght.samidare.school.SchoolCatalog.Spec;
import com.l1ght.samidare.tabletop.SurfaceGeometry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Exact footprint, one block/item per design. No block entity or per-frame renderer. */
public final class SchoolBlock extends MultiBlock {
    private record Layout(IntegerProperty part, IntegerProperty mode) {
        static IntegerProperty range(String name, int count) {
            return count > 1 ? IntegerProperty.create(name, 0, count - 1) : null;
        }
        Layout(Spec spec) { this(range("part", spec.cells().length), range("mode", spec.modes().size())); }
        Property<?>[] properties(Spec spec) {
            var result = new ArrayList<Property<?>>(2);
            if (part != null) result.add(part);
            if (mode != null) result.add(mode);
            if (spec.action().powered()) result.add(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED);
            return result.toArray(Property<?>[]::new);
        }
    }
    // BlockState caches emission inside super(), before this.layout exists. Capture the property itself.
    private static Properties configure(Properties p, Spec spec, Layout layout) {
        if (spec.action()==Action.LIGHT || spec.action()==Action.SENSOR) {
            var mode=layout.mode();
            p.lightLevel(s -> s.getValue(mode)==0 ? 0 : 15);
        }
        return p;
    }
    final Spec spec;
    private final Layout layout;
    private final int[] canonical;
    private final int[] mirrored;
    private final BlockPos[][] offsets = new BlockPos[4][];

    SchoolBlock(Properties p, Spec spec) { this(p, spec, new Layout(spec)); }
    private SchoolBlock(Properties p, Spec spec, Layout layout) {
        // MultiBlockItem owns preview, placement validation, rollback, single drop and deferred cleanup.
        super(configure(p, spec, layout), 1, 1, layout.properties(spec));
        this.spec = spec;
        this.layout = layout;
        registerDefaultState(withMode(memberAt(defaultBlockState(), 0), 0));
        if (spec.action().powered()) registerDefaultState(defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, false));
        int count = spec.cells().length;
        canonical = new int[spec.shapes().length];
        java.util.Arrays.fill(canonical, -1);
        for (int m = 0; m < spec.modes().size(); m++) for (int i = 0; i < count; i++) {
            int shape = spec.shapeIndex()[m][i];
            if (canonical[shape] == -1) canonical[shape] = m * count + i;
        }
        int last = 0;
        for (var c : spec.cells()) last = Math.max(last, c[0]);
        mirrored = new int[count];
        for (int i = 0; i < count; i++) {
            int[] a = spec.cells()[i];
            mirrored[i] = i;
            for (int j = 0; j < count; j++) {
                int[] b = spec.cells()[j];
                if (a[0]+b[0] == last && a[1] == b[1] && a[2] == b[2]) mirrored[i] = j;
            }
        }
        for (Direction front : Direction.Plane.HORIZONTAL) {
            var map = offsets[front.get2DDataValue()] = new BlockPos[count];
            for (int i = 0; i < count; i++) {
                var c = spec.cells()[i];
                map[i] = BlockPos.ZERO.relative(front.getCounterClockWise(), c[0]).above(c[1]).relative(front, c[2]);
            }
        }
    }

    public int part(BlockState s) { return layout.part == null ? 0 : s.getValue(layout.part); }
    public int mode(BlockState s) { return layout == null || layout.mode == null ? 0 : s.getValue(layout.mode); }
    String pose(BlockState s) { return spec.modes().get(mode(s)); }
    BlockState withMode(BlockState s, int mode) { return layout.mode == null ? s : s.setValue(layout.mode, mode); }
    BlockState withPose(BlockState s, String name) { return withMode(s, spec.modes().indexOf(name)); }
    public double[][] surfaces(BlockState s) { return spec.surfaces()[part(s)]; }
    @Override public int colOf(BlockState state) { return part(state); }
    @Override public BlockState memberAt(BlockState s, int i) { return layout.part == null ? s : s.setValue(layout.part, i); }
    @Override public BlockPos anchorPos(BlockState s, BlockPos pos) {
        return pos.subtract(offsets[s.getValue(FACING).get2DDataValue()][part(s)]);
    }
    public boolean needsJoinRefresh(BlockState s) {
        return spec.action()==Action.PARTITION || spec.action()==Action.BASIN || spec.action()==Action.WINDOW
                || spec.action()==Action.LIGHT && mode(s)!=0;
    }
    public BlockState refreshJoin(ServerLevel level, BlockPos pos, BlockState s) {
        if (spec.action()==Action.PARTITION || spec.action()==Action.BASIN || spec.action()==Action.WINDOW) {
            return SchoolConnections.resolve(this,s,level,pos);
        }
        if (spec.action()==Action.LIGHT && mode(s)!=0) {
            var anchor=anchorPos(s,pos);
            if (level.hasChunkAt(anchor)) level.scheduleTick(anchor.immutable(),this,1);
        }
        return s;
    }
    @Override public boolean memberMatches(BlockState state, BlockState group, BlockPos p, BlockPos anchor) {
        // Both cells of a vertical panel keep their anchor even as one corner rotates before the other.
        if (spec.action()==Action.PARTITION) return state.is(this) && anchorPos(state,p).equals(anchor);
        return super.memberMatches(state,group,p,anchor);
    }
    @Override public List<BlockPos> cells(Direction front, BlockPos origin) {
        BlockPos[] grid = offsets[front.get2DDataValue()];
        if (grid.length == 1) return List.of(origin);
        var out = new ArrayList<BlockPos>(grid.length);
        for (var delta : grid) out.add(origin.offset(delta));
        return out;
    }
    @Override protected BlockState mirror(BlockState s, Mirror mirror) {
        if (mirror == Mirror.NONE) return s;
        var result = memberAt(s.setValue(FACING, mirror.mirror(s.getValue(FACING))), mirrored[part(s)]);
        return switch (spec.action()) {
            case SAFETY -> withMode(result, mode(s) ^ 2);
            case CURTAIN -> withMode(result, (mode(s)+15)%30);
            case SLIDE, SATCHEL -> mode(s) == 0 ? result : withMode(result, 3-mode(s));
            case STALL -> withMode(result, (mode(s)+3)%6);
            case PARTITION -> SchoolPartitions.mirror(this,result);
            case BASIN -> withMode(result, switch (mode(s)) {
                case 1, 3 -> 4-mode(s);
                case 6, 8 -> 14-mode(s);
                default -> mode(s);
            });
            case SWITCH -> spec.modes().size()==4 && (mode(s)==1 || mode(s)==2) ? withMode(result, 3-mode(s)) : result;
            default -> result;
        };
    }
    private int shape(BlockState state) { return spec.shapeIndex()[mode(state)][part(state)]; }
    @Override protected BlockState shapeKey(BlockState state) {
        int key = canonical[shape(state)], count = spec.cells().length;
        return withMode(memberAt(state, key % count), key / count);
    }
    @Override protected VoxelShape computeShape(BlockState state) {
        return Shape.unclipped(spec.shapes()[shape(state)], state.getValue(FACING).getOpposite());
    }
    @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (spec.action()==Action.CURTAIN || spec.action()==Action.LINE || spec.id().equals("school_track_finish_mark")
                || spec.action()==Action.SLIDE && mode(s)!=0) return Shapes.empty();
        return super.getCollisionShape(s,level,pos,context);
    }
    static double hitX(BlockState state, BlockPos pos, Vec3 hit) {
        var local = hit.subtract(Vec3.atLowerCornerOf(pos)).scale(16);
        return SurfaceGeometry.unrotate(local,state.getValue(FACING).getOpposite()).x;
    }
    @Override public BlockPlaceContext placementContext(BlockPlaceContext context) {
        if (!spec.id().equals("gym_table_tennis")) return context;
        // The clicked block is the centre of the near edge. Build away from the player.
        var front = EdgePlacement.front(context);
        var back = context.getClickedPos().relative(front, -4).relative(front.getClockWise());
        return context.getLevel().hasChunkAt(back) ? BlockPlaceContext.at(context, back, context.getClickedFace()) : null;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        var pos = c.getClickedPos();
        Direction front = spec.mount()==Mount.WALL ? EdgePlacement.mountedFront(c) : EdgePlacement.front(c);
        var prev = pos.relative(c.getClickedFace().getOpposite());
        var level = c.getLevel();
        if (spec.action()!=Action.PARTITION && (spec.action().connected() || spec.action()==Action.CURTAIN)
                && level.hasChunkAt(prev)) {
            var other = level.getBlockState(prev);
            if (other.is(this)) front = other.getValue(FACING);
        }
        var s = defaultBlockState().setValue(FACING,front);
        boolean right = hitX(s,pos,c.getClickLocation()) >= 8;
        return switch (spec.action()) {
            case SAFETY -> withMode(s, right ? 2 : 0);
            case STALL -> withMode(s, right ? 3 : 0);
            case SATCHEL -> SchoolSatchel.attach(this,s,c,prev);
            case SPEAKER -> withMode(s,c.isSecondaryUseActive() ? 1 : 0);
            case CURTAIN -> SchoolCurtains.place(this,s,c,prev,right);
            case POST, NET -> withMode(s,c.isSecondaryUseActive() ? 1 : 0);
            default -> SchoolConnections.resolve(this,s,level,pos);
        };
    }
    @Override public boolean hasSupport(Level level, BlockPos pos, BlockState s) {
        if (spec.action()==Action.SATCHEL && mode(s)!=0) return SchoolSatchel.supported(this,s,level,pos);
        return super.hasSupport(level,pos,s);
    }
    @Override public boolean hasSupport(Level level, BlockPos pos, Direction front) {
        if (spec.mount()!=Mount.FLOOR) return true;
        for (BlockPos cell : cells(front,pos)) {
            if (cell.getY()!=pos.getY()) continue;
            var floor = cell.below();
            if (!level.hasChunkAt(floor) || !level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP,SupportType.CENTER)) return false;
        }
        return true;
    }
    @Override protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction dir,
            BlockPos near, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (spec.action()==Action.SATCHEL && mode(s)!=0) return SchoolSatchel.check(this,s,dir,neighbor);
        if (spec.mount()==Mount.FLOOR && dir==Direction.DOWN && spec.cells()[part(s)][1]==0
                && !neighbor.isFaceSturdy(level,near,Direction.UP,SupportType.CENTER)) return Blocks.AIR.defaultBlockState();
        if (spec.action()==Action.CURTAIN)
            return SchoolCurtains.trim(this,s,level,pos);
        if (spec.action()==Action.BARS) {
            if (level instanceof ServerLevel world && dir.getAxis().isHorizontal() && !memberMatches(neighbor,s,near,anchorPos(s,pos))) {
                var anchor = anchorPos(s,pos);
                if (world.hasChunkAt(anchor)) world.scheduleTick(anchor,this,1);
            }
            return s;
        }
        if (spec.action()==Action.WINDOW || spec.action().connected() && dir.getAxis().isHorizontal()) return SchoolConnections.resolve(this,s,level,pos);
        return s;
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return SchoolActions.useItem(this,stack,s,level,pos,player,hand,hit);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return SchoolActions.use(this,s,level,pos,player,hit);
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state,level,pos,previous,moved);
        if (!level.isClientSide() && !previous.is(this) && part(state)==0 && spec.action().powered()) level.scheduleTick(pos,this,1);
    }
    @Override protected void neighborChanged(BlockState s, Level level, BlockPos pos, Block block, net.minecraft.world.level.redstone.Orientation orientation, boolean moved) {
        if (!level.isClientSide() && spec.action().powered() && !block.equals(this)) {
            var anchor = anchorPos(s,pos);
            if (level.hasChunkAt(anchor)) level.scheduleTick(anchor,this,1);
        }
    }
    @Override protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (part(s)==0) SchoolActions.tick(this,s,level,pos);
    }
    @Override protected boolean isSignalSource(BlockState s) { return spec != null && spec.action()==Action.SWITCH; }
    @Override protected int getSignal(BlockState s, BlockGetter level, BlockPos pos, Direction direction) {
        if (!isSignalSource(s)) return 0;
        if (spec.modes().size()==2) return mode(s)*15;
        var right=s.getValue(FACING).getCounterClockWise();
        // Direction is from the receiver to the switch, not from the switch to the receiver.
        int bit = direction==right ? 1 : direction==right.getOpposite() ? 2 : 0;
        return (mode(s)&bit)!=0 ? 15 : 0;
    }
}
