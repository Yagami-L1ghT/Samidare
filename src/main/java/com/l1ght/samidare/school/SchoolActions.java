package com.l1ght.samidare.school;

import com.l1ght.samidare.school.SchoolCatalog.Action;
import com.l1ght.samidare.tabletop.SurfaceGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.l1ght.samidare.block.FacingBlock.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;

import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

/** Gameplay runs on the server. Only a live interaction or an adjacent change schedules work. */
@EventBusSubscriber(modid = "samidare")
final class SchoolActions {
    private static boolean allowed(SchoolBlock b, ServerLevel level, BlockPos root, BlockState s, Player player) {
        if (!player.mayBuild() || player.isSpectator() || !b.isComplete(level,s,root)) return false;
        for (var cell : b.cells(s,root)) {
            if (!level.mayInteract(player,cell) || !level.getWorldBorder().isWithinBounds(cell)) return false;
        }
        return true;
    }
    private static void sound(Level level, BlockPos pos, SoundEvent sound, float pitch) {
        level.playSound(null,pos,sound, SoundSource.BLOCKS,.5f,pitch);
    }
    private static void mode(SchoolBlock b, ServerLevel level, BlockPos root, int target) {
        var first=level.getBlockState(root);
        if (!first.is(b) || b.part(first)!=0 || !b.isComplete(level,first,root)) return;
        for (var q : b.cells(first,root)) {
            var old=level.getBlockState(q);
            if (!b.memberMatches(old,first,q,root)) return;
            var state=b.withMode(old,target);
            if (old!=state) level.setBlock(q,state,b.spec.action()==Action.SWITCH ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
    static ItemInteractionResult useItem(SchoolBlock b, ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        Action action=b.spec.action();
        if (!stack.is(Items.GLASS_BOTTLE) || (action!=Action.WATER && action!=Action.BASIN))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var root=b.anchorPos(state,pos);
        if (action==Action.WATER) {
            if (b.part(state)!=0 || b.pose(state).equals("pour")) return ItemInteractionResult.FAIL;
            var local=hit.getLocation().subtract(Vec3.atLowerCornerOf(root)).scale(16);
            var point=SurfaceGeometry.unrotate(local,state.getValue(FACING).getOpposite());
            if (SchoolCatalog.COLD_TAP.stream().noneMatch(box -> box.contains(point))) return ItemInteractionResult.FAIL;
        }
        if (level instanceof ServerLevel world) {
            if (!allowed(b,world,root,state,player) || !player.mayUseItemAt(pos,hit.getDirection(),stack)
                    || !flow(b,world,root,player)) return ItemInteractionResult.FAIL;
            var filled=PotionUtils.setPotion(new ItemStack(Items.POTION),Potions.WATER);
            player.setItemInHand(hand,ItemUtils.createFilledResult(stack,player,filled));
            sound(world,root,SoundEvents.BOTTLE_FILL,1.05f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    // No flood fill or persistent ticker. Validate the whole accessible run before changing any cell.
    private static final int MAX_TAPS=256;
    private static boolean flow(SchoolBlock b, ServerLevel level, BlockPos root, Player player) {
        var base=level.getBlockState(root);
        if (b.spec.action()==Action.WATER) {
            if (b.pose(base).equals("pour")) return false;
            mode(b,level,root,b.spec.modes().indexOf("pour"));
            level.scheduleTick(root,b,16);
            return true;
        }
        int pour=SchoolConnections.POUR;
        if (b.mode(base)>=pour) return false;
        var front=base.getValue(FACING);
        var along=front.getCounterClockWise();
        int first=0,last=0;
        for (int step=-1;step<=1;step+=2) {
            for (int i=step;;i+=step) {
                var p=root.relative(along,i);
                var s=SchoolConnections.read(level,p);
                if (s==null || !s.is(b) || b.part(s)!=0 || s.getValue(FACING)!=front || !allowed(b,level,p,s,player)) break;
                if (b.mode(s)>=pour || last-first+1>=MAX_TAPS) return false;
                if (step<0) first=i; else last=i;
            }
        }
        for (int i=first;i<=last;i++) {
            var p=root.relative(along,i);
            var s=SchoolConnections.resolve(b,level.getBlockState(p),level,p);
            int segment=b.mode(s);
            mode(b,level,p,pour+(segment<4 ? segment : 0));
            level.scheduleTick(p,b,16);
        }
        return true;
    }
    static InteractionResult use(SchoolBlock b, BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        Action action=b.spec.action();
        switch (action) {
            case SEATS -> {
                boolean high=hit.getLocation().y-pos.getY()>.6;
                Direction front=state.getValue(FACING);
                var location=net.minecraft.world.phys.Vec3.atBottomCenterOf(pos)
                        .relative(front,high ? -.25 : .25).add(0,high ? .95 : .45,0);
                return com.l1ght.samidare.block.FurnitureSeat.sitAt(level,pos,player,front,high ? 1 : 0,location);
            }
            case NONE, ROW, TILE, WATER, BARS, POST, NET, SENSOR, SATCHEL -> { return InteractionResult.PASS; }
            default -> {}
        }
        if (!(level instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        var root=b.anchorPos(state,pos);
        if (!allowed(b,world,root,state,player)) return InteractionResult.FAIL;
        var base=world.getBlockState(root);
        int now=b.mode(base);
        int next=(now+1)%b.spec.modes().size();
        boolean right=SchoolBlock.hitX(state,pos,hit.getLocation())>=8;
        SoundEvent effect=SoundEvents.LEVER_CLICK;
        switch (action) {
            case CURTAIN -> {
                if (!SchoolCurtains.toggle(b,world,pos,state,player)) return InteractionResult.FAIL;
                sound(world,pos,SoundEvents.WOOL_PLACE,1.1f);
                return InteractionResult.CONSUME;
            }
            case BASIN -> {
                if (flow(b,world,root,player)) {
                    sound(world,root,SoundEvents.BUCKET_EMPTY,1.2f);
                }
                return InteractionResult.CONSUME;
            }
            case FLUSH -> {
                if (now!=0) return InteractionResult.CONSUME;
                effect=SoundEvents.BUCKET_EMPTY;
                world.scheduleTick(root,b,22);
            }
            case SLIDE -> {
                next=now==0 ? (right ? 2 : 1) : 0;
                effect=next==0 ? SoundEvents.WOODEN_DOOR_CLOSE : SoundEvents.WOODEN_DOOR_OPEN;
            }
            case SAFETY -> {
                next=now^1;
                if ((next&1)==0 && occupied(world,root)) {
                    world.scheduleTick(root,b,10);
                    return InteractionResult.CONSUME;
                }
                if ((next&1)!=0) world.scheduleTick(root,b,50);
                effect=(next&1)==0 ? SoundEvents.IRON_DOOR_CLOSE : SoundEvents.IRON_DOOR_OPEN;
            }
            case PARTITION -> {
                // Keep the original four manual finishes on isolated panels only.
                var joined=SchoolPartitions.resolve(b,base,world,root);
                if (b.mode(joined)>=4) {
                    if (joined!=base) b.setAll(world,base,root,s -> b.memberAt(joined,b.part(s)));
                    return InteractionResult.CONSUME;
                }
                next=(b.mode(joined)+1)%4;
            }
            case STALL -> {
                int hinge=now/3*3;
                boolean inside=hit.getDirection()==state.getValue(FACING).getOpposite();
                if (now==hinge+1 && !inside) return InteractionResult.FAIL;
                next=now==hinge ? (inside && player.isShiftKeyDown() ? hinge+1 : hinge+2) : hinge;
            }
            case SWITCH -> next=now^(right && b.spec.modes().size()==4 ? 2 : 1);
            case WINDOW -> {
                // Click the fixed glass to operate the nearby sash. Do not reach
                // through a different column or toggle windows beyond player range.
                var top=root;
                for (int i=0;i<4 && SchoolConnections.sameWindow(b,base,SchoolConnections.read(world,top.above()));i++) top=top.above();
                if (SchoolConnections.sameWindow(b,base,SchoolConnections.read(world,top.above()))) return InteractionResult.PASS;
                var sash=world.getBlockState(top);
                if (!top.equals(root) && (!player.canReach(top,0) || !allowed(b,world,top,sash,player))) return InteractionResult.FAIL;
                boolean open=!SchoolConnections.ventOpen(b.mode(sash));
                mode(b,world,top,b.mode(SchoolConnections.window(b,sash,world,top,open)));
                sound(world,top,effect,open ? 1.05f : .9f);
                return InteractionResult.CONSUME;
            }
            case BOARD -> next=(now+4)%b.spec.modes().size();
            case SPEAKER -> {
                sound(world,root,SoundEvents.NOTE_BLOCK_CHIME.value(),1.4f);
                return InteractionResult.CONSUME;
            }
            case ALARM -> {
                if (now!=0) return InteractionResult.CONSUME;
                world.scheduleTick(root,b,30);
                effect=SoundEvents.BELL_BLOCK;
            }
            case LIGHT, HOOP, SCREEN -> {
                if (base.getValue(POWERED)) return InteractionResult.FAIL;
                if (action==Action.HOOP && next==0 && !clear(b,world,base,root,next)) return InteractionResult.FAIL;
            }
            default -> {}
        }
        mode(b,world,root,next);
        sound(world,root,effect,next==0 ? .9f : 1.05f);
        return InteractionResult.CONSUME;
    }
    private static boolean occupied(ServerLevel level, BlockPos root) {
        var sweep=new AABB(root).expandTowards(0,1,0).inflate(.125,0,.125);
        return !level.getEntitiesOfClass(LivingEntity.class,sweep,e -> e.isAlive() && !e.isSpectator()).isEmpty();
    }
    private static boolean clear(SchoolBlock b, ServerLevel level, BlockState state, BlockPos root, int target) {
        for (var cell : b.cells(state,root)) {
            var next=b.withMode(level.getBlockState(cell),target);
            if (!level.isUnobstructed(next,cell,net.minecraft.world.phys.shapes.CollisionContext.empty())) return false;
        }
        return true;
    }
    static void tick(SchoolBlock b, BlockState base, ServerLevel world, BlockPos root) {
        if (!b.isComplete(world,base,root)) return;
        int now=b.mode(base);
        switch (b.spec.action()) {
            case WATER, FLUSH -> mode(b,world,root,0);
            case BASIN -> {
                if (now<SchoolConnections.POUR) return;
                var dry=b.withMode(base,now-SchoolConnections.POUR);
                mode(b,world,root,b.mode(SchoolConnections.resolve(b,dry,world,root)));
            }
            case BARS -> mode(b,world,root,b.mode(SchoolConnections.resolve(b,b.withMode(base,0),world,root)));
            case SAFETY -> {
                if ((now&1)==0) return;
                if (occupied(world,root)) world.scheduleTick(root,b,10);
                else {
                    mode(b,world,root,now^1);
                    sound(world,root,SoundEvents.IRON_DOOR_CLOSE,.95f);
                }
            }
            case LIGHT, SCREEN, HOOP, ALARM, SPEAKER -> power(b,base,world,root);
            case SENSOR -> {
                if (world.hasNearbyAlivePlayer(root.getX()+.5,root.getY()-2,root.getZ()+.5,3.5)) world.scheduleTick(root,b,40);
                else mode(b,world,root,0);
            }
            default -> {}
        }
    }
    private static void power(SchoolBlock b, BlockState state, ServerLevel level, BlockPos root) {
        boolean on=false;
        for (var cell : b.cells(state,root)) {
            if (!level.hasChunksAt(cell.offset(-2,0,-2),cell.offset(2,0,2))) return;
            if (level.hasNeighborSignal(cell)) { on=true; break; }
        }
        Action action=b.spec.action();
        if (state.getValue(POWERED)==on) {
            if (action==Action.ALARM && b.mode(state)!=0) mode(b,level,root,0);
            return;
        }
        if (action==Action.LIGHT) {
            // Only a signal edge overrides a manual toggle; update each half in one write.
            final boolean powered=on;
            b.setAll(level,state,root,s -> b.withMode(s, powered ? 1 : 0).setValue(POWERED,powered));
            return;
        }
        if (action==Action.HOOP && !on && !clear(b,level,state,root,0)) {
            level.scheduleTick(root,b,10);
            return;
        }
        b.setAll(level,state,root,s -> s.cycle(POWERED));
        switch (action) {
            case SPEAKER -> { if (on) sound(level,root,SoundEvents.NOTE_BLOCK_CHIME.value(),1.4f); }
            case ALARM -> {
                if (on && b.mode(state)==0) {
                    mode(b,level,root,1);
                    sound(level,root,SoundEvents.BELL_BLOCK,1.05f);
                }
                if (b.mode(level.getBlockState(root))!=0) level.scheduleTick(root,b,30);
            }
            case SCREEN -> mode(b,level,root,on ? 2 : 0);
            case HOOP -> mode(b,level,root,on ? 1 : 0);
            default -> {}
        }
    }
    // Stagger four local reads per player. xOld can already equal x after server movement packets.
    @SubscribeEvent
    public static void motion(PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
                || ((player.tickCount + player.getId()) & 7) != 0) return;
        var level=player.serverLevel();
        var pos=player.blockPosition();
        // One loaded column, never a demand load. No BlockPos allocations on the no-lamp path.
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (chunk==null) return;
        int x=pos.getX()&15,z=pos.getZ()&15;
        for (int i=2;i<=5;i++) {
            int y=pos.getY()+i;
            if (level.isOutsideBuildHeight(y)) continue;
            var section=chunk.getSection(level.getSectionIndex(y));
            if (section.hasOnlyAir()) continue;
            var s=section.getBlockState(x,y&15,z);
            if (s.getBlock() instanceof SchoolBlock lamp && lamp.spec.action()==Action.SENSOR && lamp.mode(s)==0) {
                var q=pos.above(i);
                mode(lamp,level,q,1);
                level.scheduleTick(q,lamp,60);
            }
        }
    }
    private SchoolActions() {}
}
