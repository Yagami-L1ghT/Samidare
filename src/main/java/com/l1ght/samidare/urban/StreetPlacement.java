package com.l1ght.samidare.urban;

import com.l1ght.samidare.block.MultiBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

record StreetPlacement(BlockPos pos, BlockState state) {
    static final class Item extends MultiBlockItem {
        private final StreetBlock block;

        Item(StreetBlock block) {
            super(block);
            this.block = block;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            return block.superseded()
                    ? UrbanBlock.useReplacement(context, block.successorItem()) : super.useOn(context);
        }

        @Override
        public InteractionResult place(BlockPlaceContext context) {
            if (block.superseded()) return UrbanBlock.useReplacement(context, block.successorItem());
            return super.place(context);
        }

        @Override
        protected BlockPlaceContext prepare(BlockPlaceContext context) {
            var placement = UtilityStay.handles(block.id()) ? UtilityStay.snap(block, context)
                    : ExteriorAccess.snap(block, context);
            if (placement == null) return context;
            var snapped = new Context(context, placement);
            return snapped.getClickedPos().equals(placement.pos()) ? snapped : null;
        }
    }

    static final class Context extends BlockPlaceContext {
        final BlockState state;

        Context(BlockPlaceContext original, StreetPlacement placement) {
            super(original.getLevel(), original.getPlayer(), original.getHand(), original.getItemInHand(),
                    new BlockHitResult(original.getClickLocation(), original.getClickedFace(), placement.pos(), original.isInside()));
            state = placement.state();
        }
    }
}
