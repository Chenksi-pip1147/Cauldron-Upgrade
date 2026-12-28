package net.chenksi.cauldronupgrade.neucauldron;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin("cauldron_upgrade")
public final class KettleJade implements IWailaPlugin,IBlockComponentProvider {
    @Override public void registerClient(IWailaClientRegistration reg){reg.registerBlockComponent(this,Basin.class);}
    @Override public ResourceLocation getUid(){return new ResourceLocation("cauldron_upgrade:cauldron");}
    @Override public void appendTooltip(ITooltip tip,BlockAccessor access,IPluginConfig config){
        if(!(access.getBlockEntity() instanceof Vessel v))return;
        if(v.brewing()){
            tip.add(Component.translatable("cauldron_upgrade.kettle.brewing",v.progress()).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xffbf65)));
            return;
        }
        var m=v.liquid();
        if(m==null)return;
        tip.add(m.name());
        if(!m.dyed()){
            for(var effect:m.contents().getAllEffects()){
                Component label=Component.translatable(effect.getDescriptionId());
                if(effect.getAmplifier()>0)label=Component.translatable("potion.withAmplifier",label,
                    Component.translatable("potion.potency."+effect.getAmplifier()));
                tip.add(effect.endsWithin(19)?Component.translatable("cauldron_upgrade.kettle.short",label,effect.getDuration()):
                    Component.translatable("potion.withDuration",label,net.minecraft.world.effect.MobEffectUtil.formatDuration(effect,1)));
            }
        }
        tip.add(Component.literal(java.math.BigDecimal.valueOf(v.units()).divide(java.math.BigDecimal.valueOf(3),2,
            java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()+" / 1000 mB").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0xadc9da)));
    }
}
