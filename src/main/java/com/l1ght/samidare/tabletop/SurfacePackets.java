package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.client.TabletopClient;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid="samidare")
public final class SurfacePackets {
    public enum Action { TAKE, USE, ROTATE, EDIT, OPEN }
    public record Click(BlockPos pos, long revision, int index, Action action, String text) implements CustomPacketPayload {
        static final Type<Click> TYPE=new Type<>(Tabletop.key("tabletop_action"));
        static final StreamCodec<FriendlyByteBuf, Click> CODEC=StreamCodec.of((b,c)->b.writeBlockPos(c.pos).writeLong(c.revision)
                .writeByte(c.index).writeEnum(c.action).writeUtf(c.text,32),
                b->new Click(b.readBlockPos(),b.readLong(),b.readByte(),b.readEnum(Action.class),b.readUtf(32)));
        @Override public Type<Click> type() { return TYPE; }
    }
    /** A row is a complete replacement, not a diff. No dependency on earlier packet revisions. */
    private record Row(BlockPos pos,CompoundTag tag) implements CustomPacketPayload {
        static final Type<Row> TYPE=new Type<>(Tabletop.key("tabletop_row"));
        static final StreamCodec<FriendlyByteBuf,Row> CODEC=StreamCodec.of((b,r)->b.writeBlockPos(r.pos).writeNbt(r.tag),
                b->new Row(b.readBlockPos(),b.readNbt()));
        @Override public Type<Row> type() { return TYPE; }
        void apply(Level level) {
            var chunk=SurfaceStore.chunk(level,pos);
            if (chunk==null) return;
            SurfaceStore.put(chunk,pos,tag==null ? null : SurfaceStore.Tray.load(tag));
            var s=level.getBlockState(pos);
            level.sendBlockUpdated(pos,s,s,2);
        }
    }
    static void register(RegisterPayloadHandlersEvent event) {
        var r=event.registrar("1");
        r.playToClient(Row.TYPE,Row.CODEC,(row,ctx)->row.apply(ctx.player().level()));
        r.playBidirectional(Click.TYPE,Click.CODEC,(msg,ctx)->{
            if (ctx.player() instanceof ServerPlayer player) SurfaceActions.click(player,msg);
            else if (FMLEnvironment.dist.isClient() && msg.action==Action.OPEN) TabletopClient.open(msg);
        });
    }
    static void changed(ServerLevel level,BlockPos pos,SurfaceStore.Tray tray) {
        PacketDistributor.sendToPlayersTrackingChunk(level,new ChunkPos(pos),new Row(pos.immutable(),tray==null?null:tray.save()));
    }
    @SubscribeEvent public static void sent(ChunkWatchEvent.Sent event) {
        var store=SurfaceStore.find(event.getChunk());
        if (store!=null) store.each((pos,tray)->PacketDistributor.sendToPlayer(event.getPlayer(),new Row(pos,tray.save())));
    }
    private SurfacePackets() {}
}
