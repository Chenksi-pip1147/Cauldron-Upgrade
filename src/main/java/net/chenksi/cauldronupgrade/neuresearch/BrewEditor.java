package net.chenksi.cauldronupgrade.neuresearch;

import java.util.*;
import net.chenksi.cauldronupgrade.neuitem.PotionRecipeEditorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.RegisterEvent;

@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid="cauldron_upgrade")
public final class BrewEditor {
    static MenuType<BrewMenu> menu;
    static Component msg(String key,Object... args){return Component.translatable("cauldron_upgrade.brew_editor."+key,args);}
    static boolean held(ItemStack s){return s.is(PotionRecipeEditorItem.instance);}
    @SubscribeEvent public static void register(RegisterEvent e){
        e.register(Registries.MENU,net.chenksi.cauldronupgrade.CauldronUpgrade.id("potion_recipe_editor"),()->menu=new MenuType<>(BrewMenu::new,FeatureFlags.DEFAULT_FLAGS));
    }
    public static InteractionResultHolder<ItemStack> open(Level level,Player player,InteractionHand hand){
        ItemStack held=player.getItemInHand(hand);
        if(player.isSpectator()||!held(held))return InteractionResultHolder.fail(held);
        if(!Studio.canUse(player))return InteractionResultHolder.fail(held);
        if(player instanceof ServerPlayer p&&p.containerMenu==p.inventoryMenu){
            p.openMenu(new SimpleMenuProvider((i,inv,user)->new BrewMenu(i,inv),held.getHoverName()))
                .ifPresent(i->respond(p,i,null));
        }
        return InteractionResultHolder.sidedSuccess(held,level.isClientSide);
    }
    static void receive(ServerPlayer p,BrewMenu m,EditorNetwork.Frame frame){
        if(m.containerId!=frame.menu()||!m.stillValid(p))return;
        try{
            String json=m.inbox.append(frame);
            if(json!=null)respond(p,m.containerId,Objects.requireNonNull(EditorNetwork.JSON.fromJson(json,BrewStore.Request.class)));
        }catch(RuntimeException e){reply(p,m.containerId,new BrewStore.Reply("invalid",null));}
    }
    static void respond(ServerPlayer p,int id,BrewStore.Request req){
        try{
            reply(p,id,Studio.busy()&&req!=null?new BrewStore.Reply("busy",null):BrewStore.handle(p,req));
        }catch(java.io.IOException ex){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot access brewing recipes",ex);
            reply(p,id,new BrewStore.Reply("io",null));
        }catch(Exception e){
            com.mojang.logging.LogUtils.getLogger().warn("Cannot process potion recipe",e);
            reply(p,id,new BrewStore.Reply("invalid",null));
        }
    }
    private static void reply(ServerPlayer p,int id,BrewStore.Reply reply){
        EditorNetwork.send(id,reply,f->EditorNetwork.toClient(p,f));
    }
}
