package net.chenksi.cauldronupgrade.neurecipe;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;

/** An item ID and the patch explicitly requested by the author, not the item's default components. */
public record StackRule(Item item,DataComponentPatch patch) {
    public StackRule{
        if(item==null||item==Items.AIR||patch==null)throw new IllegalArgumentException("Invalid item");
    }
    public static final int LIMIT=65536;
    public static StackRule read(String id,JsonObject components,HolderLookup.Provider registries){
        var key=ResourceLocation.parse(id);
        if(!key.toString().equals(id))throw new IllegalArgumentException("Expected namespace:item");
        var item=BuiltInRegistries.ITEM.getOptional(key).orElseThrow();
        if(components==null||components.isEmpty())return new StackRule(item,DataComponentPatch.EMPTY);
        if(components.toString().length()>LIMIT)throw new IllegalArgumentException("Component data too large");
        var ops=registries.createSerializationContext(JsonOps.INSTANCE);
        var patch=DataComponentPatch.CODEC.parse(ops,components).getOrThrow(IllegalArgumentException::new);
        if(patch.size()!=components.size())throw new IllegalArgumentException("Duplicate component");
        var rule=new StackRule(item,patch);
        rule.example();
        return rule;
    }
    public static JsonObject json(DataComponentPatch patch,HolderLookup.Provider registries){
        if(patch.isEmpty())return new JsonObject();
        var ops=registries.createSerializationContext(JsonOps.INSTANCE);
        var obj=DataComponentPatch.CODEC.encodeStart(ops,patch).getOrThrow().getAsJsonObject();
        // JSON numbers cannot preserve NBT byte/short/int distinctions. Preserve typed custom data as SNBT.
        for(var entry:patch.entrySet())if(entry.getKey()==DataComponents.CUSTOM_DATA&&entry.getValue().orElse(null) instanceof CustomData tag)
            obj.addProperty("minecraft:custom_data",tag.copyTag().toString());
        if(obj.size()!=patch.size()||obj.toString().length()>LIMIT)throw new IllegalArgumentException("Unserializable components");
        return obj;
    }
    public String id(){return BuiltInRegistries.ITEM.getKey(item).toString();}
    public ItemStack example(){
        var sample=new ItemStack(item);
        sample.applyComponents(patch);
        ItemStack.validateComponents(sample.getComponents()).getOrThrow(IllegalArgumentException::new);
        return sample;
    }
    public static int specificity(DataComponentPatch patch){
        int n=patch.size();
        for(var e:patch.entrySet())if(e.getValue().orElse(null) instanceof CustomData data)n+=data.copyTag().size();
        return n;
    }
    public boolean matches(ItemStack given){
        return given.is(item)&&matches(patch,given);
    }
    public static boolean matches(DataComponentPatch patch,ItemStack given){
        for(var e:patch.entrySet()){
            Object wanted=e.getValue().orElse(null),actual=given.get(e.getKey());
            if(wanted instanceof CustomData need&&actual instanceof CustomData data){
                if(!data.matchedBy(need.copyTag()))return false;
            }else if(!Objects.equals(wanted,actual))return false;
        }
        return true;
    }
}
