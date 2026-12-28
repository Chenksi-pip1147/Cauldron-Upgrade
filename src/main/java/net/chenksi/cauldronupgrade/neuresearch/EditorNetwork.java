package net.chenksi.cauldronupgrade.neuresearch;

import com.google.gson.Gson;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class EditorNetwork {
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        net.chenksi.cauldronupgrade.CauldronUpgrade.id("editor"),()->"1","1"::equals,"1"::equals);
    public static void toClient(ServerPlayer player,Object message){CHANNEL.send(PacketDistributor.PLAYER.with(()->player),message);}
    public static void toServer(Frame frame){CHANNEL.sendToServer(frame);}
    static final Gson JSON=new Gson();
    private static final int CHUNK=24000;
    record Access(boolean enabled){}
    record Frame(int menu,int offset,boolean last,byte[] part){}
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
    public static void register(){
        CHANNEL.messageBuilder(Access.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((m,b)->b.writeBoolean(m.enabled())).decoder(b->new Access(b.readBoolean()))
            .consumerMainThread((m,ctx)->{Studio.clientEnabled=m.enabled();}).add();
        CHANNEL.messageBuilder(Frame.class,1)
            .encoder((m,b)->{b.writeVarInt(m.menu);b.writeVarInt(m.offset);b.writeBoolean(m.last);b.writeByteArray(m.part);})
            .decoder(b->new Frame(b.readVarInt(),b.readVarInt(),b.readBoolean(),b.readByteArray(CHUNK)))
            .consumerMainThread((m,ctx)->{
                if(ctx.get().getDirection()==NetworkDirection.PLAY_TO_SERVER){
                    var player=ctx.get().getSender();
                    if(player!=null)receive(player,m);
                }else EditorClient.receive(m);
            }).add();
    }
}
