package com.l1ght.samidare.urban;

import com.l1ght.samidare.registry.SamidareContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;

public final class UrbanCell extends BlockEntity {
    public record Draw(int mesh, int turns) {}
    public static final ModelProperty<List<Draw>> GEOMETRY = new ModelProperty<>();

    private record Snapshot(List<UrbanParts.Placement> parts, List<Draw> meshes, VoxelShape collision, VoxelShape outline,
                            boolean roofBacking, boolean blocksSky) {
        static final Snapshot EMPTY = new Snapshot(List.of(), List.of(), Shapes.empty(), Shapes.empty(), false, false);
    }

    private volatile Snapshot visible = Snapshot.EMPTY;

    public UrbanCell(BlockPos pos, BlockState state) {
        super(SamidareContent.URBAN_CELL_BE.get(), pos, state);
    }

    List<UrbanParts.Placement> parts() { return visible.parts(); }
    VoxelShape collision() { return visible.collision(); }
    VoxelShape outline() { return visible.outline(); }
    public boolean hasRoofBacking() { return visible.roofBacking(); }
    boolean blocksSky() { return visible.blocksSky(); }

    UrbanParts.Placement selected(Vec3 worldPoint) {
        var parts = parts();
        if (parts.size() == 1) return parts.getFirst();
        Vec3 point = worldPoint.subtract(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
        UrbanParts.Placement best = null;
        double distance = Double.POSITIVE_INFINITY;
        for (var part : parts) {
            var piece = part.cell(worldPosition);
            if (piece == null) continue;
            var shape = UrbanParts.shape(piece[4], part.turns());
            var nearest = shape.closestPointTo(point);
            double d = nearest.map(v -> v.distanceToSqr(point)).orElse(Double.POSITIVE_INFINITY);
            if (d <= distance) {
                distance = d;
                best = part;
            }
        }
        return best;
    }

    void change(List<UrbanParts.Placement> parts, boolean send) {
        var meshes = new ArrayList<Draw>();
        var collision = Shapes.empty();
        var outline = Shapes.empty();
        boolean roofBacking = false;
        for (var part : parts) {
            var piece = part.cell(worldPosition);
            if (piece == null) continue;
            meshes.add(new Draw(piece[3], part.turns()));
            var model = part.model();
            roofBacking |= model.family().startsWith("kawara_") && model.variant().equals("backed");
            var shape = UrbanParts.shape(piece[4], part.turns());
            outline = Shapes.joinUnoptimized(outline, shape, BooleanOp.OR);
            if (!UrbanParts.family(part.model().family()).ghost()) collision = Shapes.joinUnoptimized(collision, shape, BooleanOp.OR);
        }
        VoxelShape solids = collision.optimize();
        boolean blocksSky = Block.isShapeFullBlock(solids);
        boolean skyChanged = visible.blocksSky() != blocksSky;
        visible = new Snapshot(List.copyOf(parts), List.copyOf(meshes), solids, outline.optimize(), roofBacking, blocksSky);
        if (level instanceof ServerLevel && !isRemoved()) syncSkyState();
        if (send && level != null) {
            if (skyChanged && level instanceof ServerLevel server) {
                var chunk = server.getChunkAt(worldPosition);
                chunk.getSkyLightSources().update(chunk, worldPosition.getX() & 15, worldPosition.getY(), worldPosition.getZ() & 15);
                server.getChunkSource().getLightEngine().checkBlock(worldPosition);
            }
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void syncSkyState() {
        var state = getBlockState();
        if (state.hasProperty(UrbanBlock.BLOCKS_SKY) && state.getValue(UrbanBlock.BLOCKS_SKY) != visible.blocksSky()
                && level.getBlockState(worldPosition) == state) {
            level.setBlock(worldPosition, state.setValue(UrbanBlock.BLOCKS_SKY, visible.blocksSky()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) syncSkyState();
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(GEOMETRY, visible.meshes()).build();
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput storage261) {
        super.saveAdditional(storage261);
        CompoundTag tag = new CompoundTag();
        var save = new ListTag();
        for (var part : parts()) {
            var entry = new CompoundTag();
            entry.putString("recipe", part.recipe());
            entry.putLong("anchor_offset", part.anchor().subtract(worldPosition).asLong());
            entry.putByte("turns", (byte) part.turns());
            save.add(entry);
        }
        tag.put("modules", save);
        storage261.store(tag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput storage261) {
        super.loadAdditional(storage261);
        CompoundTag tag = storage261.read(com.mojang.serialization.MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        var values = new ArrayList<UrbanParts.Placement>();
        var save = tag.getListOrEmpty("modules");
        for (int i = 0; i < save.size(); i++) {
            var e = save.getCompoundOrEmpty(i);
            String recipe = e.getStringOr("recipe", "");
            BlockPos anchor = (e.get("anchor_offset") instanceof net.minecraft.nbt.LongTag)
                    ? worldPosition.offset(BlockPos.of(e.getLongOr("anchor_offset", 0L)))
                    : BlockPos.of(e.getLongOr("anchor", 0L));
            if (UrbanParts.recipe(recipe) != null) values.add(new UrbanParts.Placement(recipe, anchor, e.getByteOr("turns", (byte) 0)));
        }
        change(values, false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveWithoutMetadata(lookup);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, net.minecraft.world.level.storage.ValueInput input) {
        super.onDataPacket(connection, input);
        requestModelDataUpdate();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}
