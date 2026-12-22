package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.ParkAssets;
import com.l1ght.samidare.registry.ParkAssets.Form;
import com.l1ght.samidare.registry.ParkAssets.Part;
import com.l1ght.samidare.registry.ParkAssets.Rail;
import com.mojang.serialization.MapCodec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ParkAssemblyBlock extends MultiBlock {
    private final ParkAssets.Assembly spec;
    private final IntegerProperty partIndex;
    private final Form first;
    private final Form second;

    public ParkAssemblyBlock(Properties properties, ParkAssets.Assembly spec) {
        this(properties, spec, spec.forms().stream().mapToInt(form -> form.parts().size()).sum());
    }

    private ParkAssemblyBlock(Properties properties, ParkAssets.Assembly spec, int parts) {
        this(properties, spec, parts > 1 ? IntegerProperty.create("part", 0, parts - 1) : null);
    }

    private ParkAssemblyBlock(Properties properties, ParkAssets.Assembly spec, IntegerProperty partIndex) {
        super(properties, 1, 1, partIndex == null ? new Property<?>[0] : withReflection(partIndex));
        this.spec = spec;
        this.partIndex = partIndex;
        first = spec.forms().getFirst();
        second = spec.forms().size() == 2 ? spec.forms().getLast() : null;
    }

    @Override
    protected MapCodec<ParkAssemblyBlock> codec() {
        return simpleCodec(properties -> new ParkAssemblyBlock(properties, spec));
    }

    private int index(BlockState state) {
        return partIndex == null ? 0 : state.getValue(partIndex);
    }

    private Form form(BlockState state) {
        return index(state) < first.parts().size() ? first : second;
    }

    private Part part(BlockState state) {
        int index = index(state);
        return index < first.parts().size() ? first.parts().get(index) : second.parts().get(index - first.parts().size());
    }

    public String model(BlockState state) {
        return part(state).model();
    }

    @Override
    public BlockPos anchorPos(BlockState state, BlockPos pos) {
        return pos.subtract(memberOffset(state, part(state).offset(state.getValue(FACING))));
    }

    @Override
    public List<BlockPos> cells(Direction facing, BlockPos anchor) {
        return positions(first, facing, anchor);
    }

    @Override
    public List<BlockPos> cells(BlockState state, BlockPos anchor) {
        Direction facing = state.getValue(FACING);
        return form(state).parts().stream().map(part -> anchor.offset(memberOffset(state, part.offset(facing)))).toList();
    }

    private static List<BlockPos> positions(Form form, Direction facing, BlockPos anchor) {
        return form.parts().stream().map(part -> anchor.offset(part.offset(facing))).toList();
    }

    @Override
    public BlockState memberAt(BlockState state, int index) {
        if (partIndex == null) return state;
        int start = form(state) == first ? 0 : first.parts().size();
        return state.setValue(partIndex, start + index);
    }

    @Override
    public boolean memberMatches(BlockState state, BlockState group, BlockPos pos, BlockPos anchor) {
        return super.memberMatches(state, group, pos, anchor) && form(state) == form(group);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        return Shape.clipped(part(state).boxes(), state.getValue(FACING), 0, 0, 0);
    }

    @Override
    public boolean hasSupport(Level level, BlockPos anchor, Direction facing) {
        if (!spec.grounded()) return true;
        for (Part part : first.parts()) {
            if (part.y() == 0 && !support(level, anchor.offset(part.offset(facing)).below())) return false;
        }
        return true;
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (spec.grounded() && side == Direction.DOWN && part(state).y() == 0 && !support(level, neighborPos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    private static boolean support(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP, SupportType.CENTER);
    }

    @Override
    public BlockPlaceContext placementContext(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        BlockPos clicked = context.getClickedPos().relative(side.getOpposite());
        BlockState neighbor = context.getLevel().getBlockState(clicked);
        if (!(neighbor.getBlock() instanceof ParkAssemblyBlock other) || !spec.folder().equals(other.spec.folder())
                || spec.module() != other.spec.module()) return context;

        Placement placement = spec.grounded() ? meshPlacement(other, neighbor, clicked, side)
                : toriiPlacement(other, neighbor, clicked, side);
        if (placement == null) return context;
        var moved = new AssemblyContext(context, placement);
        return moved.getClickedPos().equals(placement.anchor()) ? moved : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context instanceof AssemblyContext snapped) return snapped.placement.state();
        Direction side = context.getClickedFace();
        if (first.tip() && side.getAxis().isHorizontal()) return state(first, side.getCounterClockWise());
        return super.getStateForPlacement(context);
    }

    private Placement toriiPlacement(ParkAssemblyBlock other, BlockState neighbor, BlockPos clicked, Direction side) {
        Form nearby = other.form(neighbor);
        BlockPos anchor = other.anchorPos(neighbor, clicked);
        BlockPos origin = anchor.below(nearby.anchorY());
        int module = spec.module();
        Direction facing = neighbor.getValue(FACING);

        if (side.getAxis().isVertical()) {
            int surface = origin.getY() + (side == Direction.UP ? module - 1 : 0);
            if (!spec.column() || !other.spec.column() || clicked.getY() != surface) return null;
            return new Placement(origin.relative(side, module).above(first.anchorY()), state(first, facing));
        }

        Form wanted = second != null && nearby.rail() == second.rail() ? second : first;
        if (wanted.rail() == Rail.NONE || wanted.rail() != nearby.rail() || side.getAxis() == facing.getAxis()
                || (nearby.tip() && side != facing.getCounterClockWise())) return null;
        BlockPos offset = clicked.subtract(origin);
        int across = offset.getX() * side.getStepX() + offset.getZ() * side.getStepZ();
        if (across != module / 2) return null;
        Direction front = wanted.tip() ? side.getCounterClockWise() : facing;
        return new Placement(origin.relative(side, module).above(wanted.anchorY()), state(wanted, front));
    }

    private Placement meshPlacement(ParkAssemblyBlock other, BlockState neighbor, BlockPos clicked, Direction side) {
        if (!side.getAxis().isHorizontal()) return null;
        Direction neighborFacing = neighbor.getValue(FACING);
        Rail neighborKind = other.first.rail();
        Direction front = meshPortFront(neighborKind, neighborFacing, side);
        if (front == null) return null;

        Part clickedPart = other.part(neighbor);
        if (neighborKind == Rail.MESH_STRAIGHT && clickedPart.x() != (side == neighborFacing.getClockWise() ? 1 : 0)) return null;
        BlockPos next = clicked.below(clickedPart.y()).relative(side);
        Direction port = side.getOpposite();
        Rail kind = first.rail();
        Direction facing = switch (kind) {
            case MESH_CORNER -> port == front.getClockWise() ? front.getCounterClockWise() : front;
            case MESH_BRACE -> side.getCounterClockWise();
            default -> front;
        };
        if (kind == Rail.MESH_STRAIGHT && port == facing.getClockWise()) next = next.relative(port.getOpposite());
        return new Placement(next, state(first, facing));
    }

    private static Direction meshPortFront(Rail type, Direction facing, Direction side) {
        if (type == Rail.MESH_STRAIGHT) return side.getAxis() != facing.getAxis() ? facing : null;
        if (type != Rail.MESH_CORNER) return null;
        if (side == facing.getCounterClockWise()) return facing;
        return side == facing.getOpposite() ? facing.getClockWise() : null;
    }

    private BlockState state(Form form, Direction facing) {
        BlockState state = defaultBlockState().setValue(FACING, facing);
        return partIndex == null || form == first ? state : state.setValue(partIndex, first.parts().size());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (second == null || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide() && !switchBeam(state, level, pos, player, hit.getDirection())) {
            player.sendOverlayMessage(Component.translatable("samidare.park.no_room"));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    private boolean switchBeam(BlockState state, Level level, BlockPos pos, Player player, Direction side) {
        BlockPos anchor = anchorPos(state, pos);
        if (!isComplete(level, state, anchor)) return false;
        Form old = form(state);
        Form next = old == first ? second : first;
        BlockPos target = anchor.above(next.anchorY() - old.anchorY());
        BlockState replacing = state(next, state.getValue(FACING));
        if (replacing.hasProperty(REFLECTED)) replacing = replacing.setValue(REFLECTED, reflected(state));
        var context = CollisionContext.of(player);
        var before = new LinkedHashMap<BlockPos, BlockState>();
        var after = new LinkedHashMap<BlockPos, BlockState>();
        List<BlockPos> nextCells = cells(replacing, target);
        for (int i = 0; i < nextCells.size(); i++) {
            BlockPos cell = nextCells.get(i);
            if (level.isOutsideBuildHeight(cell) || !level.hasChunkAt(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || !level.mayInteract(player, cell) || !player.mayUseItemAt(cell, side, player.getMainHandItem())) return false;
            BlockState previous = level.getBlockState(cell);
            BlockState newPart = memberAt(replacing, i);
            if ((!previous.isAir() && !memberMatches(previous, state, cell, anchor))
                    || !level.isUnobstructed(newPart, cell, context)) return false;
            before.put(cell, previous);
            after.put(cell, newPart);
        }
        for (var entry : after.entrySet()) {
            if (!level.setBlock(entry.getKey(), entry.getValue(), UPDATE_ALL)) {
                restore(level, before);
                return false;
            }
        }
        for (BlockPos cell : cells(state, anchor)) {
            if (memberMatches(level.getBlockState(cell), state, cell, anchor)) {
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            }
        }
        return true;
    }

    private static void restore(Level level, Map<BlockPos, BlockState> before) {
        // Clearing new cells can dismantle their assembly. Restore the original group last.
        before.forEach((pos, state) -> {
            if (state.isAir()) level.setBlock(pos, state, UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        });
        before.forEach((pos, state) -> {
            if (!state.isAir()) level.setBlock(pos, state, UPDATE_ALL);
        });
    }

    private record Placement(BlockPos anchor, BlockState state) {}

    private static final class AssemblyContext extends BlockPlaceContext {
        private final Placement placement;

        private AssemblyContext(BlockPlaceContext context, Placement placement) {
            super(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                    new BlockHitResult(Vec3.atCenterOf(placement.anchor()), context.getClickedFace(), placement.anchor(), false));
            this.placement = placement;
        }
    }
}
