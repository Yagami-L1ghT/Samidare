package com.l1ght.samidare.block;

import java.util.Set;
import net.minecraft.core.BlockPos;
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
    private static final VoxelShape TILE_EAVE_WALL = Block.box(0, 0, 0, 16, 8.85, 16);
    private static final ThreadLocal<Boolean> KAWARA = new ThreadLocal<>();
    public static final BooleanProperty FULL_WALL = BooleanProperty.create("full_wall");

    private final boolean bare, glass, oni, tileEave, placeBare;
    private final VoxelShape fullWall;

    public RoofBlock(Properties p, String id, double[]... boxes) {
        super(kawaraProperties(p, id), boxes);
        KAWARA.remove();
        bare = bare(id);
        glass = glass(id);
        boolean kawara = id.startsWith("kawara_");
        oni = kawara && id.contains("_oni_");
        tileEave = TILE_EAVES.contains(id);
        placeBare = kawara || tileEave;
        fullWall = kawara ? Block.box(0, 0, 0, 16, wallHeight(id), 16) : Shapes.empty();
        var state = defaultBlockState().setValue(Props.BARE, tileEave);
        registerDefaultState(kawara ? state.setValue(FULL_WALL, false) : state.setValue(Props.CLEAR, false));
    }

    private static Properties kawaraProperties(Properties p, String id) {
        KAWARA.set(id.startsWith("kawara_"));
        return p;
    }

    public static int wallHeight(String id) {
        return id.endsWith("_high") ? 12 : 4;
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
        if (!level.isClientSide) {
            level.setBlock(pos, next(s, bare, glass), UPDATE_ALL);
            level.playSound(null, pos, block.getSoundType(s, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
            if (!level.isClientSide) {
                boolean bare = s.getValue(Props.BARE);
                level.setBlock(pos, s.setValue(Props.BARE, s.getValue(FULL_WALL))
                        .setValue(FULL_WALL, !bare && !s.getValue(FULL_WALL)), UPDATE_ALL);
                var sound = s.getSoundType(level, pos, player);
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 1, 1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return cycle(this, s, level, pos, player, bare, glass);
    }

    private static boolean ridgeAt(net.minecraft.world.level.LevelAccessor l, BlockPos p) {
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
        VoxelShape shape = super.computeShape(s);
        if (s.hasProperty(FULL_WALL) && s.getValue(FULL_WALL)) return Shapes.or(shape, fullWall);
        return tileEave && !s.getValue(Props.BARE) ? Shapes.or(shape, TILE_EAVE_WALL) : shape;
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

        private static boolean hip(net.minecraft.world.level.LevelAccessor l, BlockPos p) {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath();
            return id.startsWith("kawara_") && id.contains("_hip_");
        }

        private static BlockState connect(net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockState s) {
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
        protected BlockState updateShape(BlockState s, net.minecraft.core.Direction d, BlockState n,
                                         net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockPos np) {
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
