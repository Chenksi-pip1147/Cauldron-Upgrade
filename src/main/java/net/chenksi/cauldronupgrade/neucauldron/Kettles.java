package net.chenksi.cauldronupgrade.neucauldron;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import net.neoforged.neoforge.registries.*;
import static net.chenksi.cauldronupgrade.CauldronUpgrade.id;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class Kettles {
    public static Basin basin;
    public static Item bucket,rod;
    public static BlockEntityType<Vessel> tile;
    static BlockEntityType<PoolData> data;
    @SubscribeEvent public static void register(RegisterEvent e){
        Pools.POTION.add(e);
        Pools.DYE.add(e);
        e.register(Registries.BLOCK,id("infusion_cauldron"),()->basin=new Basin());
        e.register(Registries.BLOCK_ENTITY_TYPE,id("infusion_cauldron"),()->tile=BlockEntityType.Builder.of(Vessel::new,basin).build(null));
        e.register(Registries.BLOCK_ENTITY_TYPE,id("infusion"),()->data=BlockEntityType.Builder.of(PoolData::new,Pools.POTION.block,Pools.DYE.block).build(null));
        e.register(Registries.ITEM,id("brewing_rod"),()->rod=new Rod());
        e.register(Registries.ITEM,id("potion_bucket"),()->bucket=new BucketItem(Pools.POTION.still,
            new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        e.register(Registries.RECIPE_TYPE,id("cauldron_brewing"),()->Brew.TYPE);
        e.register(Registries.RECIPE_SERIALIZER,id("cauldron_brewing"),()->Brew.SERIALIZER);
        e.register(Registries.RECIPE_SERIALIZER,id("charge_rod"),()->Rod.Recharge.SERIALIZER);
    }
    @SubscribeEvent public static void capability(RegisterCapabilitiesEvent e){
        e.registerItem(Capabilities.FluidHandler.ITEM,(s,ctx)->new FluidBucketWrapper(s),bucket);
    }
}
