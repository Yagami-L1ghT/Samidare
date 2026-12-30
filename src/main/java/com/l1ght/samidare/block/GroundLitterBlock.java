package com.l1ght.samidare.block;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GroundLitterBlock extends Block implements EntityBlock {
    public enum Material {
        GINKGO("ginkgo", "银杏落叶", "イチョウの落ち葉", "Fallen Ginkgo Leaves"),
        MAPLE("maple", "红枫落叶", "モミジの落ち葉", "Fallen Maple Leaves"),
        DRY_LEAF("dry_leaf", "褐色碎叶", "枯れ葉", "Dry Leaf Litter"),
        SAKURA("sakura", "落樱", "桜の散り花", "Fallen Cherry Blossoms");

        public final String model;
        public final String zh;
        public final String ja;
        public final String en;

        Material(String model, String zh, String ja, String en) {
            this.model = model;
            this.zh = zh;
            this.ja = ja;
            this.en = en;
        }

        public String id() {
            return "ground_litter_" + model;
        }
    }

    public static final int MAX_LAYERS = 4;
    public static final int SURFACE_UNIT = 1024;
    private static final int HEIGHT_BITS = 11;
    private static final long HEIGHT_MASK = (1L << HEIGHT_BITS) - 1;
    private static final Material[] MATERIALS = Material.values();
    private static final int[] SELECT_HEIGHT = {24, 43, 65, 113};
    private static final long FULL_SURFACE = encodeHeight(SURFACE_UNIT, 0) | encodeHeight(SURFACE_UNIT, 1)
            | encodeHeight(SURFACE_UNIT, 2) | encodeHeight(SURFACE_UNIT, 3);
    private static final Map<Long, VoxelShape> OUTLINES = new ConcurrentHashMap<>();
    private final Material initial;

    public GroundLitterBlock(Properties properties, Material material) {
        super(properties);
        this.initial = material;
    }

    public record Mound(int stack, long surface) {
        public int size() {
            return (Integer.SIZE - Integer.numberOfLeadingZeros(stack) + 2) / 3;
        }

        public Material layer(int index) {
            return MATERIALS[((stack >>> (index * 3)) & 7) - 1];
        }

        public Material top() {
            return layer(size() - 1);
        }

        public Mound add(Material material) {
            return new Mound(stack | ((material.ordinal() + 1) << (size() * 3)), surface);
        }

        public int height(int quarter) {
            return (int) ((surface >>> (quarter * HEIGHT_BITS)) & HEIGHT_MASK);
        }

        public boolean flat() {
            return surface == encodeHeight(height(0), 0) + encodeHeight(height(0), 1)
                    + encodeHeight(height(0), 2) + encodeHeight(height(0), 3);
        }
    }

    private static long encodeHeight(int height, int quarter) {
        return (long) height << (quarter * HEIGHT_BITS);
    }

    public static long supportBelow(BlockGetter level, BlockPos pos) {
        BlockPos below = pos.below();
        VoxelShape support = level.getBlockState(below).getCollisionShape(level, below);
        if (support.isEmpty()) return 0;
        if (Block.isShapeFullBlock(support)) return FULL_SURFACE;
        List<AABB> boxes = support.toAabbs();
        long packed = 0;
        for (int quarter = 0; quarter < 4; quarter++) {
            packed |= encodeHeight(surfaceHeight(boxes, quarter), quarter);
        }
        return packed;
    }

    private static int surfaceHeight(List<AABB> boxes, int quarter) {
        double x0 = (quarter & 1) * .5, z0 = (quarter >>> 1) * .5;
        double x1 = x0 + .5, z1 = z0 + .5;
        double y = 0;
        for (AABB box : boxes) {
            if (box.minX < x1 && box.maxX > x0 && box.minZ < z1 && box.maxZ > z0) y = Math.max(y, box.maxY);
        }
        if (y <= 0 || y > 1) return 0;
        VoxelShape cover = Shapes.empty();
        for (AABB box : boxes) {
            if (box.maxY != y) continue;
            double left = Math.max(x0, box.minX), right = Math.min(x1, box.maxX);
            double front = Math.max(z0, box.minZ), back = Math.min(z1, box.maxZ);
            if (left < right && front < back) cover = Shapes.or(cover, Shapes.box(left, 0, front, right, 1, back));
        }
        if (Shapes.joinIsNotEmpty(Shapes.box(x0, 0, z0, x1, 1, z1), cover, BooleanOp.ONLY_FIRST)) return 0;
        return Math.max(1, (int) Math.round(y * SURFACE_UNIT));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return supportBelow(level, pos) != 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Mound mound = level.getBlockEntity(pos) instanceof Entity entity ? entity.mound() : new Mound(1, FULL_SURFACE);
        int layers = mound.size();
        long key = (mound.surface() << 3) | layers;
        return OUTLINES.computeIfAbsent(key, ignored -> outline(mound, layers));
    }

    private static VoxelShape outline(Mound mound, int layers) {
        VoxelShape shape = Shapes.empty();
        for (int quarter = 0; quarter < 4; quarter++) {
            int height = mound.height(quarter);
            if (height == 0) continue;
            double x = (quarter & 1) * .5, z = (quarter >>> 1) * .5;
            double y = (double) height / SURFACE_UNIT - 1;
            shape = Shapes.or(shape, Shapes.box(x, y, z, x + .5, y + SELECT_HEIGHT[layers - 1] / (double) SURFACE_UNIT, z + .5));
        }
        return shape.optimize();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state, level, pos, previous, moved);
        if (!level.isClientSide() && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
            net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos, net.minecraft.core.Direction side,
            BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (side == Direction.DOWN && !level.isClientSide()) ticks.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        long surface = supportBelow(level, pos);
        if (surface == 0) {
            level.destroyBlock(pos, true);
        } else if (level.getBlockEntity(pos) instanceof Entity entity && entity.mound().surface() != surface) {
            entity.setMound(new Mound(entity.mound().stack(), surface));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !(level.getBlockEntity(pos) instanceof Entity entity)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            Mound mound = entity.mound();
            if (mound.size() == 1) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            } else {
                int mask = (1 << ((mound.size() - 1) * 3)) - 1;
                entity.setMound(new Mound(mound.stack() & mask, mound.surface()));
            }
            if (!player.isCreative()) popResource(level, pos, stack(mound.top()));
        }
        return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Entity entity)) return super.getDrops(state, params);
        Mound mound = entity.mound();
        List<ItemStack> drops = new ArrayList<>(mound.size());
        for (int layer = 0; layer < mound.size(); layer++) drops.add(stack(mound.layer(layer)));
        return drops;
    }

    private static ItemStack stack(Material material) {
        return new ItemStack(SamidareContent.ITEMS_BY_ID.get(material.id()).get());
    }

    public static final class LitterItem extends BlockItem {
        private final Material material;

        public LitterItem(GroundLitterBlock block) {
            super(block, com.l1ght.samidare.port.RegistryKeys.item().useBlockDescriptionPrefix());
            material = block.initial;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            Player player = context.getPlayer();
            if (!(level.getBlockState(pos).getBlock() instanceof GroundLitterBlock) && context.getClickedFace() == Direction.UP) {
                pos = pos.above();
            }
            if (!(level.getBlockEntity(pos) instanceof Entity entity)) return super.useOn(context);
            Mound mound = entity.mound();
            if (player == null || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())
                    || mound.size() >= MAX_LAYERS) return InteractionResult.FAIL;
            if (!level.isClientSide()) {
                entity.setMound(mound.add(material));
                context.getItemInHand().consume(1, player);
            }
            return (level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.CONSUME);
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
            if (!super.placeBlock(context, state)) return false;
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof Entity entity) {
                entity.setMound(new Mound(material.ordinal() + 1, supportBelow(level, pos)));
            }
            return true;
        }
    }

    public static final class Entity extends BlockEntity {
        private volatile Mound mound;

        public Entity(BlockPos pos, BlockState state) {
            super(SamidareContent.GROUND_LITTER_BE.get(), pos, state);
            mound = new Mound(((GroundLitterBlock) state.getBlock()).initial.ordinal() + 1, FULL_SURFACE);
        }

        public static Entity preview(BlockPos pos, BlockState state, List<Material> layers) {
            var entity = new Entity(pos, state);
            for (int i = 1; i < layers.size(); i++) entity.mound = entity.mound.add(layers.get(i));
            return entity;
        }

        public Mound mound() {
            return mound;
        }

        private void setMound(Mound next) {
            mound = next;
            setChanged();
            Level level = getLevel();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
            Mound saved = mound;
            tag.putInt("layers", saved.stack());
            tag.putLong("surface", saved.surface());
        storage261.store(tag);
    }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
            int stack = tag.getIntOr("layers", 0);
            if (!validStack(stack)) stack = ((GroundLitterBlock) getBlockState().getBlock()).initial.ordinal() + 1;
            long surface = tag.contains("surface") ? tag.getLongOr("surface", 0L) : FULL_SURFACE;
            mound = new Mound(stack, validSurface(surface) ? surface : FULL_SURFACE);
            Level level = getLevel();
            if (level == null || !level.isClientSide()) return;
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), UPDATE_CLIENTS);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos pos = worldPosition.relative(side);
                if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof Entity edge)) continue;
                edge.requestModelDataUpdate();
                level.sendBlockUpdated(pos, edge.getBlockState(), edge.getBlockState(), UPDATE_CLIENTS);
            }
        }

        private static boolean validStack(int stack) {
            if (stack <= 0 || stack >= 1 << (MAX_LAYERS * 3)) return false;
            for (; stack != 0; stack >>>= 3) {
                int material = stack & 7;
                if (material < 1 || material > MATERIALS.length) return false;
            }
            return true;
        }

        private static boolean validSurface(long surface) {
            if (surface <= 0 || surface >>> (4 * HEIGHT_BITS) != 0) return false;
            for (int quarter = 0; quarter < 4; quarter++) {
                if (((surface >>> (quarter * HEIGHT_BITS)) & HEIGHT_MASK) > SURFACE_UNIT) return false;
            }
            return true;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
