package net.chenksi.cauldronupgrade;
import java.util.List;

import net.chenksi.cauldronupgrade.config.CauldronConfig;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.chenksi.cauldronupgrade.neuitem.PotionRecipeEditorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;

@Mod(CauldronUpgrade.ID)
public final class CauldronUpgrade {
    public static final String ID="cauldron_upgrade";
    public static ResourceLocation id(String path){return new ResourceLocation(ID,path);}

    public CauldronUpgrade(){
        if(net.minecraftforge.fml.ModList.get().isLoaded("soul_resonance"))
            throw new IllegalStateException("Cauldron Upgrade and Soul Resonance both modify cauldrons. Install only one of these mods.");
        var container=net.minecraftforge.fml.ModLoadingContext.get();
        var bus=net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener(net.chenksi.cauldronupgrade.neuresearch.Studio::sourcePack);
        net.chenksi.cauldronupgrade.neuresearch.EditorNetwork.register();
        container.registerConfig(ModConfig.Type.COMMON,CauldronConfig.SPEC,"cauldron_upgrade-common.toml");
        bus.addListener(CauldronUpgrade::tab);
    }
    private static void tab(RegisterEvent event){
        event.register(Registries.CREATIVE_MODE_TAB,id("main"),()->CreativeModeTab.builder()
            .title(Component.translatable("cauldron_upgrade.configuration"))
            .icon(()->new ItemStack(Kettles.rod))
            .displayItems((params,items)->{
                items.accept(Kettles.rod);
                items.accept(Mixture.brew(new Mixture.Contents(Potions.STRENGTH,List.of())).bucket());
                items.accept(PotionRecipeEditorItem.instance);
            }).build());
    }
}
