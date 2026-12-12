package com.l1ght.samidare.city;

import com.l1ght.samidare.client.CityFixtureEditor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class CityFixturePackets {
    private static final int MAX_FIELDS = 6;
    private static final int MAX_LENGTH = 48;

    public record Field(String key, int limit, boolean numeric, boolean allowBlank) {}
    public record EditData(BlockPos pos, String blockId, UUID instance, int revision, List<String> fields) {}

    public record Open(EditData data) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(CityFixtures.id("city_fixture_open"));
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of(
                (buffer, value) -> write(buffer, value.data), buffer -> new Open(read(buffer)));
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Save(EditData data) implements CustomPacketPayload {
        static final Type<Save> TYPE = new Type<>(CityFixtures.id("city_fixture_save"));
        static final StreamCodec<FriendlyByteBuf, Save> CODEC = StreamCodec.of(
                (buffer, value) -> write(buffer, value.data), buffer -> new Save(read(buffer)));
        @Override public Type<Save> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) CityFixtureEditor.open(payload.data);
        });
        registrar.playToServer(Save.TYPE, Save.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) save(player, payload.data);
        });
    }

    private static void write(FriendlyByteBuf buffer, EditData data) {
        buffer.writeBlockPos(data.pos).writeUtf(data.blockId, 64).writeUUID(data.instance)
                .writeVarInt(data.revision).writeVarInt(data.fields.size());
        for (String value : data.fields) buffer.writeUtf(value, MAX_LENGTH);
    }

    private static EditData read(FriendlyByteBuf buffer) {
        BlockPos position = buffer.readBlockPos();
        String id = buffer.readUtf(64);
        UUID instance = buffer.readUUID();
        int revision = buffer.readVarInt();
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_FIELDS) throw new io.netty.handler.codec.DecoderException("Invalid city fixture field count");
        var fields = new ArrayList<String>(count);
        for (int index = 0; index < count; index++) fields.add(buffer.readUtf(MAX_LENGTH));
        return new EditData(position, id, instance, revision, List.copyOf(fields));
    }

    public static List<Field> fields(String id) {
        return switch (id) {
            case "tram_arrival_display" -> List.of(new Field("destination", 28, false, false));
            case "sports_scoreboard" -> List.of(new Field("home", 2, true, false), new Field("away", 2, true, false));
            case "school_duty_roster" -> List.of(new Field("title", 16, false, false),
                    new Field("monday", 12, false, true), new Field("tuesday", 12, false, true),
                    new Field("wednesday", 12, false, true), new Field("thursday", 12, false, true),
                    new Field("friday", 12, false, true));
            case "clinic_queue_display" -> List.of(new Field("department", 16, false, false),
                    new Field("room", 3, true, false), new Field("queue", 3, true, true));
            default -> List.of();
        };
    }

    private static List<String> defaults(String id, String pose) {
        return switch (id) {
            case "tram_arrival_display" -> List.of(switch (pose) {
                case "express" -> "FUJISAWA";
                case "delay" -> "DELAY";
                default -> "KAMAKURA";
            });
            case "sports_scoreboard" -> switch (pose) {
                case "game" -> List.of("24", "18");
                case "final" -> List.of("58", "52");
                default -> List.of("00", "00");
            };
            case "school_duty_roster" -> List.of("日直", "", "", "", "", "");
            case "clinic_queue_display" -> switch (pose) {
                case "calling" -> List.of("診察", "02", "128");
                case "consulting" -> List.of("診療中", "02", "128");
                default -> List.of("受付", "01", "");
            };
            default -> List.of();
        };
    }

    static void open(ServerPlayer player, BlockPos pos) {
        var data = target(player, pos);
        if (data == null) return;
        var state = data.getBlockState();
        var block = (CityFixtureBlock) state.getBlock();
        String id = block.spec().id();
        List<String> values = data.hasCustomText() ? data.text() : defaults(id, block.pose(state));
        PacketDistributor.sendToPlayer(player, new Open(new EditData(pos, id, data.instance(), data.revision(), values)));
    }

    static void save(ServerPlayer player, EditData request) {
        var data = target(player, request.pos);
        if (data == null) return;
        var block = (CityFixtureBlock) data.getBlockState().getBlock();
        if (!block.spec().id().equals(request.blockId) || !data.instance().equals(request.instance) || data.revision() != request.revision) {
            player.displayClientMessage(Component.translatable("samidare.city.edit.changed"), true);
            return;
        }
        var fields = fields(request.blockId);
        if (request.fields.isEmpty()) {
            data.edit(List.of());
            return;
        }
        if (request.fields.size() != fields.size()) return;
        var values = new ArrayList<String>(fields.size());
        for (int i = 0; i < fields.size(); i++) {
            Field field = fields.get(i);
            String value = request.fields.get(i).strip();
            if ((!field.allowBlank && value.isEmpty()) || value.length() > field.limit
                    || (field.numeric && !value.chars().allMatch(c -> c >= '0' && c <= '9'))
                    || value.codePoints().anyMatch(c -> c == '§' || Character.isISOControl(c)
                            || Character.getType(c) == Character.FORMAT || Character.getType(c) == Character.SURROGATE)) {
                player.displayClientMessage(Component.translatable("samidare.city.edit.invalid"), true);
                return;
            }
            values.add(value);
        }
        data.edit(values);
    }

    private static CityFixtureEntity target(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.mayBuild() || player.isSpectator() || !level.hasChunkAt(pos) || !level.mayInteract(player, pos)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 64) return null;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CityFixtureBlock block) || !block.spec().editable() || block.part(state) != 0
                || !block.isComplete(level, state, pos)) return null;
        return level.getBlockEntity(pos) instanceof CityFixtureEntity data ? data : null;
    }

    private CityFixturePackets() {}
}
