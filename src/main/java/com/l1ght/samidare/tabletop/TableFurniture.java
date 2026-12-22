package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.block.ConnBlock;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.MultiBlock;
import com.l1ght.samidare.block.Shape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.l1ght.samidare.block.Shape.b;

final class TableFurniture {
    static Block make(Tabletop.Family f) {
        var p = com.l1ght.samidare.port.RegistryKeys.block().noOcclusion().dynamicShape().strength(f.furniture() ? 1.5f : .2f)
                .sound(f.furniture() ? SoundType.WOOD : SoundType.DECORATED_POT);
        return switch (f.kind()) {
            case "counter" -> new ConnBlock(p, b(0,13,5,16,14,16), b(1.5,0,10.5,4,13,15.5), b(12,0,10.5,14.5,13,15.5));
            case "island" -> new ConnBlock(p, b(0,15,0,16,16,16),b(0,1.5,.5,16,15,11),b(.5,0,2,15.5,1.5,10.5));
            case "cafe_table" -> new FacingBlock(p,b(0,13,0,16,14,16),b(6.5,1,6.5,9.5,13,9.5),b(2.5,0,2.5,13.5,1,13.5));
            case "studio" -> new Bench(p);
            case "fuzukue", "lp" -> new Cabinet(p, f);
            default -> new Small(p, f);
        };
    }
    static final class Small extends FacingBlock {
        Small(Properties p, Tabletop.Family f) { super(p, SurfacePiece.bounds(f.view(0))); }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (player instanceof net.minecraft.server.level.ServerPlayer server) SurfaceActions.standalone(server,pos,state,hit);
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
    /** The east half is the multi-block origin. Never seal off the shared paper shelf. */
    private static final class Bench extends MultiBlock {
        Bench(Properties p) { super(p, 2, 1); }
        @Override protected VoxelShape computeShape(BlockState s) {
            boolean east = colOf(s)==0;
            double leg = east ? 14 : .5;
            return Shape.of(new double[][] {b(0,14,0,16,15,16),b(leg,0,1.5,leg+1.5,14,3),b(leg,0,13,leg+1.5,14,14.5),
                    b(east?1:2.5,10,3,east?13.5:15,10.5,13)}, s.getValue(FACING),0,0);
        }
    }
    private static final class Cabinet extends FacingBlock {
        private final boolean shelf;
        private final double drawer;
        Cabinet(Properties p, Tabletop.Family f) {
            super(p);
            shelf = f.kind().equals("lp");
            drawer = f.id().endsWith("_left") ? 8 : 2.5;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.OPEN,false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
            super.createBlockStateDefinition(builder); builder.add(BlockStateProperties.OPEN);
        }
        @Override protected double[][] boxes(BlockState s) {
            if (shelf) return new double[][]{b(0,1,0,16,12,16),b(1,0,1,15,1,15)};
            return new double[][]{b(0,6,2,16,7,14),b(1,0,3,2,6,13),b(14,0,3,15,6,13),b(2,3.5,11,14,5.5,12),
                    b(drawer,3.5,s.getValue(BlockStateProperties.OPEN)?0:2.5,drawer+5.5,6,11)};
        }
        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !level.mayInteract(player,pos)) return InteractionResult.PASS;
            Direction face = state.getValue(FACING);
            Vec3 local = SurfaceGeometry.unrotate(hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)).scale(16), face);
            if (shelf ? local.y >= 11 || local.z > 1 : local.x < drawer || local.x > drawer+5.5 || local.y > 6.01 || local.y < 3.5 || local.z>3.6)
                return InteractionResult.PASS;
            if (!shelf && !state.getValue(BlockStateProperties.OPEN) && !level.isEmptyBlock(pos.relative(face))) return InteractionResult.FAIL;
            if (!level.isClientSide()) level.setBlockAndUpdate(pos, state.cycle(BlockStateProperties.OPEN));
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
    private TableFurniture() {}
}
