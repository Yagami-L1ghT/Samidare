package com.l1ght.samidare.block;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RoofBlock extends FacingBlock {
    private static final Set<String> BARE = Set.of("roof_shape_gable", "roof_shape_valley", "roof_shape_skylight",
            "roof_shape_dormer", "roof_shape_slope", "roof_shape_ridge", "roof_shape_eave");
    private static final Set<String> GLASS = Set.of("roof_glass_tile", "roof_shape_skylight", "roof_shape_dormer",
            "roof_shape_light_strip");
    private static final Set<String> TILE_EAVES = Set.of("tile_eave", "tile_eave_drip");
    private static final Set<String> BACKING_PARTS = Set.of("wall_course", "fascia", "drip_face", "drip_kick");
    private static final ThreadLocal<Boolean> KAWARA = new ThreadLocal<>();
    public static final BooleanProperty FULL_WALL = BooleanProperty.create("full_wall");
    private record WallShape(String model, Direction facing) {}
    private static final ConcurrentHashMap<WallShape, VoxelShape> BACKING_SHAPES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, double[][]> BACKING_COURSES = new ConcurrentHashMap<>();

    private final boolean bare, glass, oni, placeBare;
    private final String kawara, tileEave;

    public RoofBlock(Properties p, String id, double[]... boxes) {
        super(kawaraProperties(p, id), boxes);
        KAWARA.remove();
        bare = bare(id);
        glass = glass(id);
        boolean tile = id.startsWith("kawara_");
        kawara = tile ? id : null;
        oni = tile && id.contains("_oni_");
        tileEave = TILE_EAVES.contains(id) ? id : null;
        placeBare = tile || tileEave != null;
        var state = defaultBlockState().setValue(Props.BARE, tileEave != null);
        registerDefaultState(tile ? state.setValue(FULL_WALL, false) : state.setValue(Props.CLEAR, false));
    }

    private static Properties kawaraProperties(Properties p, String id) {
        KAWARA.set(id.startsWith("kawara_"));
        return p;
    }

    public static String backingModel(String id, int hip) {
        String profile;
        if (ridge(id) || id.contains("_oni_")) {
            profile = switch (hip) {
                case 1 -> "ridge_e";
                case 2 -> "ridge_w";
                case 3 -> "ridge_ew";
                default -> "ridge";
            };
        } else if (id.contains("_hip_")) profile = "hip";
        else if (id.contains("_valley_")) profile = "valley";
        else profile = "slope";
        return "kawara_backing_" + profile + (id.endsWith("_high") ? "_high" : "_low");
    }

    private static double[][] readBacking(String model) {
        String resource = "/assets/samidare/models/block/structure/" + model + ".json";
        try (var reader = new InputStreamReader(Objects.requireNonNull(RoofBlock.class.getResourceAsStream(resource), resource),
                StandardCharsets.UTF_8)) {
            // The sealed wall has an exact pitched skin; keep its original stepped
            // collision separately. Legacy eaves still describe both with elements.
            var modelData = JsonParser.parseReader(reader).getAsJsonObject();
            var elements = modelData.getAsJsonArray(modelData.has("collision_courses") ? "collision_courses" : "elements");
            var boxes = new ArrayList<double[]>();
            for (var value : elements) {
                var element = value.getAsJsonObject();
                if (element.has("rotation") || !BACKING_PARTS.contains(element.get("name").getAsString())) continue;
                var from = element.getAsJsonArray("from");
                var to = element.getAsJsonArray("to");
                var box = new double[6];
                for (int axis = 0; axis < 3; axis++) {
                    box[axis] = from.get(axis).getAsDouble();
                    box[axis + 3] = to.get(axis).getAsDouble();
                }
                boxes.add(box);
            }
            return boxes.toArray(double[][]::new);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public static boolean bare(String id) {
        return BARE.contains(id) || TILE_EAVES.contains(id) || id.startsWith("kawara_");
    }

    public static boolean glass(String id) {
        return GLASS.contains(id);
    }

    public static boolean roof(String id) {
        return bare(id) || glass(id);
    }

    public static boolean inheritsWall(String id) {
        return bare(id) || id.startsWith("shrine_roof_");
    }

    public boolean hasBacking(BlockState state) {
        return state.hasProperty(FULL_WALL) && state.getValue(FULL_WALL) || bare && !state.getValue(Props.BARE);
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        var stack = super.getCloneItemStack(level, pos, state, includeData, player);
        keepWall(state, stack);
        return stack;
    }

    @Override
    protected java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,
            net.minecraft.world.level.storage.loot.LootParams.Builder parts) {
        var drops = super.getDrops(state, parts);
        if (state.hasProperty(FULL_WALL)) for (var stack : drops) if (stack.is(asItem())) keepWall(state, stack);
        return drops;
    }

    private static void keepWall(BlockState state, net.minecraft.world.item.ItemStack stack) {
        if (!state.hasProperty(FULL_WALL) || state.getValue(Props.BARE)) return;
        var appearance = net.minecraft.world.item.component.BlockItemStateProperties.EMPTY.with(Props.BARE, false);
        if (state.getValue(FULL_WALL)) appearance = appearance.with(FULL_WALL, true);
        stack.set(net.minecraft.core.component.DataComponents.BLOCK_STATE, appearance);
    }

    public static String model(String id, String model, BlockState s) {
        return model + (bare(id) && s.getValue(Props.BARE) ? "_bare" : "") + (glass(id) && s.getValue(Props.CLEAR) ? "_clear" : "");
    }

    static BlockState next(BlockState s, boolean bare, boolean glass) {
        boolean b = s.getValue(Props.BARE), c = s.getValue(Props.CLEAR);
        if (bare && glass) {
            int i = ((b ? 2 : 0) + (c ? 1 : 0) + 1) % 4;
            b = i >= 2;
            c = (i & 1) == 1;
        } else if (glass) c = !c;
        else b = !b;
        return s.setValue(Props.BARE, b).setValue(Props.CLEAR, c);
    }

    static InteractionResult cycle(Block block, BlockState s, Level level, BlockPos pos, Player player, boolean bare, boolean glass) {
        if (!player.isShiftKeyDown() || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlock(pos, next(s, bare, glass), UPDATE_ALL);
            level.playSound(null, pos, block.getSoundType(s, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(Props.BARE, Boolean.TRUE.equals(KAWARA.get()) ? FULL_WALL : Props.CLEAR);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (s.hasProperty(FULL_WALL)) {
            if (!player.isShiftKeyDown() || !player.mayBuild()) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                boolean bare = s.getValue(Props.BARE);
                level.setBlock(pos, s.setValue(Props.BARE, s.getValue(FULL_WALL))
                        .setValue(FULL_WALL, !bare && !s.getValue(FULL_WALL)), UPDATE_ALL);
                var sound = s.getSoundType(level, pos, player);
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 1, 1);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }
        return cycle(this, s, level, pos, player, bare, glass);
    }

    private static boolean ridgeAt(net.minecraft.world.level.LevelReader l, BlockPos p) {
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath();
        return id.startsWith("kawara_") && (id.contains("_ridge_") || id.contains("_oni_"));
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c);
        if (s == null) return null;
        if (placeBare) s = s.setValue(Props.BARE, true);
        if (!oni) return s;
        var f = s.getValue(FACING);
        if (ridgeAt(c.getLevel(), c.getClickedPos().relative(f.getCounterClockWise()))) return s;
        for (var d : new net.minecraft.core.Direction[]{f.getClockWise(), f, f.getOpposite()})
            if (ridgeAt(c.getLevel(), c.getClickedPos().relative(d))) return s.setValue(FACING, d.getClockWise());
        return s;
    }

    @Override
    protected VoxelShape computeShape(BlockState s) {
        Direction front = s.getValue(FACING);
        // The bare eave uses its old hanging outline. The backed eave is solid
        // only to the underside of the slate, not the old flat bounding cuboid.
        if (tileEave != null && !s.getValue(Props.BARE)) return backingShape(tileEave, front);
        VoxelShape shape = super.computeShape(s);
        if (kawara != null && s.getValue(FULL_WALL)) {
            return Shapes.or(shape, backingShape(backingModel(kawara, s.hasProperty(HIP) ? s.getValue(HIP) : 0), front));
        }
        return shape;
    }

    private static VoxelShape backingShape(String model, Direction facing) {
        return BACKING_SHAPES.computeIfAbsent(new WallShape(model, facing), key -> Shape.clipped(
                BACKING_COURSES.computeIfAbsent(key.model(), RoofBlock::readBacking), key.facing(), 0, 0, 0));
    }

    public static boolean ridge(String id) {
        return id.startsWith("kawara_") && id.contains("_ridge_");
    }

    public static String ridgeModel(String model, BlockState s) {
        return model + switch (s.getValue(HIP)) {
            case 1 -> "_hip_e";
            case 2 -> "_hip_w";
            case 3 -> "_hip_ew";
            default -> "";
        };
    }

    public static final net.minecraft.world.level.block.state.properties.IntegerProperty HIP =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("hip", 0, 3);

    public static class Ridge extends RoofBlock {
        public Ridge(Properties p, String id, double[]... boxes) {
            super(p, id, boxes);
            registerDefaultState(defaultBlockState().setValue(HIP, 0));
        }

        private static boolean hip(net.minecraft.world.level.LevelReader l, BlockPos p) {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath();
            return id.startsWith("kawara_") && id.contains("_hip_");
        }

        private static BlockState connect(net.minecraft.world.level.LevelReader l, BlockPos p, BlockState s) {
            var f = s.getValue(FACING);
            return s.setValue(HIP, (hip(l, p.relative(f.getClockWise())) ? 1 : 0) + (hip(l, p.relative(f.getCounterClockWise())) ? 2 : 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(HIP);
        }

        @Override
        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
            return connect(c.getLevel(), c.getClickedPos(), super.getStateForPlacement(c));
        }

        @Override
        protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader l,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos p, net.minecraft.core.Direction d,
            BlockPos np, BlockState n, net.minecraft.util.RandomSource random) {
            return d.getAxis().isHorizontal() ? connect(l, p, s) : s;
        }
    }

    public static class Line extends ConnBlock {
        private final boolean bare, glass;

        public Line(Properties p, String id, double[]... boxes) {
            super(p, boxes);
            bare = bare(id);
            glass = glass(id);
            registerDefaultState(defaultBlockState().setValue(Props.BARE, false).setValue(Props.CLEAR, false));
        }

        public boolean hasBacking(BlockState state) {
            return bare && !state.getValue(Props.BARE);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(Props.BARE, Props.CLEAR);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return cycle(this, s, level, pos, player, bare, glass);
        }
    }
}
