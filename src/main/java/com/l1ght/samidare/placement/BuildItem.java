package com.l1ght.samidare.placement;

import com.l1ght.samidare.home.HomeBlock;
import com.l1ght.samidare.home.ToolRail;
import com.l1ght.samidare.tabletop.SurfaceActions;
import com.l1ght.samidare.tabletop.HomeSurfaces;
import com.l1ght.samidare.tabletop.SurfacePiece;
import com.l1ght.samidare.tabletop.SurfaceTarget;
import com.l1ght.samidare.tabletop.Tabletop;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Only Samidare construction items opt in. There is no fake world and no speculative setBlock. */
public class BuildItem extends BlockItem {
    public record Cell(BlockPos pos, BlockState state, SurfacePiece insert, boolean diagonal) {
        public Cell(BlockPos pos, BlockState state, SurfacePiece insert) { this(pos,state,insert,false); }
        public Cell(BlockPos pos, BlockState state) { this(pos,state,null); }
        public Cell { pos = pos.immutable(); }
    }
    public record Plan(List<Cell> cells, Vec3 offset, boolean valid) {
        public static Plan single(BlockPos pos, BlockState state, boolean valid) {
            return new Plan(List.of(new Cell(pos, state)), Vec3.ZERO, valid);
        }
    }

    public BuildItem(Block block) { super(block, com.l1ght.samidare.port.RegistryKeys.item().useBlockDescriptionPrefix()); }

    // Ordinary BlockItems are never opted in by registry namespace alone.
    public boolean supportsPreview() {
        var state = getBlock().defaultBlockState();
        var id = Tabletop.id(state);
        return getBlock() instanceof DoorBlock || state.is(Tabletop.PLACEABLES) && Tabletop.PROPS.contains(id)
                || id.equals("cleaning_mop") || id.equals("school_satchel");
    }

    /** Snap BEFORE the replaceability check, just as on an actual click. */
    protected BlockPlaceContext prepare(BlockPlaceContext context) { return context; }

    @Override public InteractionResult place(BlockPlaceContext original) {
        var player = original.getPlayer();
        var context = player == null ? original : PlacementTurn.orient(original,
                PlacementTurn.look(player, original.getHand(), original.getClickLocation()));
        var prepared = prepare(context);
        return prepared == null ? InteractionResult.FAIL : super.place(prepared);
    }

    public Plan preview(Player player, InteractionHand hand, BlockHitResult hit, Direction look) {
        return preview(player,hand,hit,look,false);
    }
    public Plan preview(Player player, InteractionHand hand, BlockHitResult hit, Direction look, boolean diagonal) {
        if (!supportsPreview()) return null;
        var level = player.level();
        var stack = player.getItemInHand(hand);
        var support = hit.getBlockPos();
        if (!level.hasChunkAt(support)) return null;
        var base = level.getBlockState(support);
        var state = getBlock().defaultBlockState();
        String id = Tabletop.id(state);
        if (base.getBlock() instanceof HomeBlock b && b.id.equals(ToolRail.ID)) {
            var hanging = ToolRail.preview(b, base, player, hit, stack);
            if (hanging != null) return hanging;
        }
        boolean mount = HomeSurfaces.mount(base,id);
        if (Tabletop.isTable(base) && (mount || (hit.getDirection() == Direction.UP || hit instanceof SurfaceTarget)
                && state.is(Tabletop.PLACEABLES) && Tabletop.isSmall(id))) {
            var decor = SurfaceActions.decoration(player, hand, hit, base, id, look, diagonal);
            var piece = decor.piece();
            if (state.hasProperty(HorizontalDirectionalBlock.FACING)) state = state.setValue(HorizontalDirectionalBlock.FACING, piece.facing());
            if (mount) return new Plan(List.of(new Cell(support,state,piece)),
                    new Vec3((piece.x()-16)/32d,(decor.height()-piece.base())/16d,(piece.z()-16)/32d),decor.valid());
            return new Plan(List.of(new Cell(support, state, null, piece.diagonal())),
                    new Vec3((piece.x() - 16) / 32d, decor.height() / 16d, (piece.z() - 16) / 32d), decor.valid());
        }
        // TabletopClient consumes a hit on an existing prop. Show a blocked device over the
        // supporting table instead of silently projecting it on an unrelated side face.
        boolean occupied = hit instanceof SurfaceTarget;
        if (occupied && !Tabletop.isDevice(state)) return null;
        if (occupied) hit = hit.withDirection(Direction.UP);
        var raw = PlacementTurn.orient(new BlockPlaceContext(player, hand, stack, hit), look);
        var initial = prepare(raw);
        var adjusted = initial == null ? null : updatePlacementContext(initial);
        var context = adjusted == null ? raw : adjusted;
        var pos = context.getClickedPos();
        boolean usable = adjusted != null && level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos);
        var placed = usable ? getBlock().getStateForPlacement(context) : null;
        if (placed != null && getBlock() instanceof com.l1ght.samidare.block.ParkedTwoWheeler)
            placed = com.l1ght.samidare.block.ParkedTwoWheeler.orient(placed,diagonal);
        boolean valid = !occupied && placed != null && initial.canPlace() && getBlock().isEnabled(level.enabledFeatures())
                && level.getWorldBorder().isWithinBounds(support) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(player, support) && player.mayUseItemAt(pos, context.getClickedFace(), stack)
                && !player.getCooldowns().isOnCooldown(stack) && canPlace(context, placed);
        if (placed != null) state = placed;
        else if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            state = state.setValue(HorizontalDirectionalBlock.FACING, getBlock() instanceof DoorBlock ? look : look.getOpposite());
        }
        if (valid && Tabletop.isDevice(state) && Tabletop.isTable(base) && hit.getDirection() == Direction.UP) {
            valid = SurfaceActions.deviceFits(player, support, base, state, stack);
        }
        var plan = cells(context, state, valid);
        if (plan.cells().isEmpty() || plan.cells().size() < 2 && !Tabletop.isDevice(state)
                && !(state.is(Tabletop.PLACEABLES) && Tabletop.isSmall(id))) return null;
        var props = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        if (props.isEmpty()) return plan;
        // BlockItem applies the stack's state component to the anchor, after placeBlock.
        var updated = new java.util.ArrayList<>(plan.cells());
        for (int i = 0; i < updated.size(); i++) {
            var part = updated.get(i);
            if (pos.equals(part.pos())) updated.set(i, new Cell(pos, props.apply(part.state())));
        }
        return new Plan(List.copyOf(updated), plan.offset(), plan.valid());
    }

    protected Plan cells(BlockPlaceContext context, BlockState state, boolean valid) {
        var pos = context.getClickedPos();
        valid = valid && !SurfaceActions.overlaps(context.getLevel(), pos, state);
        if (getBlock() instanceof DoorBlock) {
            var upper = state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
            return new Plan(List.of(new Cell(pos, state), new Cell(pos.above(), upper)), Vec3.ZERO, valid);
        }
        return Plan.single(pos, state, valid);
    }
}
