package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraftforge.fluids.FluidStack;

/** Container-independent liquid. Color is meaningful only for dyed water. */
public record Mixture(Contents contents,int dye) {
    public static Mixture dyed(int color){return new Mixture(null,color&0xffffff);}
    public static Mixture brew(Contents p){return new Mixture(p,0);}
    public boolean dyed(){return contents==null;}
    public int rgb(){return dyed()?dye:PotionUtils.getColor(contents.getAllEffects())&0xffffff;}
    public Component hex(){
        return Component.literal(String.format(Locale.ROOT,"#%06X",rgb())).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(rgb()));
    }
    public Component name(){
        if(dyed())return hex();
        var effects=contents.getAllEffects().iterator();
        if(!effects.hasNext()){
            return Component.translatable(contents.potion().getName("item.minecraft.potion.effect."));
        }
        var only=effects.next();
        return effects.hasNext()?Component.translatable("cauldron_upgrade.kettle.potion"):
            Component.translatable("cauldron_upgrade.kettle.single",only.getEffect().getDisplayName());
    }
    public static boolean same(Contents a,Contents b){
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
    private static final String DYE_KEY="cu_dyed_water";
    public record Contents(Potion potion,List<MobEffectInstance> customEffects) {
        public List<MobEffectInstance> getAllEffects(){return PotionUtils.getAllEffects(potion,customEffects);}
        public boolean hasEffects(){return !getAllEffects().isEmpty();}
        public ItemStack apply(ItemStack stack){
            PotionUtils.setPotion(stack,potion);
            PotionUtils.setCustomEffects(stack,customEffects);
            return stack;
        }
    }
    public static Mixture read(ItemStack s){
        if((s.is(Items.WATER_BUCKET)||s.is(Items.POTION))&&s.hasTag()&&s.getTag().contains(DYE_KEY))
            return dyed(s.getTag().getInt(DYE_KEY));
        if(s.is(Items.POTION)||s.getItem()==Kettles.bucket){
            var p=new Contents(PotionUtils.getPotion(s),PotionUtils.getCustomEffects(s));
            if(p.potion()!=Potions.WATER||p.hasEffects())return brew(p);
        }
        return null;
    }
    public static ItemStack potion(Contents p){return brew(p).bottle();}
    public ItemStack bottle(){
        var stack=new ItemStack(Items.POTION);
        if(dyed()){
            PotionUtils.setPotion(stack,Potions.WATER);
            stack.getOrCreateTag().putInt(DYE_KEY,dye);
            stack.getOrCreateTag().putInt("CustomPotionColor",dye);
        }else{
            contents.apply(stack);
            stack.setHoverName(name().copy().withStyle(style->style.withItalic(false)));
        }
        return stack;
    }
    public ItemStack bucket(){
        var stack=new ItemStack(dyed()?Items.WATER_BUCKET:Kettles.bucket);
        if(dyed())stack.getOrCreateTag().putInt(DYE_KEY,dye);
        else contents.apply(stack);
        return stack;
    }
    public FluidStack fluid(){
        return new FluidStack((dyed()?Pools.DYE:Pools.POTION).still,1000,bucket().getTag());
    }
    public static Mixture from(FluidStack s,boolean dye){
        var bucket=new ItemStack(dye?Items.WATER_BUCKET:Kettles.bucket);
        if(s.hasTag())bucket.setTag(s.getTag().copy());
        var m=read(bucket);
        return m!=null?m:dye?dyed(0x3f76e4):brew(new Contents(Potions.EMPTY,List.of()));
    }
}
