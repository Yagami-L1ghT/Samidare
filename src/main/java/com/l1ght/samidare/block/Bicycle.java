package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A static, diagonally parkable cycle. The only entity is an occupied saddle. */
public final class Bicycle extends ParkedTwoWheeler {
    // Persisted rack values: 0 is vacant. Never renumber the entries.
    public static final List<String> IDS = List.of("mamachari", "school_city_cycle", "assist_city_cycle", "family_assist_cycle");
    final int type;
    private static final double[] SEAT_HEIGHT = {14,14.75,14.125,13.125};
    private static final double[] SEAT_Z = {17,17.25,16.75,16.625};

    public Bicycle(Properties properties, String id) {
        super(properties, CELL);
        type = IDS.indexOf(id) + 1;
        if (type == 0) throw new IllegalArgumentException(id);
    }

    // Narrow tyres, wider controls and basket; keep the space either side of the wheels free.
    @Override protected VoxelShape computeShape(BlockState s) {
        int cell = s.getValue(CELL);
        var boxes = new ArrayList<double[]>();
        double tyre = type == 4 ? 1.35 : .875;
        double rear = type == 3 ? 30.25 : type == 4 ? 28.5 : 29;
        add(boxes,cell,tyre,0,1,10,11);
        add(boxes,cell,tyre,0,rear-10,10,rear);
        add(boxes,cell,2.25,3,9,9,rear-5);
        add(boxes,cell,3.5,10,1,16,8);
        add(boxes,cell,3.85,12,8,16,11);
        add(boxes,cell,2,8,14,SEAT_HEIGHT[type-1],19);
        add(boxes,cell,2.3,9,19,type==4 ? 16 : 11,rear-1);
        return clipped(s, boxes);
    }
    static InteractionResult ring(Level level, BlockPos pos) {
        if (!level.isClientSide()) level.playSound(null,pos,SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS,.46f,1.85f);
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var root = anchorPos(state,pos);
        if (!isComplete(level,state,root)) return InteractionResult.FAIL;
        Direction facing = state.getValue(FACING);
        Vec3 centre = centre(state, root);
        Vec3 forward = forward(state);
        if (player.isShiftKeyDown() || hit.getLocation().subtract(centre).dot(forward) > .16) return ring(level,pos);
        var location = centre.add(forward.scale(1-SEAT_Z[type-1]/16)).add(0,SEAT_HEIGHT[type-1]/16,0);
        return FurnitureSeat.sitAt(level,root,player,facing,0,location);
    }

    /** Use the same vanilla use packet and preview yaw as the rest of the building tools. */
    public static final class Item extends MultiBlockItem {
        private final Bicycle bike;
        public Item(Bicycle bike) { super(bike); this.bike=bike; }
        @Override public InteractionResult useOn(UseOnContext c) {
            var player=c.getPlayer();
            if (player == null) return super.useOn(c);
            var dock=BicycleRack.target(c.getLevel(),c.getClickedPos(),c.getClickLocation());
            if (dock != null) return dock.park(player,c.getItemInHand(),bike.type);
            return super.useOn(c);
        }
        @Override public Plan preview(Player player, InteractionHand hand, BlockHitResult hit, Direction look, boolean diagonal) {
            var dock=BicycleRack.target(player.level(),hit.getBlockPos(),hit.getLocation());
            if (dock != null) return dock.preview(player,player.getItemInHand(hand),bike.type);
            return super.preview(player,hand,hit,look,diagonal);
        }
    }
}
