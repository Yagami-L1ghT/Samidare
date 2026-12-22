package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.placement.PlacementTurn;
import com.l1ght.samidare.tabletop.SurfacePackets.Action;
import com.l1ght.samidare.tabletop.SurfacePackets.Click;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="samidare")
public final class SurfaceActions {
    private static void blocked(Player player) {
        if (!player.level().isClientSide()) player.sendOverlayMessage(Component.translatable("tooltip.samidare.tabletop.blocked"));
    }
    private static boolean allowed(Player player, BlockPos pos) {
        var level=player.level();
        return player.mayBuild() && !player.isSpectator() && level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos)
                && player.isWithinBlockInteractionRange(pos, .25) && level.mayInteract(player,pos);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void place(PlayerInteractEvent.RightClickBlock e) {
        var level=e.getLevel(); var pos=e.getPos(); var player=e.getEntity(); var stack=e.getItemStack();
        if (player.isSpectator() || e.getUseBlock()==TriState.FALSE) return;
        var base=level.getBlockState(pos);
        if (!(stack.getItem() instanceof BlockItem item) || !Tabletop.isTable(base) || e.getUseItem()==TriState.FALSE) return;
        var state=item.getBlock().defaultBlockState(); String id=Tabletop.id(state);
        boolean mounting=HomeSurfaces.mount(base,id);
        if(!mounting && e.getFace()!=Direction.UP)return;
        if (!mounting && (!state.is(Tabletop.PLACEABLES) || !Tabletop.PROPS.contains(id))) {
            var tray=SurfaceStore.read(level,pos,base);
            if (tray!=null && tray.geometry(base,level,pos).parts().stream().anyMatch(p -> p.outline().bounds().maxY>1)) consume(e,false);
            return;
        }
        var look=PlacementTurn.look(player,e.getHand(),e.getHitVec().getLocation());
        if (!mounting && Tabletop.isDevice(state)) {
            var ctx=PlacementTurn.orient(new BlockPlaceContext(player,e.getHand(),stack,e.getHitVec()),look);
            var placed=state.getBlock().getStateForPlacement(ctx);
            if (placed==null || !deviceFits(player,pos,base,placed,stack)) {
                consume(e,false); blocked(player);
            } else e.setUseBlock(TriState.FALSE); // Normal BlockItem placement keeps device ownership and events.
            return;
        }
        if (!allowed(player,pos) || !player.mayUseItemAt(pos,e.getFace(),stack) || stack.isEmpty()) { consume(e,false); return; }
        consume(e,true);
        if (!(level instanceof ServerLevel server)) return;
        var tray=SurfaceStore.read(server,pos,base);
        var decor=decoration(player,e.getHand(),e.getHitVec(),base,id,look,
                PlacementTurn.diagonal(player,e.getHand(),e.getHitVec().getLocation()),tray);
        if (!decor.valid()) { blocked(player); return; }
        var list=new ArrayList<SurfacePiece>(); if (tray!=null) list.addAll(tray.pieces); list.add(decor.piece());
        if (SurfaceStore.replace(server,pos,tray,Tabletop.id(base),list)) {
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            level.playSound(null,pos,item.getBlock().getSoundType(state,level,pos,player).getPlaceSound(),SoundSource.BLOCKS,.45f,1.15f);
        }
    }
    public static boolean deviceFits(Player player, BlockPos pos, BlockState base, BlockState placed, ItemStack stack) {
        return allowed(player,pos) && !stack.isEmpty() && player.mayUseItemAt(pos,Direction.UP,stack)
                && SurfaceDevices.height(placed,base)>=0 && clearOfProps(player.level(),pos,placed);
    }
    public record Decoration(SurfacePiece piece, double height, boolean valid) {}

