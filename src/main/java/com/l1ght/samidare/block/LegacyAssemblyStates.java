package com.l1ght.samidare.block;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/** Reads the old assembly palettes even in worlds already on the same Minecraft DataVersion. */
public final class LegacyAssemblyStates {
    private static final String MOD_PREFIX = "samidare:";

    private LegacyAssemblyStates() {}

    public static Codec<BlockState> compatibleCodec(Codec<BlockState> original) {
        return Codec.of(original, new Decoder<>() {
            @Override
            @SuppressWarnings("unchecked") // NBT input and its migrated copy have the same DynamicOps value type.
            public <T> DataResult<Pair<BlockState, T>> decode(DynamicOps<T> ops, T input) {
                if (!(input instanceof CompoundTag tag)) return original.decode(ops, input);
                CompoundTag upgraded = upgrade(tag);
                return original.decode(ops, upgraded == tag ? input : (T) upgraded);
            }
        });
    }

    public static CompoundTag upgrade(CompoundTag original) {
        String name = original.getStringOr("Name", "");
        if (!name.startsWith(MOD_PREFIX) || !com.l1ght.samidare.platform.Storage261.has(original, "Properties", Tag.TAG_COMPOUND)) return original;
        CompoundTag properties = original.getCompoundOrEmpty("Properties");
        String id = name.substring(MOD_PREFIX.length());
        if (id.equals("outdoor_parasol")) return parasol(original, properties);
        MeshPostLayout layout = MeshPostLayout.forId(id);
        return layout == null ? original : meshPost(original, properties, layout);
    }

    private static CompoundTag parasol(CompoundTag original, CompoundTag properties) {
        if (properties.contains("part") || !(properties.contains("row") || properties.contains("model_x")
                || properties.contains("model_z") || properties.contains("open"))) return original;
        int row = gridCoordinate(properties, "row", 0);
        int x = gridCoordinate(properties, "model_x", 1), z = gridCoordinate(properties, "model_z", 1);
        var part = ParasolBlock.Piece.fromLegacy(row, x, z, properties.getStringOr("open", "").equals("true"));
        CompoundTag copy = original.copy();
        CompoundTag values = copy.getCompoundOrEmpty("Properties");
        values.putString("part", part.getSerializedName());
        values.remove("row");
        values.remove("model_x");
        values.remove("model_z");
        values.remove("open");
        return copy;
    }

    private static int gridCoordinate(CompoundTag properties, String name, int fallback) {
        return switch (properties.getStringOr(name, "")) {
            case "0" -> 0;
            case "1" -> 1;
            case "2" -> 2;
            default -> fallback;
        };
    }

    private static CompoundTag meshPost(CompoundTag original, CompoundTag properties, MeshPostLayout layout) {
        if (!(properties.contains("north") || properties.contains("east") || properties.contains("south")
                || properties.contains("west") || properties.contains("post"))) return original;
        Direction facing = Direction.byName(properties.getStringOr("facing", ""));
        if (facing == null || !facing.getAxis().isHorizontal()) facing = Direction.NORTH;
        CompoundTag copy = original.copy();
        CompoundTag values = copy.getCompoundOrEmpty("Properties");
        for (var port : layout.ports()) {
            String name = port.property().getName();
            if (!values.contains(name)) values.putString(name,
                    Boolean.toString(properties.getStringOr(port.side(facing).getName(), "").equals("true")));
        }
        for (Direction side : Direction.Plane.HORIZONTAL) values.remove(side.getName());
        values.remove("post");
        return copy;
    }
}
