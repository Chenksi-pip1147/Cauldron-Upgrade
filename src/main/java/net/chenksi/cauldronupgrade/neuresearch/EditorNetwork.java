package net.chenksi.cauldronupgrade.neuresearch;

import com.google.gson.Gson;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class EditorNetwork {
    static final Gson JSON=new Gson();
    private static final int CHUNK=24000;
    record Access(boolean enabled) implements CustomPacketPayload {
        static final Type<Access> ID=new Type<>(net.chenksi.cauldronupgrade.CauldronUpgrade.id("editor_access"));
        static final StreamCodec<RegistryFriendlyByteBuf,Access> CODEC=StreamCodec.of(
            (buf,access)->buf.writeBoolean(access.enabled()),buf->new Access(buf.readBoolean()));
        public Type<Access> type(){return ID;}
    }
    record Frame(int menu,int offset,boolean last,byte[] part) implements CustomPacketPayload {
        static final Type<Frame> ID=new Type<>(net.chenksi.cauldronupgrade.CauldronUpgrade.id("brew_docs"));
        static final StreamCodec<RegistryFriendlyByteBuf,Frame> CODEC=StreamCodec.of(
            (b,x)->{b.writeVarInt(x.menu);b.writeVarInt(x.offset);b.writeBoolean(x.last);b.writeByteArray(x.part);},
            b->new Frame(b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readByteArray(CHUNK)));
        public Type<Frame> type(){return ID;}
    }
    static final class Inbox {
        private ByteArrayOutputStream bytes;
        String append(Frame f){
            if(f.offset==0)bytes=new ByteArrayOutputStream();
            if(bytes==null||f.offset!=bytes.size()||f.part.length==0||bytes.size()+f.part.length>32*1024*1024){
                bytes=null;throw new IllegalArgumentException("Invalid recipe editor message");
            }
            bytes.writeBytes(f.part);
            if(!f.last)return null;
            var out=bytes.toString(StandardCharsets.UTF_8);
            bytes=null;return out;
        }
    }
    static void send(int menu,Object object,Consumer<Frame> sink){
        byte[] all=JSON.toJson(object).getBytes(StandardCharsets.UTF_8);
        for(int i=0;i<all.length;i+=CHUNK){
            int end=Math.min(i+CHUNK,all.length);
            sink.accept(new Frame(menu,i,end==all.length,Arrays.copyOfRange(all,i,end)));
        }
    }
    private static void receive(ServerPlayer p,Frame f){
        if(Studio.developer(p)&&p.containerMenu instanceof BrewMenu bm)BrewEditor.receive(p,bm,f);
    }
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("1");
        registrar.playToClient(Access.ID,Access.CODEC,(a,ctx)->ctx.enqueueWork(()->{Studio.clientEnabled=a.enabled();}));
        registrar.playBidirectional(Frame.ID,Frame.CODEC,(f,ctx)->{
            if(ctx.flow()==PacketFlow.SERVERBOUND)ctx.enqueueWork(()->{
                if(ctx.player() instanceof ServerPlayer p)receive(p,f);
            });
            else ctx.enqueueWork(()->EditorClient.receive(f));
        });
    }
}
