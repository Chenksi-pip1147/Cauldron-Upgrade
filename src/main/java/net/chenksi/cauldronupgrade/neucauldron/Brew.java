package net.chenksi.cauldronupgrade.neucauldron;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.chenksi.cauldronupgrade.neurecipe.StackRule;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.Container;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import com.google.gson.*;

public record Brew(ResourceLocation id,List<StackRule> inputs,int powder,Output result) implements Recipe<Container> {
    public record Effect(MobEffect id,int duration,int amplifier) {
        MobEffectInstance instance(){return new MobEffectInstance(id,duration,amplifier);}
    }
    public record Output(List<Effect> effects) {
        public Mixture.Contents potion(){
            var instances=effects.stream().map(Effect::instance).toList();
            for(var p:BuiltInRegistries.POTION)if(instances.equals(p.getEffects()))return new Mixture.Contents(p,List.of());
            return new Mixture.Contents(Potions.EMPTY,instances);
        }
    }
    public List<Item> ingredients(){return inputs.stream().map(StackRule::item).toList();}
    public static final RecipeType<Brew> TYPE=new RecipeType<>(){
        @Override public String toString(){return "cauldron_upgrade:cauldron_brewing";}
    };
    private static int bounded(JsonObject o,String name,int fallback,int min,int max){
        if(!o.has(name)&&fallback>=min)return fallback;
        int n=o.get(name).getAsBigDecimal().intValueExact();
        if(n<min||n>max)throw new JsonSyntaxException(name+" out of bounds");
        return n;
    }
    public static final RecipeSerializer<Brew> SERIALIZER=new RecipeSerializer<>(){
        public Brew fromJson(ResourceLocation id,JsonObject doc){
            var ingredients=new ArrayList<StackRule>();
            for(var value:doc.getAsJsonArray("ingredients")){
                if(value.isJsonPrimitive())ingredients.add(StackRule.read(value.getAsString(),null,null));
                else{
                    var obj=value.getAsJsonObject();
                    ingredients.add(StackRule.read(obj.get("id").getAsString(),obj.getAsJsonObject("components"),null));
                }
            }
            var effects=new ArrayList<Effect>();
            for(var value:doc.getAsJsonObject("result").getAsJsonArray("effects")){
                var obj=value.getAsJsonObject();
                var type=BuiltInRegistries.MOB_EFFECT.getOptional(new ResourceLocation(obj.get("id").getAsString())).orElseThrow();
                effects.add(new Effect(type,bounded(obj,"duration",1,1,Integer.MAX_VALUE),bounded(obj,"amplifier",0,0,255)));
            }
            if(effects.isEmpty()||ingredients.isEmpty())throw new JsonSyntaxException("Empty brewing recipe");
            return new Brew(id,List.copyOf(ingredients),bounded(doc,"blaze_powder",-1,0,9),new Output(List.copyOf(effects)));
        }
        public Brew fromNetwork(ResourceLocation id,FriendlyByteBuf buf){
            var parts=buf.readList(b->new StackRule(BuiltInRegistries.ITEM.getOptional(b.readResourceLocation()).orElseThrow(),b.readNbt()));
            int powder=buf.readVarInt();
            var fx=buf.readList(b->new Effect(BuiltInRegistries.MOB_EFFECT.getOptional(b.readResourceLocation()).orElseThrow(),b.readVarInt(),b.readVarInt()));
            return new Brew(id,parts,powder,new Output(fx));
        }
        public void toNetwork(FriendlyByteBuf buf,Brew recipe){
            buf.writeCollection(recipe.inputs,(b,i)->{b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(i.item()));b.writeNbt(i.patch());});
            buf.writeVarInt(recipe.powder);
            buf.writeCollection(recipe.result.effects,(b,e)->{b.writeResourceLocation(BuiltInRegistries.MOB_EFFECT.getKey(e.id));b.writeVarInt(e.duration);b.writeVarInt(e.amplifier);});
        }
    };
    public ResourceLocation getId(){return id;}
    public int specificity(){return inputs.stream().mapToInt(i->StackRule.specificity(i.patch())).sum();}
    public boolean prefix(List<ItemStack> in){
        if(in.size()>inputs.size())return false;
        for(int i=0;i<in.size();i++)if(!inputs.get(i).matches(in.get(i)))return false;
        return true;
    }
    public boolean matches(Container in,Level level){
        if(inputs.size()!=in.getContainerSize())return false;
        for(int i=0;i<inputs.size();i++)if(!inputs.get(i).matches(in.getItem(i)))return false;
        return true;
    }
    public ItemStack assemble(Container in,net.minecraft.core.RegistryAccess regs){return getResultItem(regs);}
    public ItemStack getResultItem(net.minecraft.core.RegistryAccess regs){return Mixture.potion(result.potion());}
    public boolean canCraftInDimensions(int width,int height){return false;}
    public boolean isSpecial(){return true;}
    public RecipeType<?> getType(){return TYPE;}
    public RecipeSerializer<?> getSerializer(){return SERIALIZER;}
}
