package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RoadSignBlock extends FacingBlock {
    public enum Mount implements Props.Named {
        OUTER(2), CENTER(8.6), POLE(6.5), INNER(16), SIGNAL_POLE(6.5), STREET_POLE(6.75);

        private final double rear;

        Mount(double rear) {
            this.rear = rear;
        }

        public String mastId() {
            return switch (this) {
                case SIGNAL_POLE -> "road_signal_pole";
                case STREET_POLE -> "street_light_pole";
                default -> null;
            };
        }
    }

    public static final EnumProperty<Mount> MOUNT = EnumProperty.create("mount", Mount.class);
    private final boolean sideArm;

    public RoadSignBlock(Properties properties, boolean sideArm, double[]... boxes) {
        super(properties, boxes);
        this.sideArm = sideArm;
        registerDefaultState(defaultBlockState().setValue(MOUNT, Mount.OUTER));
    }

    public static boolean handles(String id, String family) {
        return family.equals("sign/sign_road") && !id.endsWith("_pole") || id.equals("road_sign_no_parking_mount");
    }

    public static double translation(String id, Mount mount) {
        return mount.rear - (id.equals("road_sign_no_parking_mount") ? 8.6 : 16);
    }

    public static String modelName(String id, Mount mount) {
        return translation(id, mount) == 0 && mount.mastId() == null ? id : id + "_depth_" + mount.getSerializedName();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOUNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        var face = context.getClickedFace();
        if (face.getAxis().isVertical()) return state;
        if (context.replacingClickedOnBlock()
                && context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof SignalMountBlock.Pole pole) {
            return state.setValue(FACING, face).setValue(MOUNT, pole.streetLight ? Mount.STREET_POLE : Mount.SIGNAL_POLE);
        }
        return state.setValue(FACING, face);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.mayBuild() || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        Mount mount = state.getValue(MOUNT);
        String mast = mount.mastId();
        if (mast != null && !player.isCreative()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            BlockState next = switch (mount) {
                case OUTER -> state.setValue(MOUNT, Mount.CENTER);
                case CENTER -> state.setValue(MOUNT, Mount.POLE);
                case POLE -> state.setValue(MOUNT, Mount.INNER);
                case INNER -> state.setValue(MOUNT, Mount.OUTER);
                case SIGNAL_POLE, STREET_POLE -> SamidareContent.BLOCKS_BY_ID.get(mast).get().defaultBlockState()
                        .setValue(FACING, state.getValue(FACING));
            };
            level.setBlockAndUpdate(pos, next);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected VoxelShape computeShape(BlockState state) {
        Mount mount = state.getValue(MOUNT);
        double dz = mount.rear - (sideArm ? 8.6 : 16);
        List<double[]> pieces = new ArrayList<>(4);
        for (double[] box : boxes) {
            pieces.add(Shape.b(box[0], box[1], box[2] + dz, box[3], box[4], box[5] + dz));
        }
        if (sideArm && mount.mastId() == null) {
            for (double y : new double[]{3.5, 11.5}) {
                pieces.add(Shape.b(8.8, y, 7.4 + dz, 21.8, y + 1, 8.6 + dz));
                pieces.add(Shape.b(21.4, y - .2, 5.4 + dz, 26.6, y + 1.2, 10.6 + dz));
            }
        }
        if (mount.mastId() != null) pieces.addAll(List.of(SignalMountBlock.poleBoxes(mount == Mount.STREET_POLE)));
        return Shape.unclipped(pieces.toArray(double[][]::new), state.getValue(FACING));
    }
}
