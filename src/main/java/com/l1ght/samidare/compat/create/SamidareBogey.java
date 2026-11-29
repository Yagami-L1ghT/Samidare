package com.l1ght.samidare.compat.create;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.block.RailBogeyBlock;
import com.l1ght.samidare.registry.SamidareContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllBogeyStyles;
import com.simibubi.create.content.trains.bogey.AbstractBogeyBlockEntity;
import com.simibubi.create.content.trains.bogey.BogeyRenderer;
import com.simibubi.create.content.trains.bogey.BogeySizes;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.content.trains.bogey.BogeyVisual;
import com.simibubi.create.content.trains.bogey.BogeyVisualizer;
import com.simibubi.create.content.trains.bogey.StandardBogeyBlock;
import com.simibubi.create.foundation.render.SpecialModels;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public final class SamidareBogey {
    public static final Map<String, DeferredBlock<Low>> BLOCKS = new LinkedHashMap<>();
    public static final Map<String, BogeyStyle> STYLES = new LinkedHashMap<>();
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 12, 16);
    private static final float WHEEL_Y = .73f;

    private SamidareBogey() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, path);
    }

    public static void init(IEventBus modBus) {
        for (String key : new String[]{"enoden", "n700s"}) {
            String bid = "bogey_" + key;
            DeferredBlock<Low> block = SamidareContent.BLOCKS.register(bid, () -> new Low(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.METAL).strength(2f, 6f).sound(net.minecraft.world.level.block.SoundType.NETHERITE_BLOCK).noOcclusion(), key));
            BLOCKS.put(key, block);
            var item = SamidareContent.ITEMS.register(bid, () -> new BlockItem(block.get(), new Item.Properties()) {
                @Override
                protected BlockState getPlacementState(BlockPlaceContext context) {
                    if (CreateCompat.isTrack(context.getLevel().getBlockState(context.getClickedPos().below()))) {
                        return super.getPlacementState(context);
                    }
                    var stationary = SamidareContent.BLOCKS_BY_ID.get(bid + "_static").get().getStateForPlacement(context);
                    return canPlace(context, stationary) ? stationary : null;
                }
            });
            SamidareContent.ITEMS_BY_ID.put(bid, item);
            SamidareContent.TAB_ITEMS.get("rail_trams").add(item);
            STYLES.put(key, new BogeyStyle.Builder(id(key), AllBogeyStyles.STANDARD_CYCLE_GROUP)
                    .displayName(Component.translatable("create.bogey.style." + key).withStyle(ChatFormatting.GRAY))
                    .size(BogeySizes.SMALL, () -> block.get(), () -> () -> new BogeyStyle.SizeRenderer(new Renderer(key), new Visualizer(key)))
                    .build());
        }
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> e.modify(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE,
                        ResourceLocation.fromNamespaceAndPath("create", "bogey")),
                BLOCKS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)));
    }

    public static void applyStyle(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AbstractBogeyBlockEntity be
                && be.getBlockState().getBlock() instanceof Low bogey && be.getStyle() == AllBogeyStyles.STANDARD) {
            be.setBogeyStyle(bogey.getDefaultStyle());
        }
    }

    public static class Low extends StandardBogeyBlock {
        private final String key;

        public Low(Properties properties, String key) {
            super(properties, BogeySizes.SMALL);
            this.key = key;
        }

        @Override
        public BogeyStyle getDefaultStyle() {
            return STYLES.get(key);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(RailBogeyBlock.MOUNT, RailBogeyBlock.FLOOR);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return state.getValue(RailBogeyBlock.FLOOR) == RailBogeyBlock.Floor.NONE ? RenderShape.INVISIBLE : RenderShape.MODEL;
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            var state = defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis());
            return RailBogeyBlock.matchCarFloor(state, ctx.getLevel(), ctx.getClickedPos());
        }

        @Override
        public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                      BlockPos pos, BlockPos neighborPos) {
            var updated = super.updateShape(state, side, neighbor, level, pos, neighborPos);
            return side.getAxis().isHorizontal() ? RailBogeyBlock.matchCarFloor(updated, level, pos) : updated;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (!level.isClientSide) applyStyle(level, pos);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
            return new ItemStack(this);
        }
    }

    private static final class Models {
        private static final Map<String, PartialModel[]> ALL = new LinkedHashMap<>();

        private static PartialModel[] of(String key) {
            return ALL.computeIfAbsent(key, k -> new PartialModel[]{
                    PartialModel.of(id("block/bogey/" + k + "_bogey_frame")), PartialModel.of(id("block/bogey/" + k + "_bogey_wheels"))});
        }
    }

    static {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            Models.of("enoden");
            Models.of("n700s");
        }
    }

    private record Renderer(String key) implements BogeyRenderer {
        @Override
        public void render(CompoundTag data, float wheelAngle, float partialTicks, PoseStack ms,
                           MultiBufferSource buffer, int light, int overlay, boolean inContraption) {
            var m = Models.of(key);
            var vb = buffer.getBuffer(RenderType.cutoutMipped());
            CachedBuffers.partial(m[0], Blocks.AIR.defaultBlockState()).translate(-0.5, 0, -0.5).light(light).overlay(overlay).renderInto(ms, vb);
            var wheels = CachedBuffers.partial(m[1], Blocks.AIR.defaultBlockState());
            for (float z : new float[]{-1, 1})
                wheels.translate(0, WHEEL_Y, z).rotateXDegrees(wheelAngle).translate(-0.5, -0.5, -0.5).light(light).overlay(overlay).renderInto(ms, vb);
        }
    }

    private record Visualizer(String key) implements BogeyVisualizer {
        @Override
        public BogeyVisual createVisual(VisualizationContext ctx, float partialTicks, boolean inContraption) {
            return new Visual(ctx, Models.of(key));
        }
    }

    private static class Visual implements BogeyVisual {
        private final TransformedInstance frame;
        private final TransformedInstance[] wheels = new TransformedInstance[2];

        private Visual(VisualizationContext ctx, PartialModel[] m) {
            frame = ctx.instancerProvider().instancer(InstanceTypes.TRANSFORMED, SpecialModels.smoothLit(m[0])).createInstance();
            for (int i = 0; i < wheels.length; i++)
                wheels[i] = ctx.instancerProvider().instancer(InstanceTypes.TRANSFORMED, SpecialModels.smoothLit(m[1])).createInstance();
        }

        @Override
        public void update(CompoundTag data, float wheelAngle, PoseStack ms) {
            frame.setTransform(ms).translate(-0.5, 0, -0.5).setChanged();
            for (int i = 0; i < wheels.length; i++)
                wheels[i].setTransform(ms).translate(0, WHEEL_Y, i == 0 ? -1 : 1).rotateXDegrees(wheelAngle).translate(-0.5, -0.5, -0.5).setChanged();
        }

        @Override
        public void hide() {
            frame.setZeroTransform().setChanged();
            for (var w : wheels) w.setZeroTransform().setChanged();
        }

        @Override
        public void updateLight(int light) {
            frame.light(light).setChanged();
            for (var w : wheels) w.light(light).setChanged();
        }

        @Override
        public void collectCrumblingInstances(Consumer<Instance> consumer) {
            consumer.accept(frame);
            for (var w : wheels) consumer.accept(w);
        }

        @Override
        public void delete() {
            frame.delete();
            for (var w : wheels) w.delete();
        }
    }
}
