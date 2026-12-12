package com.l1ght.samidare.item;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.RailBogeyBlock;
import com.l1ght.samidare.city.mixin.StructureTemplatePaletteAccess;
import com.l1ght.samidare.compat.create.CreateCompat;
import com.l1ght.samidare.registry.SamidareContent;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

public final class TrainPlacer extends Item {
    private static final BlockPos PIVOT = new BlockPos(1, 0, 0);
    private static final String MESSAGE = "item.samidare.train_placer.";
    private static final Set<String> SCENIC_STRAIGHTS = Set.of(
            "rail_ballast_track", "rail_crossing_panel", "tram_grooved_rail_straight", "tram_level_crossing_track");
    private final String key;

    public TrainPlacer(Properties properties, String key) {
        super(properties.stacksTo(1));
        this.key = key;
    }

    public static void register() {
        for (String key : List.of("enoden2000", "toden", "hiroden", "hankai", "s0", "n700s")) {
            String id = "train_placer_" + key;
            var item = SamidareContent.ITEMS.register(id, () -> new TrainPlacer(new Properties(), key));
            SamidareContent.ITEMS_BY_ID.put(id, item);
            SamidareContent.TAB_ITEMS.get("rail_trams").add(item);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flags) {
        lines.add(Component.translatable(MESSAGE + "instructions"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) player.displayClientMessage(Component.translatable(MESSAGE + "instructions"), true);
        return InteractionResultHolder.fail(player.getItemInHand(hand));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var player = context.getPlayer();
        boolean createTrack = ModList.get().isLoaded("create") && CreateCompat.isTrack(state);
        Direction.Axis axis = null;
        if (createTrack) {
            axis = CreateCompat.trackAxis(state);
        } else if (state.getBlock() instanceof BaseRailBlock rail) {
            RailShape shape = rail.getRailDirection(state, level, pos, null);
            if (shape == RailShape.NORTH_SOUTH) axis = Direction.Axis.Z;
            if (shape == RailShape.EAST_WEST) axis = Direction.Axis.X;
        } else {
            var blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (Samidare.MOD_ID.equals(blockId.getNamespace()) && SCENIC_STRAIGHTS.contains(blockId.getPath())
                    && state.hasProperty(FacingBlock.FACING)) axis = state.getValue(FacingBlock.FACING).getAxis();
        }
        if ((createTrack || state.getBlock() instanceof BaseRailBlock) && axis == null) return fail(context, "straight");
        if (axis == null && context.getClickedFace() != Direction.UP) return fail(context, "instructions");

        Direction direction = context.getHorizontalDirection();
        if (axis != null && direction.getAxis() != axis) {
            direction = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        }
        Rotation rotation = switch (direction) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        String templateId = (createTrack ? "train_" : "static_train_") + key;
        var template = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, templateId)).orElse(null);
        if (template == null) return fail(context, "missing");
        var settings = new StructurePlaceSettings().setRotation(rotation).setRotationPivot(PIVOT).setIgnoreEntities(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        BlockPos origin = pos.above().subtract(PIVOT);
        var bounds = template.getBoundingBox(settings, origin);
        var volume = AABB.of(bounds);
        var palettes = ((StructureTemplatePaletteAccess) template).samidare$palettes();
        if (palettes.isEmpty()) return fail(context, "missing");
        var parts = settings.getRandomPalette(palettes, origin).blocks();
        for (var part : parts) {
            if (part.state().isAir() || part.state().is(Blocks.STRUCTURE_VOID) || part.state().is(Blocks.STRUCTURE_BLOCK)) continue;
            BlockPos cell = origin.offset(StructureTemplate.calculateRelativePosition(settings, part.pos()));
            if (!level.isInWorldBounds(cell) || !level.hasChunkAt(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || player != null && (!level.mayInteract(player, cell)
                    || !player.mayUseItemAt(cell, context.getClickedFace(), context.getItemInHand()))) return fail(context, "outside", cell.toShortString());
            if (!level.getBlockState(cell).canBeReplaced() || !level.getFluidState(cell).isEmpty()) {
                return fail(context, "blocked", cell.toShortString());
            }
            if (player != null && player.getBoundingBox().intersects(new AABB(cell))) {
                var placed = part.state().rotate(level, cell, rotation);
                for (var shape : placed.getCollisionShape(level, cell).toAabbs()) {
                    if (player.getBoundingBox().intersects(shape.move(cell))) return fail(context, "step_back");
                }
            }
        }
        if (!template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_ALL)) return fail(context, "missing");
        int mount = createTrack ? 3 : RailBogeyBlock.mountOn(state);
        for (BlockPos cell : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.minY(), bounds.maxZ())) {
            var part = level.getBlockState(cell);
            if (!part.hasProperty(RailBogeyBlock.FLOOR)) continue;
            var mounted = RailBogeyBlock.matchCarFloor(part, level, cell);
            if (mount != 0 && part.getBlock() instanceof RailBogeyBlock) {
                mounted = mounted.setValue(RailBogeyBlock.MOUNT, mount);
            }
            if (mounted != part) level.setBlock(cell, mounted, Block.UPDATE_CLIENTS);
            if (createTrack) CreateCompat.initializeBogeyStyle(level, cell, mounted);
        }
        if (createTrack) CreateCompat.glueTrain(level, volume, direction.getAxis());
        if (player != null) {
            if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
            player.displayClientMessage(Component.translatable(MESSAGE + "placed"), true);
        }
        return InteractionResult.CONSUME;
    }

    private static InteractionResult fail(UseOnContext context, String reason, Object... args) {
        if (context.getPlayer() != null) context.getPlayer().displayClientMessage(Component.translatable(MESSAGE + reason, args), true);
        return InteractionResult.FAIL;
    }
}
