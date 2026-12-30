package com.l1ght.samidare.block;

import com.l1ght.samidare.placement.BuildItem;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The old rack is the sole owner of both slots. The back reservation never owns items.
 * Its footprint can instead be occupied by the original shelter post. No ticking BE or scan. */
public final class BicycleRack extends FacingBlock {
    public static final IntegerProperty LEFT = IntegerProperty.create("left",0,4);
    public static final IntegerProperty RIGHT = IntegerProperty.create("right",0,4);

    public BicycleRack(Properties properties, double[][] boxes) {
        super(properties.pushReaction(PushReaction.BLOCK),boxes);
        registerDefaultState(empty(defaultBlockState()));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FACING,LEFT,RIGHT);
    }
    public static BlockState empty(BlockState state) { return state.setValue(LEFT,0).setValue(RIGHT,0); }
    static boolean occupied(BlockState s) { return s.getValue(LEFT)!=0 || s.getValue(RIGHT)!=0; }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror==Mirror.NONE) return state;
        return state.setValue(FACING,mirror.mirror(state.getValue(FACING)))
                .setValue(LEFT,state.getValue(RIGHT)).setValue(RIGHT,state.getValue(LEFT));
    }
    private static final VoxelShape[][][] OUTLINE = new VoxelShape[2][4][4];
    static {
        for (int back=0;back<2;back++) for (var f:Direction.Plane.HORIZONTAL) {
            for (int mask=0;mask<4;mask++) {
                VoxelShape shape=Shapes.empty();
                for (int slot=0;slot<2;slot++) if ((mask & (1<<slot))!=0) {
                    double x=4+slot*8;
                    double[][] boxes=back==0 ? new double[][]{
                            {x-1,1,4,x+1,12,15}, {x-3.4,11,4,x+3.4,18,11},
                            {x-3.8,12,11,x+3.8,17,14}, {x-1,5,11,x+1,12,16}}
                            : new double[][]{{x-1,0,4,x+1,10,16}, {x-1.8,4,0,x+1.8,9,10},
                            {x-1.9,9,1,x+1.9,15,6}, {x-1.85,8,6,x+1.85,11,15}};
                    shape=Shapes.or(shape,Shape.unclipped(boxes,f));
                }
                OUTLINE[back][Shape.rotY(f)/90][mask]=shape;
            }
        }
    }
    private static int mask(BlockState s) {
        return (s.getValue(LEFT)==0?0:1) | (s.getValue(RIGHT)==0?0:2);
    }
    private static VoxelShape outline(BlockState s,int back) {
        return OUTLINE[back][Shape.rotY(s.getValue(FACING))/90][mask(s)];
    }
    @Override protected BlockState shapeKey(BlockState s) {
        return s.setValue(LEFT,Math.min(1,s.getValue(LEFT))).setValue(RIGHT,Math.min(1,s.getValue(RIGHT)));
    }
    @Override protected VoxelShape computeShape(BlockState s) { return Shapes.or(super.computeShape(s),outline(s,0)); }
    private static boolean matching(BlockState s,Direction f) {
        return (s.getBlock() instanceof Bay || s.getBlock() instanceof Shelter && MultiBlock.rowOf(s)==0) && s.getValue(FACING)==f;
    }
    private static BlockState owner(BlockGetter level,BlockPos p,Direction f) {
        var root=p.relative(f);
        var s=Conn.peek(level,root);
        return s!=null && s.getBlock() instanceof BicycleRack && s.getValue(FACING)==f && occupied(s)?s:null;
    }
    static Dock target(LevelReader level,BlockPos p,Vec3 point) {
        if (!level.hasChunkAt(p)) return null;
        BlockState state=level.getBlockState(p);
        if (!(state.getBlock() instanceof BicycleRack)) {
            if (!(state.getBlock() instanceof Bay || state.getBlock() instanceof Shelter && MultiBlock.rowOf(state)==0)) return null;
            Direction f=state.getValue(FACING);
            p=p.relative(f);
            if (!level.hasChunkAt(p)) return null;
            state=level.getBlockState(p);
            if (!(state.getBlock() instanceof BicycleRack) || state.getValue(FACING)!=f) return null;
        }
        Direction right=state.getValue(FACING).getClockWise();
        Vec3 hit=point.subtract(Vec3.atBottomCenterOf(p));
        return new Dock(p.immutable(),state,hit.x*right.getStepX()+hit.z*right.getStepZ()<0 ? LEFT : RIGHT);
    }
    private static ItemStack bike(int type) {
        return new ItemStack(SamidareContent.ITEMS_BY_ID.get(Bicycle.IDS.get(type-1)).get());
    }
    private static boolean floor(Level level,BlockPos p) {
        return level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP,SupportType.CENTER);
    }
    private static boolean accessible(Level level,Player player,BlockPos p,ItemStack stack) {
        return level.hasChunkAt(p) && level.getWorldBorder().isWithinBounds(p) && level.mayInteract(player,p)
                && player.mayUseItemAt(p,Direction.UP,stack);
    }
    record Dock(BlockPos root,BlockState state,IntegerProperty side) {
        private Direction facing() { return state.getValue(FACING); }
        private BlockPos rear() { return root.relative(facing().getOpposite()); }
        private boolean mayChange(Player p,ItemStack stack) {
            Level level=p.level();
            return p.mayBuild() && !p.isSpectator() && accessible(level,p,root,stack) && accessible(level,p,rear(),stack)
                    && level.getBlockState(root)==state;
        }
        private boolean fits(Player player,ItemStack stack,int type) {
            Level level=player.level();
            if (state.getValue(side)!=0 || !mayChange(player,stack) || !floor(level,root) || !floor(level,rear())) return false;
            var back=level.getBlockState(rear());
            if (!(back.isAir() || matching(back,facing()))) return false;
            for (BlockPos p:List.of(root,rear())) {
                if (level.isOutsideBuildHeight(p.above())) return false;
                var above=level.getBlockState(p.above());
                if (!(above.isAir() || p.equals(rear()) && back.getBlock() instanceof Shelter && above.is(back.getBlock())
                        && MultiBlock.rowOf(above)==1 && above.getValue(FACING)==facing())) return false;
                var shape=outline(empty(state).setValue(side,type),p.equals(root)?0:1);
                if (!level.isUnobstructed(null,shape.move(p.getX(),p.getY(),p.getZ()))) return false;
            }
            // The largest rear fender projects 1.54 model units beyond the second cell.
            BlockPos tip=rear().relative(facing().getOpposite());
            if (type!=4) {
                if (!level.hasChunkAt(tip) || !level.getWorldBorder().isWithinBounds(tip)) return false;
                double x=side==LEFT ? 4 : 12;
                var end=Shape.unclipped(new double[][]{{x-1,2,0,x+1,10,1.55}},facing());
                if (Shapes.joinIsNotEmpty(level.getBlockState(tip).getShape(level,tip),end,
                        net.minecraft.world.phys.shapes.BooleanOp.AND)) return false;
            }
            return true;
        }
        BuildItem.Plan preview(Player player,ItemStack stack,int type) {
            return BuildItem.Plan.single(root,empty(state).setValue(side,type),fits(player,stack,type));
        }
        InteractionResult park(Player player,ItemStack stack,int type) {
            if (!fits(player,stack,type)) return InteractionResult.FAIL;
            Level level=player.level();
            if (!level.isClientSide()) {
                var back=level.getBlockState(rear());
                boolean reserve=back.isAir();
                var bay=SamidareContent.BICYCLE_BAY.get().defaultBlockState().setValue(FACING,facing());
                if (reserve && !level.setBlock(rear(),bay,UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE)) return InteractionResult.FAIL;
                if (!level.setBlock(root,state.setValue(side,type),UPDATE_ALL)) {
                    if (reserve && level.getBlockState(rear())==bay) level.setBlock(rear(),back,UPDATE_ALL);
                    return InteractionResult.FAIL;
                }
                if (!player.isCreative()) stack.shrink(1);
                level.playSound(null,root,SoundEvents.CHAIN_PLACE,SoundSource.BLOCKS,.5f,1.3f);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        InteractionResult use(Player player) {
            int type=state.getValue(side);
            if (type==0 || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (!player.isShiftKeyDown()) return Bicycle.ring(player.level(),root);
            return take(player,true);
        }
        InteractionResult take(Player player,boolean hand) {
            Level level=player.level();
            int type=state.getValue(side);
            if (type==0 || !mayChange(player,ItemStack.EMPTY)) return InteractionResult.FAIL;
            if (!level.isClientSide()) {
                if (!level.setBlock(root,state.setValue(side,0),UPDATE_ALL)) return InteractionResult.FAIL;
                if (!player.isCreative()) {
                    var result=bike(type);
                    if (!hand || !player.addItem(result)) popResource(level,root,result);
                }
                level.playSound(null,root,SoundEvents.CHAIN_BREAK,SoundSource.BLOCKS,.5f,1.3f);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
    private static boolean intercept(Level level,BlockPos p,Player player) {
        var hit=player.pick(player.blockInteractionRange(),1,false);
        if (!(hit instanceof BlockHitResult b) || !b.getBlockPos().equals(p)) return true;
        var dock=target(level,p,b.getLocation());
        if (dock==null || !occupied(dock.state)) return false;
        dock.take(player,false);
        // Do not let vanilla also award the underlying rack/shelter loot.
        return true;
    }
    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        var hit = player == null ? null : player.pick(player.blockInteractionRange(),1f,false);
            var dock = hit instanceof BlockHitResult b && b.getBlockPos().equals(pos) ? target(level,pos,hit.getLocation()) : null;
        if (dock != null && dock.state.getValue(dock.side) != 0) return bike(dock.state.getValue(dock.side));
        return super.getCloneItemStack(level, pos, state, includeData, player);
    }
    @Override public boolean onDestroyedByPlayer(BlockState s,Level l,BlockPos p,Player player,ItemStack tool261,boolean harvest,FluidState fluid) {
        if (occupied(s) && intercept(l,p,player)) return false;
        return super.onDestroyedByPlayer(s,l,p,player,tool261,harvest,fluid);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit) {
        var dock=target(l,p,hit.getLocation());
        return dock==null?InteractionResult.PASS:dock.use(player);
    }
    @Override protected List<ItemStack> getDrops(BlockState s,LootParams.Builder params) {
        var result=new java.util.ArrayList<>(super.getDrops(s,params));
        for (var side:List.of(LEFT,RIGHT)) if (s.getValue(side)!=0) result.add(bike(s.getValue(side)));
        return result;
    }
    @Override protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction dir,
            BlockPos other, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (occupied(s) && (dir==s.getValue(FACING).getOpposite() || dir==Direction.DOWN)) ticks.scheduleTick(p,this,1);
        return s;
    }
    @Override protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random) {
        if (!occupied(s)) return;
        var f=s.getValue(FACING);
        var other=p.relative(f.getOpposite());
        if (!l.hasChunkAt(other)) return;
        var rear=l.getBlockState(other);
        if (floor(l,p) && floor(l,other)) {
            if (matching(rear,f)) return;
            if (rear.isAir() && l.setBlock(other,SamidareContent.BICYCLE_BAY.get().defaultBlockState().setValue(FACING,f),UPDATE_ALL)) return;
        }
        if (l.setBlock(p,empty(s),UPDATE_ALL)) for (var side:List.of(LEFT,RIGHT))
            if (s.getValue(side)!=0) popResource(l,p,bike(s.getValue(side)));
    }

    /** Non-owning, unlisted reservation; it can neither duplicate the vehicle nor drop the stand. */
    public static final class Bay extends FacingBlock {
        public Bay(Properties props) { super(props.pushReaction(PushReaction.BLOCK)); }
        // A wheel reservation cannot close a column. Light propagation must not ask for a rack.
        @Override protected boolean propagatesSkylightDown(BlockState state) {
            return true;
        }
        @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter world,BlockPos p,CollisionContext c) {
            var rack=owner(world,p,s.getValue(FACING));
            return rack==null?Shapes.empty():outline(rack,1);
        }
        @Override protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader world,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction dir,
            BlockPos at, BlockState next, net.minecraft.util.RandomSource random) {
            Direction f=s.getValue(FACING);
            if (dir==f && (!(next.getBlock() instanceof BicycleRack) || next.getValue(FACING)!=f || !occupied(next)))
                return Blocks.AIR.defaultBlockState();
            if (dir==Direction.DOWN) {
                var rack=owner(world,p,f);
                if (rack!=null) ticks.scheduleTick(p.relative(f),rack.getBlock(),1);
            }
            return s;
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit) {
            var dock=target(l,p,hit.getLocation());
            return dock==null?InteractionResult.PASS:dock.use(player);
        }
        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
            var hit = player == null ? null : player.pick(player.blockInteractionRange(),1f,false);
            var dock = hit instanceof BlockHitResult b && b.getBlockPos().equals(pos) ? target(level,pos,hit.getLocation()) : null;
            if (dock != null && dock.state.getValue(dock.side) != 0) return bike(dock.state.getValue(dock.side));
            return super.getCloneItemStack(level, pos, state, includeData, player);
        }
        @Override public boolean onDestroyedByPlayer(BlockState s,Level l,BlockPos p,Player player,ItemStack tool261,boolean harvest,FluidState fluid) {
            return !intercept(l,p,player) && super.onDestroyedByPlayer(s,l,p,player,tool261,harvest,fluid);
        }
    }
    public static final class Shelter extends ExportedMultiBlock {
        // Only the four post directions and the three occupied masks affect collision.
        private final java.util.Map<Integer,VoxelShape> joined = new java.util.concurrent.ConcurrentHashMap<>();
        // Only the bottom row can borrow a bicycle outline; neither posts nor wheels seal it.
        @Override protected boolean propagatesSkylightDown(BlockState state) {
            return rowOf(state)==0 || super.propagatesSkylightDown(state);
        }
        public Shelter(Properties props,IntFunction<double[][]> outlines) { super(props,1,3,outlines); }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter world,BlockPos p,CollisionContext c) {
            var post=super.getShape(s,world,p,c);
            if (rowOf(s)!=0) return post;
            var rack=owner(world,p,s.getValue(FACING));
            if (rack==null) return post;
            int key = 4 * (Shape.rotY(s.getValue(FACING)) / 90) + mask(rack);
            return joined.computeIfAbsent(key, unused -> Shapes.or(post,outline(rack,1)));
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit) {
            var dock=target(l,p,hit.getLocation());
            return dock==null?InteractionResult.PASS:dock.use(player);
        }
        @Override
        public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
            var hit = player == null ? null : player.pick(player.blockInteractionRange(),1f,false);
            var dock = hit instanceof BlockHitResult b && b.getBlockPos().equals(pos) ? target(level,pos,hit.getLocation()) : null;
            if (dock != null && dock.state.getValue(dock.side) != 0) return bike(dock.state.getValue(dock.side));
            return super.getCloneItemStack(level, pos, state, includeData, player);
        }
        @Override public boolean onDestroyedByPlayer(BlockState s,Level l,BlockPos p,Player player,ItemStack tool261,boolean harvest,FluidState fluid) {
            if (rowOf(s)==0 && owner(l,p,s.getValue(FACING))!=null && intercept(l,p,player)) return false;
            return super.onDestroyedByPlayer(s,l,p,player,tool261,harvest,fluid);
        }
    }
}
