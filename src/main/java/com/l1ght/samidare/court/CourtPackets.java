package com.l1ght.samidare.court;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.CourtClient;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import com.l1ght.samidare.platform.StreamCodec;
import com.l1ght.samidare.platform.Message;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkWatchEvent;
import com.l1ght.samidare.platform.Messages;
import static com.l1ght.samidare.court.CourtGeometry.*;

@EventBusSubscriber(modid=Samidare.MOD_ID)
public final class CourtPackets {
    private CourtPackets() {}
    private static <T extends Message> Message.Type<T> packet(String id) {
        return new Message.Type<>(new ResourceLocation(Samidare.MOD_ID,"court_"+id));
    }
    /** One aim per click. The server binds earlier clicks to the player, dimension and draft. */
    public record Click(long draft,int step,Mode mode,BlockPos floor,int x,int z,int width,int snap,int gap,int copies,long target) implements Message {
        static final Type<Click> TYPE=packet("click");
        static final StreamCodec<FriendlyByteBuf,Click> CODEC=StreamCodec.of((b,c)->{b.writeLong(c.draft).writeByte(c.step); b.writeEnum(c.mode)
                .writeBlockPos(c.floor).writeByte(c.x).writeByte(c.z).writeByte(c.width).writeByte(c.snap).writeShort(c.gap).writeByte(c.copies).writeLong(c.target);},
                b->new Click(b.readLong(),b.readByte(),b.readEnum(Mode.class),b.readBlockPos(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),b.readShort(),b.readByte(),b.readLong()));
        @Override public Type<Click> type() { return TYPE; }
        public Point point() { return new Point(floor.getX()+x/32d,floor.getZ()+z/32d); }
        public static Click undo() { return new Click(0,-1,Mode.ERASE,BlockPos.ZERO,0,0,0,0,0,0,0); }
    }
    record Result(long draft,String message) implements Message {
        static final Type<Result> TYPE=packet("result");
        static final StreamCodec<FriendlyByteBuf,Result> CODEC=StreamCodec.of((b,r)->{b.writeLong(r.draft);b.writeUtf(r.message,32);},b->new Result(b.readLong(),b.readUtf(32)));
        @Override public Type<Result> type() { return TYPE; }
    }
    private record Update(int x,int z,boolean full,CompoundTag payload) implements Message {
        static final Type<Update> TYPE=packet("lines");
        static final StreamCodec<FriendlyByteBuf,Update> CODEC=StreamCodec.of((b,p)->{b.writeInt(p.x).writeInt(p.z).writeBoolean(p.full);b.writeNbt(p.payload);},
                b->new Update(b.readInt(),b.readInt(),b.readBoolean(),b.readNbt()));
        @Override public Type<Update> type() { return TYPE; }
    }
    public static void register(Messages event) {
        var r=event;
        r.playToServer(Click.TYPE,Click.class,Click.CODEC,(c,ctx)->{
            var response=CourtTool.click((net.minecraft.server.level.ServerPlayer)ctx.player(),c);
            if(response!=null) Messages.sendToPlayer((net.minecraft.server.level.ServerPlayer)ctx.player(),new Result(c.draft,response));
        });
        r.playToClient(Result.TYPE,Result.class,Result.CODEC,(result,ctx)->Client.result(result));
        r.playToClient(Update.TYPE,Update.class,Update.CODEC,(p,ctx)->Client.receive(p));
    }
    private static final class Client {
        static void result(Result result) { CourtClient.result(result.draft,result.message); }
        static void receive(Update p) {
            var level=net.minecraft.client.Minecraft.getInstance().level;
            if(level==null) return;
            var c=level.getChunkSource().getChunkNow(p.x,p.z);
            if(c!=null && p.payload!=null && p.payload.get("lines") instanceof ListTag rows)
                CourtStore.sync(level,c,p.full,rows);
        }
    }
    static void changed(ServerLevel l,LevelChunk chunk,List<CourtStore.Part> changes) {
        var t=new CompoundTag(); t.put("lines",CourtStore.rows(changes)); var p=chunk.getPos();
        var update=new Update(p.x,p.z,false,t);
        for (var player : l.getChunkSource().chunkMap.getPlayers(p,false)) Messages.sendToPlayer(player,update);
    }
    public static void snapshot(net.minecraft.server.level.ServerPlayer player,LevelChunk chunk) {
        var store=CourtStore.find(chunk); if(store==null) return;
        var t=new CompoundTag(); t.put("lines",store.all()); var p=chunk.getPos();
        Messages.sendToPlayer(player,new Update(p.x,p.z,true,t));
    }
    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e) { snapshot(e.getPlayer(),e.getChunk()); }
}
