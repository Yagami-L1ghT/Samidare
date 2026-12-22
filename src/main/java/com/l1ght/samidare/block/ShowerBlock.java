package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class ShowerBlock extends UsableFurnitureBlock.Appliance implements EntityBlock, com.l1ght.samidare.platform.Removal261 {
    private static final double CX = 8, CY = 12.18, CZ = 11.35, SPRAY_RADIUS = .94;

    public ShowerBlock(Properties properties, double[]... boxes) {
        super(properties, "water", boxes);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() && state.getValue(BlockStateProperties.LIT) ? (l, p, s, be) -> spray(l, p, s) : null;
    }

    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moved) {
        super.onPlace(state,level,pos,old,moved);
        if (!old.is(this) || old.getValue(BlockStateProperties.LIT)!=state.getValue(BlockStateProperties.LIT)) refresh(level,pos);
    }
    @Override public void samidare$removed(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved) {
        if (!next.is(this))refresh(level,pos);
    }
    private static void refresh(Level level,BlockPos pos) {
        if (level.isClientSide())return;
        for(int i=1;i<=3;i++) {
            var q=pos.below(i);var below=level.getBlockState(q);
            if(below.getBlock() instanceof com.l1ght.samidare.home.HomeBlock home && home.id.equals("bath_wash_floor"))level.scheduleTick(q,home,1);
            if(!below.isAir())break;
        }
    }
    private static void spray(Level level, BlockPos pos, BlockState state) {
        var random = level.getRandom();
        int turns = Shape.rotY(state.getValue(FACING)) / 90;
        for (int i = 0; i < 4; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = Math.sqrt(random.nextDouble()) * SPRAY_RADIUS;
            double x = CX + radius * Math.cos(angle), z = CZ + radius * Math.sin(angle);
            for (int t = 0; t < turns; t++) {
                double old = x;
                x = 16 - z;
                z = old;
            }
            level.addParticle(ParticleTypes.FALLING_WATER, pos.getX() + x / 16, pos.getY() + CY / 16, pos.getZ() + z / 16, 0, 0, 0);
        }
    }

    public static final class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.SHOWER_BE.get(), pos, state);
        }
    }
}
