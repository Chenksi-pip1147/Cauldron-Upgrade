package net.chenksi.cauldronupgrade;

import net.chenksi.cauldronupgrade.config.CauldronConfig;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.chenksi.cauldronupgrade.neuitem.PotionRecipeEditorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(CauldronUpgrade.ID)
public final class CauldronUpgrade {
    public static final String ID="cauldron_upgrade";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}

    public CauldronUpgrade(IEventBus bus,ModContainer container){
        container.registerConfig(ModConfig.Type.COMMON,CauldronConfig.SPEC,"cauldron_upgrade-common.toml");
        bus.addListener(CauldronUpgrade::tab);
    }
    private static void tab(RegisterEvent event){
        event.register(Registries.CREATIVE_MODE_TAB,id("main"),()->CreativeModeTab.builder()
            .title(Component.translatable("cauldron_upgrade.configuration"))
            .icon(()->new ItemStack(Kettles.rod))
            .displayItems((params,items)->{
                items.accept(Kettles.rod);
                items.accept(Mixture.brew(new PotionContents(Potions.STRENGTH)).bucket());
                items.accept(PotionRecipeEditorItem.instance);
            }).build());
    }
}
