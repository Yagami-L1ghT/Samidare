package com.l1ght.samidare.terminal;

import com.l1ght.samidare.block.FacingBlock;
import com.l1ght.samidare.block.Shape;
import com.l1ght.samidare.tabletop.Tabletop;
import com.l1ght.samidare.tabletop.SurfaceDevices;
import com.l1ght.samidare.registry.SamidareContent;
import com.mojang.serialization.MapCodec;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Terminals {
    public enum Device { TABLET, PHONE, LAPTOP }

    public static final String COIN_ID = "samidare_coin";
    public static final String TABLET_ID = "build_tablet";
    public static final String PHONE_ID = "build_flip_phone";
    public static final String LAPTOP_ID = "build_laptop";
    public static DeferredItem<Item> coin;
    public static DeferredItem<Handheld> tablet;
    public static DeferredItem<Handheld> phone;
    public static DeferredBlock<Laptop> laptop;

    private Terminals() {}

    public static void register() {
        coin = item(COIN_ID, () -> new Item(com.l1ght.samidare.port.RegistryKeys.item().stacksTo(64)));
        tablet = item(TABLET_ID, () -> new Handheld(Device.TABLET));
        phone = item(PHONE_ID, () -> new Handheld(Device.PHONE));
        laptop = SamidareContent.registerBlock(LAPTOP_ID,
                () -> new Laptop(com.l1ght.samidare.port.RegistryKeys.block().strength(0.8f).dynamicShape().noOcclusion().sound(SoundType.METAL)), "electronics");
    }

    private static <T extends Item> DeferredItem<T> item(String id, Supplier<T> factory) {
        var item = SamidareContent.ITEMS.register(id, factory);
        SamidareContent.ITEMS_BY_ID.put(id, item);
        SamidareContent.TAB_ITEMS.get("electronics").add(item);
        return item;
    }

    public static int balance(Player player) {
        return player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(coin.get())).mapToInt(ItemStack::getCount).sum();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("samidare", path);
    }

    public static void translations(int language, BiConsumer<String, String> add) {
        try (var input = new java.io.InputStreamReader(java.util.Objects.requireNonNull(
                Terminals.class.getResourceAsStream("/assets/samidare/terminal/strings.json")), java.nio.charset.StandardCharsets.UTF_8)) {
            var entries = com.google.gson.JsonParser.parseReader(input).getAsJsonObject();
            entries.entrySet().forEach(entry -> add.accept(entry.getKey(), entry.getValue().getAsJsonArray().get(language).getAsString()));
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Cannot read terminal translations", error);
        }
    }

    public static final class Handheld extends Item {
        public final Device device;

        private Handheld(Device device) {
            super(com.l1ght.samidare.port.RegistryKeys.item().stacksTo(1));
            this.device = device;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer server) TerminalNetwork.open(server, device, hand, null, "");
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                BlockPos clicked = context.getClickedPos();
                var blockId = BuiltInRegistries.BLOCK.getKey(context.getLevel().getBlockState(clicked).getBlock());
                String selected = player.isSecondaryUseActive() && blockId.getNamespace().equals("samidare") ? blockId.getPath() : "";
                TerminalNetwork.open(player, device, context.getHand(), null, selected);
            }
            return (context.getLevel().isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }

    public static final class Laptop extends FacingBlock {
        private static final double[] FOOT_X = {2.75 / 16, 13.25 / 16};
        private static final double[] FOOT_Z = {5.0 / 16, 13.0 / 16};

        private Laptop(Properties props) {
            super(props, Shape.b(1.5, 0, 1.5, 14.5, 1.5, 12), Shape.b(1.5, 1.5, 10.6, 14.5, 10.5, 15.4));
        }

        @Override
        protected MapCodec<Laptop> codec() {
            return simpleCodec(Laptop::new);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            var state = super.getStateForPlacement(context);
            return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
        }

        private static double top(BlockGetter level, BlockPos pos, Direction facing) {
            if (level == net.minecraft.world.level.EmptyBlockGetter.INSTANCE) return 0;
            var below = pos.below();
            var base = level.getBlockState(below);
            // A laptop cannot support another. Single-state views (e.g. Voxy opacity probes)
            // return this same laptop at every depth, so querying its collision would recurse.
            if (base.getBlock() instanceof Laptop) return 0;
            if (Tabletop.isTable(base)) {
                var laptop = SamidareContent.BLOCKS_BY_ID.get(LAPTOP_ID).get().defaultBlockState().setValue(FACING,facing);
                return SurfaceDevices.height(laptop,base)/16;
            }
            var boxes = base.getCollisionShape(level, below).toAabbs();
            double first = -1;
            for (double x : FOOT_X) {
                for (double z : FOOT_Z) {
                    double sx = switch (facing) {
                        case NORTH -> 1 - x;
                        case WEST -> 1 - z;
                        case EAST -> z;
                        default -> x;
                    };
                    double sz = switch (facing) {
                        case NORTH -> 1 - z;
                        case WEST -> x;
                        case EAST -> 1 - x;
                        default -> z;
                    };
                    double height = 0;
                    for (var box : boxes) {
                        if (sx >= box.minX && sx <= box.maxX && sz >= box.minZ && sz <= box.maxZ) height = Math.max(height, box.maxY);
                    }
                    if (height <= 0 || height > 1 || first >= 0 && first != height) return 0;
                    first = height;
                }
            }
            return first;
        }

        public static float offset(BlockState state, BlockGetter level, BlockPos pos) {
            double height = top(level, pos, state.getValue(FACING));
            return height > 0 ? (float)(height - 1) : 0;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            // FacingBlock already aligns tagged desktops. The older four-foot check is for other supports.
            var shape = super.getShape(state, level, pos, context);
            if (level == net.minecraft.world.level.EmptyBlockGetter.INSTANCE) return shape;
            return Tabletop.isTable(level.getBlockState(pos.below())) ? shape : shape.move(0, offset(state, level, pos), 0);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return top(level, pos, state.getValue(FACING)) > 0;
        }

        @Override
        protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos adjacent, BlockState neighbor, net.minecraft.util.RandomSource random) {
            if (side == Direction.DOWN && !canSurvive(state, level, pos)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return state;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer server) TerminalNetwork.open(server, Device.LAPTOP, InteractionHand.MAIN_HAND, pos, "");
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
    }
}
