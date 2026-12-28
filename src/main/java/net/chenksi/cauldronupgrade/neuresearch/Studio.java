package net.chenksi.cauldronupgrade.neuresearch;

import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class Studio {
    static boolean allowed(ServerPlayer p){return p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_MODERATOR)||p.level().getServer().isSingleplayerOwner(p.nameAndId());}
    private static final Set<UUID> dev=new HashSet<>();
    private static boolean busy;
    static boolean busy(){return busy;}
    // The client flag only controls presentation. All server operations check the live session.
    static boolean clientEnabled;
    public static boolean developer(ServerPlayer p){return dev.contains(p.getUUID())&&allowed(p);}
    public static boolean canUse(Player player){
        if(player instanceof ServerPlayer p){
            if(developer(p))return true;
            p.sendOverlayMessage(label("require_dev").copy().withStyle(net.minecraft.ChatFormatting.RED));
            return false;
        }
        return player.level().isClientSide()&&clientEnabled;
    }
    private static void accessChanged(ServerPlayer p,boolean on){
        if(!on&&p.containerMenu instanceof BrewMenu)p.closeContainer();
        PacketDistributor.sendToPlayer(p,new EditorNetwork.Access(on));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            dev.remove(p.getUUID());
            accessChanged(p,false);
        }
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p&&dev.contains(p.getUUID())&&!allowed(p)){
            dev.remove(p.getUUID());
            accessChanged(p,false);
        }
    }
    static Component label(String key){return Component.translatable("studio.cauldron_upgrade."+key);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)dev.remove(p.getUUID());
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){busy=false;dev.clear();BrewStore.reset();}
    @SubscribeEvent public static void command(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("srlreload")
            .requires(s->s.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_MODERATOR)||s.getEntity() instanceof ServerPlayer p&&allowed(p))
            .executes(c->reload(c.getSource())));
        e.getDispatcher().register(Commands.literal("srldev").requires(s->s.getEntity() instanceof ServerPlayer p&&allowed(p))
            .executes(c->{
                var p=c.getSource().getPlayerOrException();
                boolean on=dev.add(p.getUUID());
                if(!on)dev.remove(p.getUUID());
                accessChanged(p,on);
                p.sendSystemMessage(label(on?"dev_on":"dev_off"));return 1;
            }));
    }
    @SubscribeEvent public static void sync(OnDatapackSyncEvent e){
        if(e.getPlayer()!=null)return;
        BrewStore.reset();
        for(var player:e.getPlayerList().getPlayers()){
            if(player.containerMenu instanceof BrewMenu m&&m.stillValid(player))BrewEditor.respond(player,m.containerId,null);
        }
    }
    @SubscribeEvent public static void sourcePack(AddPackFindersEvent event){
        if(event.getPackType()!=net.minecraft.server.packs.PackType.SERVER_DATA)return;
        var resources=StudioPack.projectResources();
        if(resources!=null)event.addRepositorySource(sink->sink.accept(StudioSource.create(resources)));
    }
    static int reload(CommandSourceStack source){
        var server=source.getServer();
        if(busy){source.sendFailure(label("busy"));return 0;}
        var packs=server.getPackRepository();
        packs.reload();
        var ids=new ArrayList<>(packs.getSelectedIds());
        boolean project=StudioPack.projectResources()!=null;
        String id=project?StudioSource.ID:"file/"+StudioPack.NAME;
        if(packs.getPack(id)!=null){ids.remove(id);ids.add(id);}
        else if(project||StudioPack.exists(server)){source.sendFailure(label("failed"));return 0;}
        busy=true;
        try{
            server.reloadResources(ids).whenCompleteAsync((v,error)->{
                busy=false;
                if(error==null){
                    int count=server.getRecipeManager().recipeMap().byType(net.chenksi.cauldronupgrade.neucauldron.Brew.TYPE).size();
                    source.sendSuccess(()->BrewEditor.msg("loaded",count),true);
                }else{
                    com.mojang.logging.LogUtils.getLogger().error("Brewing reload failed",error);
                    source.sendFailure(label("failed"));
                }
            },server);
        }catch(RuntimeException ex){busy=false;throw ex;}
        return 1;
    }
}
