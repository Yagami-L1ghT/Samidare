package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.registry.SamidareContent;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

public class TrainPlacer extends Item {
    private final String key;

    public TrainPlacer(Properties properties, String key) {
        super(properties.stacksTo(1));
        this.key = key;
    }

    public static void init() {
        for (String key : new String[]{"enoden2000", "n700s"}) {
            String id = "train_placer_" + key;
            var item = SamidareContent.ITEMS.register(id, () -> new TrainPlacer(new Properties(), key));
            SamidareContent.ITEMS_BY_ID.put(id, item);
            SamidareContent.TAB_ITEMS.get("rail_trams").add(item);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        var level = ctx.getLevel();
        var pos = ctx.getClickedPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TrackBlock)) return InteractionResult.PASS;
        TrackShape shape = state.getValue(TrackBlock.SHAPE);
        Direction.Axis axis = shape == TrackShape.ZO ? Direction.Axis.Z : shape == TrackShape.XO ? Direction.Axis.X : null;
        var player = ctx.getPlayer();
        if (axis == null) {
            if (player != null) player.displayClientMessage(Component.translatable("item.samidare.train_placer.straight"), true);
            return InteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        var template = server.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, "train_" + key)).orElse(null);
        if (template == null) return InteractionResult.FAIL;
        Direction look = ctx.getHorizontalDirection();
        if (look.getAxis() != axis) look = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        Rotation rot = switch (look) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        var settings = new StructurePlaceSettings().setRotation(rot).setRotationPivot(new BlockPos(1, 0, 0));
        BlockPos origin = pos.above().offset(-1, 0, 0);
        var box = template.getBoundingBox(settings, origin);
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(p).canBeReplaced()) {
                if (player != null) player.displayClientMessage(Component.translatable("item.samidare.train_placer.blocked"), true);
                return InteractionResult.FAIL;
            }
        }
        template.placeInWorld(server, origin, origin, settings, server.random, Block.UPDATE_ALL);
        level.addFreshEntity(new SuperGlueEntity(level, AABB.of(box)));
        if (player != null && !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
