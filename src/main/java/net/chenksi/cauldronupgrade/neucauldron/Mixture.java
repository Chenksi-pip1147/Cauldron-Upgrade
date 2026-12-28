package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.fluids.FluidStack;

/** Container-independent liquid. Color is meaningful only for dyed water. */
public record Mixture(PotionContents contents,int dye) {
    public static Mixture dyed(int color){return new Mixture(null,color&0xffffff);}
    public static Mixture brew(PotionContents p){return new Mixture(new PotionContents(p.potion(),Optional.empty(),p.customEffects()),0);}
    public boolean dyed(){return contents==null;}
    public int rgb(){return dyed()?dye:PotionContents.getColor(contents.getAllEffects())&0xffffff;}
    public Component hex(){
        return Component.literal(String.format(Locale.ROOT,"#%06X",rgb())).withColor(rgb());
    }
    public Component name(){
        if(dyed())return hex();
        var effects=contents.getAllEffects().iterator();
        if(!effects.hasNext()){
            return Component.translatable(contents.potion().isPresent()?
                Potion.getName(contents.potion(),"item.minecraft.potion.effect."):"cauldron_upgrade.kettle.potion");
        }
        var only=effects.next();
        return effects.hasNext()?Component.translatable("cauldron_upgrade.kettle.potion"):
            Component.translatable("cauldron_upgrade.kettle.single",only.getEffect().value().getDisplayName());
    }
    public static boolean same(PotionContents a,PotionContents b){
        if(!a.hasEffects()||!b.hasEffects())return a.potion().equals(b.potion())&&a.hasEffects()==b.hasEffects();
        var left=new ArrayList<MobEffectInstance>();
        a.getAllEffects().forEach(left::add);
        for(var effect:b.getAllEffects()){
            int i=0;
            for(;i<left.size();i++){
                var e=left.get(i);
                if(e.getEffect().equals(effect.getEffect())&&e.getAmplifier()==effect.getAmplifier()
                    &&e.getDuration()==effect.getDuration())break;
            }
            if(i==left.size())return false;
            left.remove(i);
        }
        return left.isEmpty();
    }
    public static int mix(int a,int b){return (a&b)+(((a^b)&0xfefefe)>>>1);}
    public static Mixture read(ItemStack s){
        if(s.is(Items.WATER_BUCKET)||s.is(Items.POTION)){
            var color=s.get(DataComponents.DYED_COLOR);
            if(color!=null)return dyed(color.rgb());
        }
        if(s.is(Items.POTION)||s.getItem()==Kettles.bucket){
            var p=s.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY);
            if(!p.is(Potions.WATER)||p.hasEffects())return brew(p);
        }
        return null;
    }
    public static ItemStack potion(PotionContents p){return brew(p).bottle();}
    public ItemStack bottle(){
        ItemStack s=new ItemStack(Items.POTION);
        if(dyed()){
            s.set(DataComponents.DYED_COLOR,new DyedItemColor(dye,false));
            s.set(DataComponents.POTION_CONTENTS,new PotionContents(Optional.of(Potions.WATER),Optional.of(dye),List.of()));
        }else{
            s.set(DataComponents.POTION_CONTENTS,contents);
            // ITEM_NAME does not override PotionItem.getName on all clients.
            s.set(DataComponents.CUSTOM_NAME,name().copy().withStyle(style->style.withItalic(false)));
        }
        return s;
    }
    public ItemStack bucket(){
        ItemStack s=new ItemStack(dyed()?Items.WATER_BUCKET:Kettles.bucket);
        if(dyed())s.set(DataComponents.DYED_COLOR,new DyedItemColor(dye,false));
        else s.set(DataComponents.POTION_CONTENTS,contents);
        return s;
    }
    public FluidStack fluid(){
        FluidStack f=new FluidStack((dyed()?Pools.DYE:Pools.POTION).still,1000);
        if(dyed())f.set(DataComponents.DYED_COLOR,new DyedItemColor(dye,false));
        else f.set(DataComponents.POTION_CONTENTS,contents);
        return f;
    }
    public static Mixture from(FluidStack s,boolean dye){
        return dye?dyed(s.getOrDefault(DataComponents.DYED_COLOR,new DyedItemColor(0x3f76e4,false)).rgb()):
            brew(s.getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY));
    }
}
