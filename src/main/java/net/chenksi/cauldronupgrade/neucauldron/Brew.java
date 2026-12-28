package net.chenksi.cauldronupgrade.neucauldron;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.chenksi.cauldronupgrade.neurecipe.StackRule;
import net.minecraft.core.component.DataComponentPatch;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

public record Brew(List<StackRule> inputs,int powder,Output result) implements Recipe<Brew.Order> {
    public record Order(List<ItemStack> stacks) implements RecipeInput {
        public ItemStack getItem(int i){return stacks.get(i);}
        public int size(){return stacks.size();}
    }
    /** Keep the original string array for simple recipes. Each slot can independently be an object. */
    private static final Codec<StackRule> SLOT=Codec.either(BuiltInRegistries.ITEM.byNameCodec(),
        RecordCodecBuilder.<StackRule>create(b->b.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("id").forGetter(StackRule::item),
            DataComponentPatch.CODEC.optionalFieldOf("components",DataComponentPatch.EMPTY).forGetter(StackRule::patch)
        ).apply(b,StackRule::new))).comapFlatMap(e->{
            try{
                StackRule rule=e.map(item->new StackRule(item,DataComponentPatch.EMPTY),v->v);
                rule.example();
                return DataResult.success(rule);
            }catch(RuntimeException ex){return DataResult.error(()->"Invalid ingredient or components");}
        },v->v.patch().isEmpty()?Either.left(v.item()):Either.right(v));
    public List<Item> ingredients(){return inputs.stream().map(StackRule::item).toList();}
    public record Effect(Holder<MobEffect> id,int duration,int amplifier) {
        static final Codec<Effect> CODEC=RecordCodecBuilder.create(b->b.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("id").forGetter(Effect::id),
            Codec.intRange(1,Integer.MAX_VALUE).optionalFieldOf("duration",1).forGetter(Effect::duration),
            Codec.intRange(0,255).optionalFieldOf("amplifier",0).forGetter(Effect::amplifier)
        ).apply(b,Effect::new));
        MobEffectInstance instance(){return new MobEffectInstance(id,duration,amplifier);}
    }
    public record Output(List<Effect> effects) {
        static final Codec<Output> CODEC=Effect.CODEC.listOf().validate(v->v.isEmpty()?
            DataResult.error(()->"Expected at least one effect"):DataResult.success(v)).fieldOf("effects").codec()
            .xmap(Output::new,Output::effects);
        public PotionContents potion(){
            var instances=effects.stream().map(Effect::instance).toList();
            // Use the base potion when identical, so vanilla arrows have the correct duration and stack.
            for(var holder:BuiltInRegistries.POTION.listElements().toList()){
                if(instances.equals(holder.value().getEffects()))return new PotionContents(holder);
            }
            return new PotionContents(Optional.empty(),Optional.empty(),instances,Optional.empty());
        }
    }
    public static final RecipeType<Brew> TYPE=new RecipeType<>(){
        @Override public String toString(){return "cauldron_upgrade:cauldron_brewing";}
    };
    static final MapCodec<Brew> JSON=RecordCodecBuilder.mapCodec(b->b.group(
        SLOT.listOf().validate(v->v.isEmpty()?
            DataResult.error(()->"Expected a nonempty sequence of ingredient items"):DataResult.success(v))
            .fieldOf("ingredients").forGetter(Brew::inputs),
        Codec.intRange(0,9).fieldOf("blaze_powder").forGetter(Brew::powder),
        Output.CODEC.fieldOf("result").forGetter(Brew::result)
    ).apply(b,Brew::new));
    public static final RecipeSerializer<Brew> SERIALIZER=new RecipeSerializer<>(){
        public MapCodec<Brew> codec(){return JSON;}
        public StreamCodec<RegistryFriendlyByteBuf,Brew> streamCodec(){return ByteBufCodecs.fromCodecWithRegistries(JSON.codec());}
    };
    public int specificity(){return inputs.stream().mapToInt(i->StackRule.specificity(i.patch())).sum();}
    public boolean prefix(List<ItemStack> in){
        if(in.size()>inputs.size())return false;
        for(int i=0;i<in.size();i++)if(!inputs.get(i).matches(in.get(i)))return false;
        return true;
    }
    public boolean matches(Order in,Level level){return inputs.size()==in.size()&&prefix(in.stacks());}
    public ItemStack assemble(Order in,HolderLookup.Provider regs){return getResultItem(regs);}
    public ItemStack getResultItem(HolderLookup.Provider regs){return Mixture.potion(result.potion());}
    public PlacementInfo placementInfo(){return PlacementInfo.NOT_PLACEABLE;}
    public RecipeBookCategory recipeBookCategory(){return RecipeBookCategories.CRAFTING_MISC;}
    public static volatile Collection<RecipeHolder<Brew>> synced=List.of();
    public static Collection<RecipeHolder<Brew>> all(Level level){
        if(level instanceof net.minecraft.server.level.ServerLevel server)return server.recipeAccess().recipeMap().byType(TYPE);
        return synced;
    }
    public boolean isSpecial(){return true;}
    public RecipeType<Brew> getType(){return TYPE;}
    public RecipeSerializer<Brew> getSerializer(){return SERIALIZER;}
}
