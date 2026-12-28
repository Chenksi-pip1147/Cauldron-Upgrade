package net.chenksi.cauldronupgrade.neuresearch;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@EventBusSubscriber(modid="cauldron_upgrade",value=Dist.CLIENT)
public final class EditorClient {
    public static Runnable brewingChanged=()->{};
    @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){
        net.neoforged.fml.ModList.get().getModContainerById("cauldron_upgrade").orElseThrow()
            .registerExtensionPoint(IConfigScreenFactory.class,(container,parent)->new net.chenksi.cauldronupgrade.neuclient.CauldronOptions(parent));
    }
    @SubscribeEvent public static void recipes(RecipesReceivedEvent e){
        var type=net.chenksi.cauldronupgrade.neucauldron.Brew.TYPE;
        if(e.getRecipeTypes().contains(type)){
            net.chenksi.cauldronupgrade.neucauldron.Brew.synced=java.util.List.copyOf(e.getRecipeMap().byType(type));
            brewingChanged.run();
        }}
    @SubscribeEvent public static void screens(net.neoforged.neoforge.registries.RegisterEvent e){
        e.register(net.minecraft.client.core.registries.ClientRegistries.MENU_SCREEN,net.chenksi.cauldronupgrade.CauldronUpgrade.id("potion_recipe_editor"),()->(net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<BrewMenu,BrewScreen>)BrewScreen::new);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){Studio.clientEnabled=false;net.chenksi.cauldronupgrade.neucauldron.Brew.synced=java.util.List.of();}
    @SubscribeEvent public static void toolTip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
        if(!Studio.clientEnabled&&e.getItemStack().getItem() instanceof net.chenksi.cauldronupgrade.neuitem.PotionRecipeEditorItem)
            e.getToolTip().add(Studio.label("unavailable").copy().withStyle(net.minecraft.ChatFormatting.RED));
    }
    static void receive(EditorNetwork.Frame frame){
        var mc=Minecraft.getInstance();
        if(mc.gui.screen() instanceof StackPicker picker)picker.onClose();
        if(mc.gui.screen() instanceof BrewScreen brew&&brew.getMenu().containerId==frame.menu()){
            String data=brew.getMenu().inbox.append(frame);
            if(data!=null)brew.accept(EditorNetwork.JSON.fromJson(data,BrewStore.Reply.class));
        }
    }
}
