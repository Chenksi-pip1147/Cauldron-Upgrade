package net.chenksi.cauldronupgrade.neuitem;

import net.chenksi.cauldronupgrade.neuresearch.BrewEditor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class PotionRecipeEditorItem extends Item {
    public static PotionRecipeEditorItem instance;
    private PotionRecipeEditorItem(){super(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,ResourceLocation.parse("cauldron_upgrade:potion_recipe_editor"))).stacksTo(1).rarity(Rarity.EPIC));}
    @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
        return BrewEditor.open(level,player,hand);
    }
    @SubscribeEvent public static void register(RegisterEvent event){
        event.register(Registries.ITEM,ResourceLocation.parse("cauldron_upgrade:potion_recipe_editor"),()->instance=new PotionRecipeEditorItem());
    }
}