    /** The red ghost still needs a height when a handle hangs over the edge. Never clamp a
     * rejected footprint into a different, apparently valid location. */
    public static Decoration decoration(Player player, InteractionHand hand, BlockHitResult hit,
                                        BlockState base, String id, Direction look, boolean diagonal) {
        return decoration(player,hand,hit,base,id,look,diagonal,SurfaceStore.read(player.level(),hit.getBlockPos(),base));
    }
    private static Decoration decoration(Player player, InteractionHand hand, BlockHitResult hit,
                                         BlockState base, String id, Direction look, boolean diagonal, SurfaceStore.Tray tray) {
        var level=player.level(); var pos=hit.getBlockPos(); var stack=player.getItemInHand(hand);
        var local=hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        var piece=HomeSurfaces.select(base,id,local,look,diagonal);
        double height=HomeSurfaces.height(base,piece);
        boolean mount=HomeSurfaces.mount(base,id);
        boolean supported=height>=0;
        if (supported) height+=16*SurfaceDevices.offset(base,level,pos);
        boolean valid=supported && piece.known() && !HomeSurfaces.sealed(base) && !(hit instanceof SurfaceTarget) && (mount||hit.getDirection()==Direction.UP)
                && allowed(player,pos) && !stack.isEmpty() && player.mayUseItemAt(pos,Direction.UP,stack)
                && (tray==null || tray.editable() && tray.pieces.size()<(Tabletop.id(base).equals("serving_tray")?3:SurfaceStore.LIMIT))
                && fitsAtHeight(level,pos,base,tray,-1,piece,height)
                && (level.isClientSide() || SurfaceTarget.visibleTop(player,hit,mount));
        if (!valid && height<0) height=hit instanceof SurfaceTarget target ? target.part.height() : local.y*16;
        return new Decoration(piece,height,valid);
    }
    static void standalone(ServerPlayer player, BlockPos pos, BlockState base, BlockHitResult hit) {
        if (!allowed(player,pos)) return;
        var tray = SurfaceStore.read(player.level(),pos,base);
        var current = tray == null ? SurfaceStore.standalone(base) : tray;
        change(player,pos,base,tray,current,0,player.isShiftKeyDown()?Action.ROTATE:Action.USE,"",hit);
    }
    // A side click or the far half of a multi-block can also occupy the air above a table.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void checkPlacement(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (var snapshot : multi.getReplacedBlockSnapshots()) {
                if (overlaps(level,snapshot.getPos())) { event.setCanceled(true); return; }
            }
        } else if (overlaps(level,event.getPos())) event.setCanceled(true);
    }
    private static boolean overlaps(ServerLevel level, BlockPos pos) {
        return overlaps(level, pos, level.getBlockState(pos));
    }
    public static boolean overlaps(Level level, BlockPos pos, BlockState state) {
        var under = pos.below();
        var base = level.getBlockState(under);
        if (!Tabletop.isTable(base)) return false;
        if (state.isAir()) return false;
        if (Tabletop.isDevice(state)) return SurfaceDevices.height(state,base)<0 || !clearOfProps(level,under,state);
        var tray = SurfaceStore.read(level,under,base);
        return tray!=null && tray.geometry(base,level,under).parts().stream().anyMatch(p -> p.outline().bounds().maxY>1);
    }
    private static void consume(PlayerInteractEvent.RightClickBlock event,boolean success) {
        event.setCanceled(true);
        event.setCancellationResult(success?(event.getLevel().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME):InteractionResult.FAIL);
    }
    public static boolean clearOfProps(Level level,BlockPos pos,BlockState device) {
        var tray=SurfaceStore.raw(level,pos);
        if (tray==null) return true;
        var base=level.getBlockState(pos);
        if (!Tabletop.isTable(base) || !tray.editable()) return false;
        var shape=device.getShape(level,pos.above()).move(0,1,0);
        for (var part:tray.geometry(base,level,pos).parts()) if (Shapes.joinIsNotEmpty(shape,part.outline(),BooleanOp.AND)) return false;
        return true;
    }
    private static boolean fits(Level level,BlockPos pos,BlockState base,SurfaceStore.Tray tray,int ignore,SurfacePiece next) {
        if (!next.known()) return false;
        double h=HomeSurfaces.height(base,next);
        if (h<0 || HomeSurfaces.sealed(base)) return false;
        return fitsAtHeight(level,pos,base,tray,ignore,next,h+16*SurfaceDevices.offset(base,level,pos));
    }
    private static boolean fitsAtHeight(Level level,BlockPos pos,BlockState base,SurfaceStore.Tray tray,
                                        int ignore,SurfacePiece next,double h) {
        var volume=next.shape(h,false);
        if (tray!=null) for (var part:tray.geometry(base,level,pos).parts()) {
            if (part.index()!=ignore && volume.bounds().intersects(part.outline().bounds())
                    && ((!next.diagonal() && !part.piece().diagonal())
                        || Shapes.joinIsNotEmpty(volume,part.outline(),BooleanOp.AND))) return false;
        }
        var above=pos.above(); var upper=level.getBlockState(above);
        if (volume.bounds().maxY>1 && level.isOutsideBuildHeight(above)) return false;
        if (!upper.isAir() && (volume.bounds().maxY>1 || Tabletop.isDevice(upper))) {
            if (!Tabletop.isDevice(upper) && !HomeSurfaces.ownUpperPart(base,upper)) return false;
            if (Shapes.joinIsNotEmpty(volume,upper.getShape(level,above).move(0,1,0),BooleanOp.AND)) return false;
        }
        if (next.id().equals("microwave_oven") && next.view()%3==1) {
            var front=base.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
            var near=pos.relative(front);
            if(!level.hasChunkAt(near))return false;
            for(int dy=0;dy<=1;dy++){
                var door=near.above(dy);
                if(Shapes.joinIsNotEmpty(volume,level.getBlockState(door).getCollisionShape(level,door).move(front.getStepX(),dy,front.getStepZ()),BooleanOp.AND))return false;
            }
        }
        return next.soda() || level.isUnobstructed(null,volume.move(pos.getX(),pos.getY(),pos.getZ()));
    }
    static void click(ServerPlayer player, Click msg) {
        var pos=msg.pos(); var level=player.level();
        if (msg.action()==Action.OPEN || !allowed(player,pos)) return;
        var state=level.getBlockState(pos); var tray=SurfaceStore.read(level,pos,state);
        if (tray==null || tray.revision!=msg.revision() || !tray.editable()) return;
        int i=msg.index(); if (i<0 || i>=tray.pieces.size()) return;
        double reach=player.blockInteractionRange();
        var hit=SurfaceTarget.pick(player,1,reach,player.pick(reach,1,false));
        if (!(hit instanceof BlockHitResult target) || hit.getType()!=BlockHitResult.Type.BLOCK || !target.getBlockPos().equals(pos)) return;
        if (SurfaceStore.small(state)) {
            if (msg.action()!=Action.EDIT || i!=0) return;
        } else if (!(hit instanceof SurfaceTarget part) || part.part.index()!=i || !Tabletop.isTable(state)) return;
        // Custom targets bypass vanilla's use/dig packets. Honor the same interaction vetoes.
        if (msg.action()==Action.TAKE) {
            var event = CommonHooks.onLeftClickBlock(player,pos,target.getDirection(),ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK);
            if (event.isCanceled() || event.getUseBlock()==TriState.FALSE || event.getUseItem()==TriState.FALSE) return;
        } else {
            if (!player.getMainHandItem().isEmpty()) return;
            var event = CommonHooks.onRightClickBlock(player,InteractionHand.MAIN_HAND,pos,target);
            if (event.isCanceled() || event.getUseBlock()==TriState.FALSE) return;
        }
        if (level.getBlockState(pos)==state) change(player,pos,state,tray,tray,i,msg.action(),msg.text(),target);
    }
    private static void change(ServerPlayer player,BlockPos pos,BlockState base,SurfaceStore.Tray expected,
                               SurfaceStore.Tray tray,int i,Action action,String text,BlockHitResult hit) {
        if (!tray.editable() || tray.pieces.isEmpty()) return;
        var level=player.level(); var current=tray.pieces.get(i); var family=current.family();
        var list=new ArrayList<>(tray.pieces);
        if (action==Action.TAKE) {
            if (SurfaceStore.small(base)) return;
            list.remove(i);
            if (!SurfaceStore.replace(level,pos,expected,tray.owner,list))return;
            HomeSurfaces.taken(level,pos,base,current);
            if (!player.hasInfiniteMaterials()) {
                var stack=item(current);
                if (!player.addItem(stack)) player.drop(stack,false);
            }
            return;
        }
        if (!player.getMainHandItem().isEmpty()) return;
        SurfacePiece next;
        if (action==Action.ROTATE) next=HomeSurfaces.rotate(base,current);
        else if (family!=null && family.sign()) {
            if (action==Action.USE) {
                if (expected==null) {
                    if (!SurfaceStore.replace(level,pos,null,tray.owner,list)) return;
                    tray=SurfaceStore.raw(level,pos);
                }
                PacketDistributor.sendToPlayer(player,new Click(pos,tray.revision,i,Action.OPEN,current.number()));
                return;
            }
            if (action!=Action.EDIT || !SurfacePiece.validNumber(text)) return;
            next=current.edit(text);
        } else if (action==Action.USE) next=current.use(hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)).subtract(0,hit instanceof SurfaceTarget part?part.part.height()/16:0,0));
        else return;
        if (next.equals(current)) return;
        if (SurfaceStore.small(base)) {
            var extra=Shapes.joinUnoptimized(next.shape(0,false),current.shape(0,false),BooleanOp.ONLY_FIRST);
            if (!extra.isEmpty() && !level.isUnobstructed(null,extra.move(pos.getX(),pos.getY(),pos.getZ()))) { blocked(player); return; }
        } else if (!fits(level,pos,base,tray,i,next)) {
            // A large prop may fit both cardinal directions but not the intermediate
            // diagonal. Keep the original quarter turn available in that case.
            if (action!=Action.ROTATE || !next.diagonal() || !fits(level,pos,base,tray,i,next.rotate())) {
                blocked(player); return;
            }
            next=next.rotate();
        }
        list.set(i,next);
        if (SurfaceStore.replace(level,pos,expected,tray.owner,list)) {
            HomeSurfaces.scheduleOven(level,pos,base,next);
            level.playSound(null,pos,current.id().equals("key_tray")?SoundEvents.CHAIN_HIT:SoundEvents.ITEM_FRAME_ROTATE_ITEM,SoundSource.BLOCKS,.35f,1.2f);
        }
    }
    public static ItemStack item(SurfacePiece p) { return new ItemStack(BuiltInRegistries.BLOCK.getValue(Tabletop.key(p.id()))); }
    /** Called after actual state changes (including multi-part cleanup, explosions and /setblock). */
    public static void changed(ServerLevel level,BlockPos pos,BlockState old,BlockState now) {
        if (!(old.getBlock() instanceof com.l1ght.samidare.block.FacingBlock) || !old.getBlock().hasDynamicShape()) return;
        if (Tabletop.isTable(old)) SurfaceDevices.supportChanged(level,pos,old,now);
        var tray=SurfaceStore.raw(level,pos);
        if (tray==null || !tray.owner.equals(Tabletop.id(old))) return;
        if (!tray.editable() && old.is(now.getBlock())) return;
        var keep=new ArrayList<SurfacePiece>(); var drop=new ArrayList<SurfacePiece>();
        boolean same=old.is(now.getBlock());
        for (var p:tray.pieces) {
            if (same && (SurfaceStore.small(old) || !p.known() || HomeSurfaces.height(now,p)>=0)) keep.add(p);
            else if (p.known() && !SurfaceStore.small(old)) drop.add(p);
        }
        if (same && keep.size()==tray.pieces.size()) return;
        if (SurfaceStore.replace(level,pos,tray,tray.owner,keep)) for (var part:drop) Block.popResource(level,pos,item(part));
    }
    public static void creativeBreak(Player player,BlockPos pos,BlockState state) {
        if (player.isCreative() && player.level() instanceof ServerLevel level) {
            if (state.getBlock() instanceof MultiBlock multi && Tabletop.isTable(state)) {
                var anchor = multi.anchorPos(state,pos);
                for (var cell : multi.cells(state,anchor)) {
                    if (level.hasChunkAt(cell) && multi.memberMatches(level.getBlockState(cell),state,cell,anchor)) {
                        clear(level,cell,level.getBlockState(cell));
                    }
                }
            } else clear(level,pos,state);
        }
    }
    private static void clear(ServerLevel level,BlockPos pos,BlockState state) {
        var tray=SurfaceStore.read(level,pos,state);
        if (tray!=null) SurfaceStore.replace(level,pos,tray,tray.owner,List.of());
    }
    private SurfaceActions() {}
}
