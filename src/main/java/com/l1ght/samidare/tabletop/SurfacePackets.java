package com.l1ght.samidare.tabletop;

import com.l1ght.samidare.client.TabletopClient;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import com.l1ght.samidare.platform.StreamCodec;
import com.l1ght.samidare.platform.Message;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.l1ght.samidare.platform.Messages;

@EventBusSubscriber(modid="samidare")
public final class SurfacePackets {
    public enum Action { TAKE, USE, ROTATE, EDIT, OPEN }
    public record Click(BlockPos pos, long revision, int index, Action action, String text) implements Message {
        static final Type<Click> TYPE=new Type<>(Tabletop.key("tabletop_action"));
        static final StreamCodec<FriendlyByteBuf, Click> CODEC=StreamCodec.of((b,c)->{b.writeBlockPos(c.pos);b.writeLong(c.revision);b.writeByte(c.index);b.writeEnum(c.action);b.writeUtf(c.text,32);},
                b->new Click(b.readBlockPos(),b.readLong(),b.readByte(),b.readEnum(Action.class),b.readUtf(32)));
        @Override public Type<Click> type() { return TYPE; }
    }
    /** A row is a complete replacement, not a diff. No dependency on earlier packet revisions. */
    private record Row(BlockPos pos,CompoundTag tag) implements Message {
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
    record Open(Click click) implements Message {
        static final Type<Open> TYPE=new Type<>(Tabletop.key("tabletop_open"));
        static final StreamCodec<FriendlyByteBuf,Open> CODEC=StreamCodec.of((b,o)->Click.CODEC.encode(b,o.click),b->new Open(Click.CODEC.decode(b)));
        @Override public Type<Open> type() { return TYPE; }
    }
    public static void register(Messages r) {
        r.playToClient(Row.TYPE,Row.class,Row.CODEC,(row,ctx)->Client.receive(row));
        r.playToClient(Open.TYPE,Open.class,Open.CODEC,(msg,ctx)->Client.open(msg.click));
        r.playToServer(Click.TYPE,Click.class,Click.CODEC,(msg,ctx)->{
            if (ctx.player() instanceof ServerPlayer player) SurfaceActions.click(player,msg);
        });
    }
    private static class Client {
        static void receive(Row row) {
            var level=net.minecraft.client.Minecraft.getInstance().level;
            if (level!=null) row.apply(level);
        }
        static void open(Click click) { if (click.action==Action.OPEN) TabletopClient.open(click); }
    }
    static void changed(ServerLevel level,BlockPos pos,SurfaceStore.Tray tray) {
        Row row=new Row(pos.immutable(),tray==null?null:tray.save());
        for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(pos),false)) Messages.sendToPlayer(player,row);
    }
    public static void snapshot(ServerPlayer player,net.minecraft.world.level.chunk.LevelChunk chunk) {
        var store=SurfaceStore.find(chunk);
        if (store!=null) store.each((pos,tray)->Messages.sendToPlayer(player,new Row(pos,tray.save())));
    }
    @SubscribeEvent public static void sent(ChunkWatchEvent.Watch event) { snapshot(event.getPlayer(),event.getChunk()); }
    private SurfacePackets() {}
}
