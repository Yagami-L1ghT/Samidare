package com.l1ght.samidare.home;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

import com.l1ght.samidare.block.Shape;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One pitch is four model pixels. Only travel is saved; there is no clock or ticker per block. */
public final class Escalator {
    public static final String RUN = "district_mall_escalator", LANDING = "district_landing";
    public static final double SPEED = 1.0 / 32;
    private static final int LIMIT = 64;
    public enum Travel implements StringRepresentable {
        STOPPED("stopped", 0), UP("up", 1), DOWN("down", -1);
        private final String key;
        public final int sign;
        Travel(String key, int sign) { this.key = key; this.sign = sign; }
        @Override public String getSerializedName() { return key; }
        private Travel next() { return this == STOPPED ? UP : this == UP ? DOWN : STOPPED; }
    }
    public static final EnumProperty<Travel> TRAVEL = EnumProperty.create("travel", Travel.class);
    private Escalator() {}
    static boolean part(String id) { return RUN.equals(id) || LANDING.equals(id); }

    private static BlockPos fromDeck(BlockPos p, Direction front, int socket) {
        return socket == Joinery.UP ? p.relative(front).below() : p.relative(front);
    }
    private static boolean aligned(BlockState a, BlockState b) {
        return b != null && a.is(b.getBlock()) && a.getValue(FACING) == b.getValue(FACING)
                && ((HomeBlock)a.getBlock()).colOf(a) == ((HomeBlock)b.getBlock()).colOf(b);
    }
    private record Change(BlockPos p, BlockState before, BlockState after) {}
    private static InteractionResult incomplete(ServerPlayer user) {
        user.displayClientMessage(Component.translatable("home.samidare.escalator.incomplete"), true);
        return InteractionResult.FAIL;
    }
    static InteractionResult control(HomeBlock b, BlockState clicked, Level level, BlockPos p, Player player) {
        BlockPos at = p;
        if (LANDING.equals(b.id)) {
            int socket = Joinery.layout(level, p, clicked);
            if (socket == 0) return InteractionResult.PASS;
            at = fromDeck(p, clicked.getValue(FACING), socket);
        }
        if (!(level instanceof ServerLevel world) || !(player instanceof ServerPlayer user)) return InteractionResult.SUCCESS;
        if (!user.mayBuild() || user.isSpectator() || !world.mayInteract(user,p)) return InteractionResult.FAIL;
        BlockState s = LinePorts.read(world, at);
        if (s == null || !s.hasProperty(TRAVEL)) return incomplete(user);
        var block = (HomeBlock)s.getBlock();
        var root = block.anchorPos(s, at);
        var first = block.memberAt(s, 0);
        // A map edit can leave just the second half in this column. Neither that orphan nor
        // a click on its landing may operate another, otherwise intact, flight behind it.
        if (!aligned(first, LinePorts.read(world,root))) return incomplete(user);
        var second = block.memberAt(s, 1);
        var across = block.cells(first,root).get(1).subtract(root);
        var front = first.getValue(FACING);
        var next = first.getValue(TRAVEL).next();
        var edits = new ArrayList<Change>();
        // Walk only the rising and falling diagonals, not an adjacent parallel or opposing flight.
        for (int sign : new int[]{1, -1}) {
            BlockPos start = sign > 0 ? root : root.relative(front).below();
            for (BlockPos pos = start; ; pos = pos.relative(front, -sign).above(sign)) {
                var left = LinePorts.read(world, pos);
                if (left == null) return incomplete(user);
                if (!aligned(first, left)) {
                    if (aligned(second, LinePorts.read(world, pos.offset(across)))) return incomplete(user);
                    break;
                }
                if (edits.size() >= 2 * LIMIT) return incomplete(user);
                for (var q : block.cells(left, pos)) {
                    var cell = LinePorts.read(world,q);
                    if (cell == null || !block.memberMatches(cell, left, q, pos)) return incomplete(user);
                    if (!world.mayInteract(user,q)) return InteractionResult.FAIL;
                    edits.add(new Change(q, cell, cell.setValue(TRAVEL,next)));
                }
            }
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i=0; i<edits.size(); ++i) {
            var edit = edits.get(i);
            if (edit.before == edit.after) continue;
            if (LinePorts.read(world,edit.p) != edit.before || !world.setBlock(edit.p,edit.after,flags)) {
                for (int j=i-1; j>=0; --j) {
                    var undo=edits.get(j);
                    if (undo.before != undo.after && LinePorts.read(world,undo.p) == undo.after)
                        world.setBlock(undo.p,undo.before,flags);
                }
                return incomplete(user);
            }
        }
        user.displayClientMessage(Component.translatable("home.samidare.escalator." + next.key), true);
        world.playSound(null,p,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.38f,1f+next.sign*.12f);
        return InteractionResult.CONSUME;
    }

