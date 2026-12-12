package com.l1ght.samidare.board;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.board.DirectionBoardBlock.Arrow;
import com.l1ght.samidare.board.DirectionBoardBlock.Text;
import com.l1ght.samidare.client.DirectionBoardEditor;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class DirectionBoardPackets {
    public record Edit(BlockPos clicked, UUID revision, Text text) implements CustomPacketPayload {
        private static final Type<Edit> TYPE = new Type<>(id("direction_board_edit"));
        private static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of(
                (buf, edit) -> writeText(buf.writeBlockPos(edit.clicked).writeUUID(edit.revision), edit.text),
                buf -> new Edit(buf.readBlockPos(), buf.readUUID(), readText(buf)));

        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Open(BlockPos clicked, int width, int height, UUID revision, Text text) implements CustomPacketPayload {
        private static final Type<Open> TYPE = new Type<>(id("direction_board_open"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of(
                (buf, open) -> {
                    buf.writeBlockPos(open.clicked).writeByte(open.width).writeByte(open.height);
                    writeText(buf.writeUUID(open.revision), open.text);
                },
                buf -> new Open(buf.readBlockPos(), buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readUUID(), readText(buf)));

        @Override public Type<Open> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) apply(player, payload);
        });
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> {
            if (FMLEnvironment.dist.isClient()) DirectionBoardEditor.open(payload);
        });
    }

    static void open(ServerPlayer player, BlockPos clicked) {
        var sign = target(player, clicked);
        if (sign != null && sign.getBlockState().getBlock() instanceof DirectionBoardBlock board) {
            PacketDistributor.sendToPlayer(player, new Open(clicked, board.w, board.h, sign.revision(), sign.text()));
        }
    }

    private static void apply(ServerPlayer player, Edit edit) {
        var sign = target(player, edit.clicked);
        if (sign == null) return;
        if (!sign.revision().equals(edit.revision)) {
            player.displayClientMessage(Component.translatable("screen.samidare.direction_board.changed"), true);
            return;
        }
        if (!(sign.getBlockState().getBlock() instanceof DirectionBoardBlock board)) return;
        var text = edit.text;
        if (!text.primary().equals(clean(text.primary(), Text.PRIMARY_LIMIT))
                || !text.secondary().equals(clean(text.secondary(), Text.PRIMARY_LIMIT))
                || (!board.supportsSecondLine() && !text.secondary().isEmpty())
                || !text.english().equals(clean(text.english(), Text.ENGLISH_LIMIT))) {
            player.displayClientMessage(Component.translatable("samidare.board.invalid"), true);
            return;
        }
        var changed = new Text(text.primary().strip(), text.secondary().strip(), text.english().strip(), text.arrow());
        if (!changed.equals(sign.text())) sign.setText(changed);
    }

    private static DirectionBoardBlock.Entity target(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.mayBuild() || player.isSpectator() || !level.hasChunkAt(pos)
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 64) return null;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DirectionBoardBlock board)) return null;
        BlockPos anchor = board.anchorPos(state, pos);
        if (!board.isComplete(level, state, anchor)
                || board.cells(state, anchor).stream().anyMatch(cell -> !level.mayInteract(player, cell))) return null;
        return level.getBlockEntity(anchor) instanceof DirectionBoardBlock.Entity sign ? sign : null;
    }

    static String clean(String text, int limit) {
        int end = Math.min(text.length(), limit);
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) end--;
        StringBuilder result = new StringBuilder(end);
        text.substring(0, end).codePoints().forEach(code -> {
            if (code != '§' && !Character.isISOControl(code)
                    && Character.getType(code) != Character.FORMAT && Character.getType(code) != Character.SURROGATE
                    && code != 0x2028 && code != 0x2029) result.appendCodePoint(code);
        });
        return result.toString();
    }

    private static Text readText(FriendlyByteBuf buf) {
        return new Text(buf.readUtf(Text.PRIMARY_LIMIT), buf.readUtf(Text.PRIMARY_LIMIT),
                buf.readUtf(Text.ENGLISH_LIMIT), buf.readEnum(Arrow.class));
    }

    private static void writeText(FriendlyByteBuf buf, Text text) {
        buf.writeUtf(text.primary(), Text.PRIMARY_LIMIT).writeUtf(text.secondary(), Text.PRIMARY_LIMIT)
                .writeUtf(text.english(), Text.ENGLISH_LIMIT).writeEnum(text.arrow());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID, path);
    }

    private DirectionBoardPackets() {}
}
