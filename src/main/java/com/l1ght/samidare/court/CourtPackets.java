package com.l1ght.samidare.court;

import com.l1ght.samidare.Samidare;
import com.l1ght.samidare.client.CourtClient;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static com.l1ght.samidare.court.CourtGeometry.*;

@EventBusSubscriber(modid=Samidare.MOD_ID)
public final class CourtPackets {
    private CourtPackets() {}
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> packet(String id) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Samidare.MOD_ID,"court_"+id));
    }
    /** One aim per click. The server binds earlier clicks to the player, dimension and draft. */
    public record Click(long draft,int step,Mode mode,BlockPos floor,int x,int z,int width,int snap,int gap,int copies,long target) implements CustomPacketPayload {
        static final Type<Click> TYPE=packet("click");
        static final StreamCodec<FriendlyByteBuf,Click> CODEC=StreamCodec.of((b,c)->b.writeLong(c.draft).writeByte(c.step).writeEnum(c.mode)
                .writeBlockPos(c.floor).writeByte(c.x).writeByte(c.z).writeByte(c.width).writeByte(c.snap).writeShort(c.gap).writeByte(c.copies).writeLong(c.target),
                b->new Click(b.readLong(),b.readByte(),b.readEnum(Mode.class),b.readBlockPos(),b.readByte(),b.readByte(),b.readByte(),b.readByte(),b.readShort(),b.readByte(),b.readLong()));
        @Override public Type<Click> type() { return TYPE; }
        public Point point() { return new Point(floor.getX()+x/32d,floor.getZ()+z/32d); }
        public static Click undo() { return new Click(0,-1,Mode.ERASE,BlockPos.ZERO,0,0,0,0,0,0,0); }
    }
    record Result(long draft,String message) implements CustomPacketPayload {
        static final Type<Result> TYPE=packet("result");
        static final StreamCodec<FriendlyByteBuf,Result> CODEC=StreamCodec.of((b,r)->b.writeLong(r.draft).writeUtf(r.message,32),b->new Result(b.readLong(),b.readUtf(32)));
        @Override public Type<Result> type() { return TYPE; }
    }
    private record Update(int x,int z,boolean full,CompoundTag payload) implements CustomPacketPayload {
        static final Type<Update> TYPE=packet("lines");
        static final StreamCodec<FriendlyByteBuf,Update> CODEC=StreamCodec.of((b,p)->b.writeInt(p.x).writeInt(p.z).writeBoolean(p.full).writeNbt(p.payload),
                b->new Update(b.readInt(),b.readInt(),b.readBoolean(),b.readNbt()));
        @Override public Type<Update> type() { return TYPE; }
    }
    static void register(RegisterPayloadHandlersEvent event) {
        var r=event.registrar("1");
        r.playToServer(Click.TYPE,Click.CODEC,(c,ctx)->{
            var response=CourtTool.click((net.minecraft.server.level.ServerPlayer)ctx.player(),c);
            if(response!=null) ctx.reply(new Result(c.draft,response));
        });
        r.playToClient(Result.TYPE,Result.CODEC,(result,ctx)->CourtClient.result(result.draft,result.message));
        r.playToClient(Update.TYPE,Update.CODEC,(p,ctx)->{
            var level=ctx.player().level(); var c=level.getChunkSource().getChunkNow(p.x,p.z);
            if(c!=null && p.payload!=null && p.payload.get("lines") instanceof ListTag rows)
                CourtStore.sync(level,c,p.full,rows);
        });
    }
    static void changed(ServerLevel l,LevelChunk chunk,List<CourtStore.Part> changes) {
        var t=new CompoundTag(); t.put("lines",CourtStore.rows(changes)); var p=chunk.getPos();
        PacketDistributor.sendToPlayersTrackingChunk(l,p,new Update(p.x,p.z,false,t));
    }
    @SubscribeEvent public static void watch(ChunkWatchEvent.Sent e) {
        var store=CourtStore.find(e.getChunk()); if(store==null) return;
        var t=new CompoundTag(); t.put("lines",store.all()); var p=e.getChunk().getPos();
        PacketDistributor.sendToPlayer(e.getPlayer(),new Update(p.x,p.z,true,t));
    }
}