    // A player's collision box touches the next riser about 0.30 m before their feet do.
    // Put the support profile under the centre of the feet (nominal tread midpoint +1/8),
    // not a quarter-block jolt under the toes. Both sides use the same time-independent
    // shape, even during reversal, so ping never changes whether the player fits.
    private record Profile(Direction front, boolean left, boolean landing, boolean lower, boolean lip) {}
    private static final Map<Profile,VoxelShape> DECKS = new ConcurrentHashMap<>();
    static VoxelShape deck(HomeBlock b, BlockState s, BlockGetter world, BlockPos p) {
        boolean landing = b.id.equals(LANDING);
        int socket = Joinery.layout(world,p,s);
        if (landing && socket != Joinery.UP) return null;
        // Below the next flight the builder may have left a full floor block. Its
        // edge hits the player's toes before the centre reaches it. Ease onto it
        // without ever modifying, ignoring or looking through that solid block.
        Direction front=s.getValue(FACING);
        var edge=p.relative(front.getOpposite());
        var above=landing ? null : LinePorts.read(world,edge.above());
        boolean joined=aligned(s,above) || LANDING.equals(LinePorts.id(above))
                && above.getValue(FACING)==front && ((HomeBlock)above.getBlock()).colOf(above)==b.colOf(s);
        var support=joined ? LinePorts.read(world,edge) : null;
        boolean lip=support!=null && !support.isAir() && !support.getBlock().hasDynamicShape()
                && support.isCollisionShapeFullBlock(world,edge);
        var key = new Profile(front, b.colOf(s)==0, landing, socket==Joinery.DOWN, lip);
        return DECKS.computeIfAbsent(key, Escalator::profile);
    }
    private static VoxelShape profile(Profile k) {
        var boxes = new ArrayList<double[]>();
        double x = k.left ? 0 : 14;
        boxes.add(Shape.b(x,0,0,x+2,k.landing ? 11 : 16,16));
        int strips = k.landing ? 10 : 32;
        for (int i=0; i<strips; ++i) {
            double top = (i+1)*.5 - 3;
            if (k.lip) top = Math.max(top, i+1-16);
            if (!k.landing && !k.lower) top = Math.max(.5,top);
            double z = 16 - (i+1)*.5;
            boxes.add(Shape.b(k.left ? 2 : 0, top-4, z, k.left ? 16 : 14, top, z+.5));
        }
        if (k.landing) boxes.add(Shape.b(0,0,0,16,2,11));
        return Shape.unclipped(boxes.toArray(double[][]::new),k.front.getOpposite());
    }

    /** Called once on the owning player after vanilla input/gravity, before sendPosition.
     * Server movement validation uses the same deck. Never reapply displacement on a remote player.
     * Only the surface contributes motion; jumping or stepping away cancels it immediately. */
    public static void carry(Player rider) {
        if (!rider.onGround() || rider.isSpectator() || !rider.isAlive() || rider.isPassenger()
                || rider.isSleeping() || rider.getAbilities().flying || rider.isFallFlying()
                || rider.noPhysics || rider.getDeltaMovement().y > .001) return;
        Level world = rider.level();
        BlockPos p = rider.blockPosition();
        var s = LinePorts.read(world,p);
        if (!part(LinePorts.id(s))) {
            p = p.below();
            s = LinePorts.read(world,p);
            if (!part(LinePorts.id(s))) return;
        }
        var front = s.getValue(FACING);
        var local = HomeBlock.local(s,p,rider.position());
        boolean left = ((HomeBlock)s.getBlock()).colOf(s) == 0;
        // Exclude the guard rails and anyone on a different floor in the same column.
        if (left ? local.x < 2 : local.x > 14) return;
        double distance = SPEED;
        Direction direction;
        if (s.hasProperty(TRAVEL)) {
            var motion = s.getValue(TRAVEL);
            if (motion == Travel.STOPPED || Math.abs(local.y - (18-local.z)) > 3.25) return;
            direction = motion == Travel.UP ? front.getOpposite() : front;
            double edge = (motion == Travel.UP ? local.z : 16-local.z) / 16;
            if (edge < .45) {
                // A missing span, mismatched second flight or unloaded exit is not a launch ramp.
                var q = p.relative(direction);
                var neighbour = LinePorts.read(world,q.above(motion.sign));
                if (!aligned(s,neighbour) || neighbour.getValue(TRAVEL)!=motion) {
                    var end = motion == Travel.UP ? q.above() : q;
                    var cap = LinePorts.read(world,end);
                    int socket = motion == Travel.UP ? Joinery.UP : Joinery.DOWN;
                    if (!LANDING.equals(LinePorts.id(cap)) || cap.getValue(FACING) != direction.getOpposite()
                            || Joinery.layout(world,end,cap) != socket) return;
                }
            }
        } else {
            if (Math.abs(local.y - 2) > 1) return;
            int socket = Joinery.layout(world,p,s);
            if (socket == 0) return;
            var flight = LinePorts.read(world,fromDeck(p,front,socket));
            if (flight == null || !flight.hasProperty(TRAVEL)) return;
            var motion = flight.getValue(TRAVEL);
            if (motion == Travel.STOPPED) return;
            boolean exit = (socket==Joinery.UP) == (motion==Travel.UP);
            direction = exit ? front.getOpposite() : front;
            // Leave the passenger on the flat deck, not past its outer edge.
            if (exit) distance = Math.min(distance,local.z/16 - .375);
            if (distance < .0001) return;
        }
        // The game's own sweep clips the displacement against walls and overhead blocks.
        // A second downward sweep follows the descending surface without a free-fall frame.
        double gravity = rider.getDeltaMovement().y;
        rider.move(MoverType.SELF,new Vec3(direction.getStepX()*distance,0,direction.getStepZ()*distance));
        if (!rider.onGround()) rider.move(MoverType.SELF,new Vec3(0,-2*SPEED-.001,0));
        // Landing callbacks consume vertical velocity. This is a second sweep after
        // travel(), so keep the gravity that vanilla had queued for the next tick.
        if (rider.onGround() && gravity<0 && rider.getDeltaMovement().y==0) {
            var now = rider.getDeltaMovement();
            rider.setDeltaMovement(now.x,gravity,now.z);
        }
    }
}
