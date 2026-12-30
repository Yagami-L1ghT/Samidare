package com.l1ght.samidare.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Parked scenery, not a vehicle entity or an inventory. Only the mail bike owns parcel states. */
public final class Motorcycle extends ParkedTwoWheeler {
    public static final String POSTAL = "postal_motorcycle";
    public static final List<String> IDS = List.of("retro_scooter", "electric_scooter", "underbone_motorcycle", POSTAL);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty MAIL = BooleanProperty.create("mail");

    private record Profile(double wheel, double front, double rear, double saddleY, double saddleZ) {}
    private final Profile profile;
    private final boolean postal;

    public Motorcycle(Properties properties, String id) {
        super(properties.lightLevel(Motorcycle::light), POSTAL.equals(id)
                ? new Property<?>[]{CELL, LIT, OPEN, MAIL} : new Property<?>[]{CELL, LIT});
        postal = POSTAL.equals(id);
        profile = switch (id) {
            case "retro_scooter" -> new Profile(3.5, 4.65, 24, 12.75, 20);
            case "electric_scooter" -> new Profile(3.75, 5.125, 23.5, 12.8, 20);
            case "underbone_motorcycle" -> new Profile(4.75, 5.35, 25, 13.5, 19.75);
            case POSTAL -> new Profile(4.25, 5.5, 24.75, 13.64, 19);
            default -> throw new IllegalArgumentException(id);
        };
        var parked = defaultBlockState().setValue(LIT, false);
        registerDefaultState(postal ? parked.setValue(OPEN, false).setValue(MAIL, true) : parked);
    }

    private static int light(BlockState state) {
        if (!state.getValue(LIT)) return 0;
        return switch (state.getValue(CELL)) {
            case 0, 2 -> 10;
            case 1, 5 -> 3;
            default -> 0;
        };
    }

    @Override protected BlockState shapeKey(BlockState s) {
        return defaultBlockState().setValue(FACING, s.getValue(FACING)).setValue(CELL, s.getValue(CELL));
    }

    @Override protected VoxelShape computeShape(BlockState state) {
        int cell = state.getValue(CELL);
        var boxes = new ArrayList<double[]>();
        double r = profile.wheel;
        add(boxes, cell, 1.1, 0, profile.front - r, r * 2, profile.front + r);
        add(boxes, cell, 1.2, 0, profile.rear - r, r * 2, profile.rear + r);
        add(boxes, cell, 2.5, 3, 8, 6.5, 23);
        add(boxes, cell, 2.8, 5, 6, 14, 11);
        add(boxes, cell, 5.5, 14, 7, 16, 11);
        add(boxes, cell, 3.35, 5.5, 16, profile.saddleY, r < 4 ? 27 : 23);
        if (r >= 4) add(boxes, cell, 2.5, 8, 23, 11.75, 30.75);
        if (postal) {
            add(boxes, cell, 3.25, 9, 1, 16, 7);
            add(boxes, cell, 4.25, 11.75, 24, 16, 31.25);
        }
        return clipped(state, boxes);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        var root = anchorPos(state, pos);
        if (!isComplete(level, state, root)) return InteractionResult.FAIL;
        Vec3 centre = centre(state, root), forward = forward(state);
        double z = 16 * (1 - hit.getLocation().subtract(centre).dot(forward));
        if (postal && z >= 23.5 && hit.getLocation().y - root.getY() >= .68) {
            if (player.isShiftKeyDown()) return toggle(level, pos, state, player, MAIL, SoundEvents.BOOK_PAGE_TURN);
            return toggle(level, pos, state, player, OPEN,
                    state.getValue(OPEN) ? SoundEvents.BARREL_CLOSE : SoundEvents.BARREL_OPEN);
        }
        if (z < 13) return toggle(level, pos, state, player, LIT, SoundEvents.LEVER_CLICK);
        Vec3 seat = centre.add(forward.scale(1 - profile.saddleZ / 16)).add(0, profile.saddleY / 16, 0);
        return FurnitureSeat.sitAt(level, root, player, state.getValue(FACING), 0, seat);
    }

    private InteractionResult toggle(Level level, BlockPos pos, BlockState state, Player player,
                                     BooleanProperty key, SoundEvent sound) {
        if (!player.mayBuild()) return InteractionResult.FAIL;
        if (!level.isClientSide()) {
            for (var part : cells(state, anchorPos(state, pos))) {
                if (!level.mayInteract(player, part)) return InteractionResult.FAIL;
            }
            boolean next = !state.getValue(key);
            setAll(level, state, pos, s -> s.setValue(key, next));
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .48f, next ? 1.18f : .96f);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    /** Never reinterpret a narrow bicycle slot as a motorcycle stand, even when sneaking. */
    public static final class Item extends MultiBlockItem {
        public Item(Motorcycle bike) { super(bike); }
        @Override public InteractionResult useOn(UseOnContext c) {
            if (BicycleRack.target(c.getLevel(), c.getClickedPos(), c.getClickLocation()) != null)
                return InteractionResult.FAIL;
            return super.useOn(c);
        }
        @Override public Plan preview(Player player, InteractionHand hand, BlockHitResult hit, Direction look, boolean diagonal) {
            var plan = super.preview(player, hand, hit, look, diagonal);
            if (plan != null && plan.valid() && BicycleRack.target(player.level(), hit.getBlockPos(), hit.getLocation()) != null)
                return new Plan(plan.cells(), plan.offset(), false);
            return plan;
        }
    }
}
