package net.chenksi.cauldronupgrade.neurecipe;

import com.google.gson.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

public record StackRule(Item item,CompoundTag patch) {
    public StackRule{
        if(item==null||item==Items.AIR||patch==null)throw new IllegalArgumentException("Invalid ingredient");
        patch=patch.copy();
    }
    public static final int LIMIT=65536;
    public static StackRule read(String id,JsonObject components,RegistryAccess registries){
        ResourceLocation key=new ResourceLocation(id);
        if(!key.toString().equals(id))throw new IllegalArgumentException("Expected namespace:item");
        Item item=BuiltInRegistries.ITEM.getOptional(key).orElseThrow();
        if(components==null||components.size()==0)return new StackRule(item,new CompoundTag());
        if(components.toString().length()>LIMIT||components.size()!=1||!components.has("nbt"))
            throw new IllegalArgumentException("Expected a single nbt field");
        var raw=components.get("nbt");
        try{return new StackRule(item,TagParser.parseTag(raw.isJsonObject()?raw.toString():raw.getAsString()));}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException ex){throw new IllegalArgumentException(ex);}
    }
    public static JsonObject json(CompoundTag patch,RegistryAccess registries){
        var obj=new JsonObject();
        if(patch!=null&&!patch.isEmpty())obj.addProperty("nbt",patch.toString());
        if(obj.toString().length()>LIMIT)throw new IllegalArgumentException("Ingredient NBT too large");
        return obj;
    }
    public String id(){return BuiltInRegistries.ITEM.getKey(item).toString();}
    public ItemStack example(){
        var stack=new ItemStack(item);
        if(!patch.isEmpty())stack.setTag(patch.copy());
        return stack;
    }
    public static int specificity(CompoundTag patch){return patch.size();}
    public boolean matches(ItemStack given){
        return given.is(item)&&(patch.isEmpty()||NbtUtils.compareNbt(patch,given.getTag(),true));
    }
}
