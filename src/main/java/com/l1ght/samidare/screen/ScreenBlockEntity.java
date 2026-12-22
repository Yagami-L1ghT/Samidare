package com.l1ght.samidare.screen;

import com.l1ght.samidare.registry.SamidareContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ScreenBlockEntity extends BlockEntity implements com.l1ght.samidare.platform.LoadAware {
    public static final int[] PRECISIONS = {8, 16, 32, 64};
    public String image = "";
    public int precision = 32, fit, u, v, w, h;

    public ScreenBlockEntity(BlockPos pos, BlockState state) {
        super(SamidareContent.SCREEN_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        // Recheck connections crossing chunk boundaries, not every update in a large saved wall.
        if (level instanceof net.minecraft.server.level.ServerLevel server && getBlockState().getBlock() instanceof ScreenBlock
                && ((worldPosition.getX() & 15) % 15 == 0 || (worldPosition.getZ() & 15) % 15 == 0)) {
            ScreenBlock.queue(server, worldPosition);
        }
    }

    public static boolean validImage(String id) {
        return id.isEmpty() || preset(id) >= 0 || id.length() == 64 && id.chars().allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f');
    }

    public static final int PRESETS = 4;

    public static int preset(String id) {
        return id.length() == 8 && id.startsWith("preset_") && id.charAt(7) >= '0' && id.charAt(7) < '0' + PRESETS ? id.charAt(7) - '0' : -1;
    }

    public static boolean validPrecision(int precision) {
        for (int value : PRECISIONS) if (value == precision) return true;
        return false;
    }

    public void set(String image, int precision, int fit, int u, int v, int w, int h) {
        if (image.equals(this.image) && precision == this.precision && fit == this.fit && u == this.u && v == this.v && w == this.w && h == this.h) return;
        this.image = image;
        this.precision = precision;
        this.fit = fit;
        this.u = u;
        this.v = v;
        this.w = w;
        this.h = h;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput io261) {
        super.saveAdditional(io261);
        var tag = new CompoundTag();
        try {
        tag.putString("image", image);
        tag.putInt("precision", precision);
        tag.putInt("fit", fit);
        tag.putIntArray("cell", new int[]{u, v, w, h});
    } finally { io261.store(com.l1ght.samidare.platform.Storage261.MAP, tag); }
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput io261) {
        super.loadAdditional(io261);
        var tag = io261.read(com.l1ght.samidare.platform.Storage261.MAP).orElseGet(CompoundTag::new);
        String id = tag.getStringOr("image", "");
        image = validImage(id) ? id : "";
        int value = tag.getIntOr("precision", 0);
        precision = validPrecision(value) ? value : 32;
        fit = Math.clamp(tag.getIntOr("fit", 0), 0, 2);
        int[] cell = tag.getIntArray("cell").orElseGet(() -> new int[0]);
        boolean ok = cell.length == 4 && cell[2] > 0 && cell[3] > 0
                && (long) cell[2] * cell[3] <= ScreenBlock.MAX_CELLS
                && cell[0] >= 0 && cell[1] >= 0 && cell[0] < cell[2] && cell[1] < cell[3];
        u = ok ? cell[0] : 0;
        v = ok ? cell[1] : 0;
        w = ok ? cell[2] : 0;
        h = ok ? cell[3] : 0;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
