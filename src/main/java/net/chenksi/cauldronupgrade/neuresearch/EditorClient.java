package net.chenksi.cauldronupgrade.neuresearch;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.*;


@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid="cauldron_upgrade",value=Dist.CLIENT)
public final class EditorClient {
    public static Runnable brewingChanged=()->{};
    @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e){
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
            net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,()->
                new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc,parent)->new net.chenksi.cauldronupgrade.neuclient.CauldronOptions(parent)));
        e.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(BrewEditor.menu,BrewScreen::new));
        var bus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.addListener(EditorClient::recipes);
        bus.addListener(EditorClient::logout);
        bus.addListener(EditorClient::toolTip);
        bus.addListener(net.chenksi.cauldronupgrade.neuclient.KettleClient::hand);
        bus.addListener(net.chenksi.cauldronupgrade.neuclient.KettleClient::tooltip);
    }
    public static void recipes(RecipesUpdatedEvent e){brewingChanged.run();}
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e){Studio.clientEnabled=false;}
    public static void toolTip(net.minecraftforge.event.entity.player.ItemTooltipEvent e){
        if(!Studio.clientEnabled&&e.getItemStack().getItem() instanceof net.chenksi.cauldronupgrade.neuitem.PotionRecipeEditorItem)
            e.getToolTip().add(Studio.label("unavailable").copy().withStyle(net.minecraft.ChatFormatting.RED));
    }
    static void receive(EditorNetwork.Frame frame){
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof StackPicker picker)picker.onClose();
        if(mc.screen instanceof BrewScreen brew&&brew.getMenu().containerId==frame.menu()){
            String data=brew.getMenu().inbox.append(frame);
            if(data!=null)brew.accept(EditorNetwork.JSON.fromJson(data,BrewStore.Reply.class));
        }
    }
}
