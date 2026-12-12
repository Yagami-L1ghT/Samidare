package com.l1ght.samidare.block;

import com.l1ght.samidare.Samidare;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class BasinWater extends Fluid {
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Samidare.MOD_ID);
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(
            NeoForgeRegistries.Keys.FLUID_TYPES, Samidare.MOD_ID);
    public static final DeferredHolder<FluidType, FluidType> TYPE =
            TYPES.register("basin_water", () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("block.minecraft.water").canPushEntity(false).canSwim(false).canDrown(false)) {
                @Override public void initializeClient(java.util.function.Consumer<net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions> out) {
                    out.accept(new com.l1ght.samidare.client.BasinWaterRenderer());
                }
            });
    public static final DeferredHolder<Fluid, BasinWater> WATER = FLUIDS.register("basin_water", BasinWater::new);
    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final EnumProperty<Basin> BASIN = EnumProperty.create("basin", Basin.class);

    public interface Fixture extends IBlockExtension {
        @Override
        default boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                boolean willHarvest, FluidState fluid) {
            if (fluid.getType() != WATER.get()) {
                return IBlockExtension.super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
            }
            return level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                    level.isClientSide ? Block.UPDATE_ALL_IMMEDIATE : Block.UPDATE_ALL);
        }
    }

    public record Surface(double x0, double y, double z0, double x1, double z1, int xOffset, int totalWidth) {}

    public enum Basin implements StringRepresentable {
        TUB_LEFT("tub_left", new Surface(2.32, 11.46, 2.86, 16, 13.74, 0, 32)),
        TUB_RIGHT("tub_right", new Surface(0, 11.46, 2.86, 9.54, 13.74, 16, 32)),
        SINGLE_SINK("single_sink", new Surface(1.97, 13.87, 3.93, 14.03, 11.93, 0, 16)),
        DOUBLE_SINK("double_sink", new Surface(1.97, 13.87, 3.93, 7.02, 11.93, 0, 16),
                new Surface(8.98, 13.87, 3.93, 14.03, 11.93, 0, 16)),
        VANITY("vanity", new Surface(2.19, 12.92, 3.51, 13.81, 12.61, 0, 16)),
        TOILET("toilet", new Surface(5.49, 5.69, 5.15, 10.51, 9.97, 0, 16)),
        SHRINE_CHOZU("shrine_chozu", new Surface(3, 8.6, 4, 13, 12, 0, 16)),
        CITY_FOUNTAIN("city_fountain", new Surface(3.37, 11.5, 3.67, 12.63, 12.98, 0, 16)),
        CITY_LAB_SINK("city_lab_sink", new Surface(7.13, 14.64, 3.85, 13.81, 13.77, 0, 16));

        private final String name;
        private final List<Surface> surfaces;
        private final VoxelShape[] shapes = new VoxelShape[4];

        Basin(String name, Surface... surfaces) {
            this.name = name;
            this.surfaces = List.of(surfaces);
            var boxes = this.surfaces.stream().map(s -> Shape.b(s.x0(), 0, s.z0(), s.x1(), s.y(), s.z1()))
                    .toArray(double[][]::new);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                shapes[direction.get2DDataValue()] = Shape.unclipped(boxes, direction);
            }
        }

        public java.util.List<Surface> surfaces() {
            return surfaces;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }

    public static FluidState state(Basin basin, Direction facing) {
        return WATER.get().defaultFluidState().setValue(BASIN, basin).setValue(FACING, facing);
    }

    public static Basin basin(FluidState state) {
        return state.getValue(BASIN);
    }

    public static Direction facing(FluidState state) {
        return state.getValue(FACING);
    }

    @Override
    protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
        builder.add(BASIN, FACING);
    }

    @Override
    public FluidType getFluidType() {
        return TYPE.get();
    }

    @Override
    public Item getBucket() {
        return Items.AIR;
    }

    @Override
    protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid incoming, Direction direction) {
        return false;
    }

    @Override
    protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        return Vec3.ZERO;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return Fluids.WATER.getTickDelay(level);
    }

    @Override
    protected float getExplosionResistance() {
        return 0;
    }

    @Override
    public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return getOwnHeight(state);
    }

    @Override
    public float getOwnHeight(FluidState state) {
        return (float) (basin(state).surfaces().get(0).y() / 16);
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        // Iris reads the vanilla material from this state. Generic block removal leaves only a shallow, transient flow.
        return Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 7);
    }

    @Override
    public boolean isSource(FluidState state) {
        return false;
    }

    @Override
    public int getAmount(FluidState state) {
        return 8;
    }

    @Override
    public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
        return basin(state).shapes[facing(state).get2DDataValue()];
    }
}
