package net.chenksi.cauldronupgrade.neuresearch;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.chenksi.cauldronupgrade.neurecipe.StackRule;
import net.minecraft.core.HolderLookup;
import java.io.*;
import java.util.*;
import java.util.function.Predicate;
import net.chenksi.cauldronupgrade.neucauldron.Brew;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;

/** Server-side working set. A save commits to disk, but does not mutate the live recipe manager. */
final class BrewStore {
    static final String TYPE="cauldron_upgrade:cauldron_brewing";
    static final String FOLDER="cauldron_brewing/";
    record Effect(String id,int duration,int amplifier){}
    record Part(String id,JsonObject components){
        JsonElement json(){
            if(components.isEmpty())return new JsonPrimitive(id);
            var value=new JsonObject();
            value.addProperty("id",id);value.add("components",components);
            return value;
        }
    }
    record Entry(List<Part> ingredients,int powder,List<Effect> effects){}
    record Request(long version,String op,String id,Entry entry){}
    record Snapshot(long version,Map<String,Entry> rows,Map<String,String> pending,boolean project){}
    record Reply(String status,Snapshot snapshot){}

    private static BrewStore current;
    private static long revision;
    static void reset(){current=null;revision++;}
    private final StudioPack disk;
    private final Map<String,JsonObject> documents=new HashMap<>();
    private final TreeMap<String,Entry> original=new TreeMap<>(),rows=new TreeMap<>();
    private final TreeMap<String,String> pending=new TreeMap<>();
    private final Predicate<ResourceLocation> occupied;

    static ResourceLocation resource(ResourceLocation id){return id.withPath("recipe/"+id.getPath()+".json");}
    static String qualify(String raw){
        String name=raw.strip();
        if(!name.contains(":"))name="cauldron_upgrade:"+name;
        var id=ResourceLocation.parse(name);
        if(name.endsWith(":")||name.startsWith(":")||!id.toString().equals(name))throw new IllegalArgumentException();
        if(!id.getPath().startsWith(FOLDER))id=id.withPath(FOLDER+id.getPath());
        return StudioPack.id("b:"+id).toString();
    }
    private final HolderLookup.Provider registries;
    Entry decode(JsonObject doc){
        var recipe=Brew.SERIALIZER.codec().codec().parse(registries.createSerializationContext(JsonOps.INSTANCE),doc).getOrThrow();
        return new Entry(recipe.inputs().stream().map(rule->new Part(rule.id(),StackRule.json(rule.patch(),registries))).toList(),
            recipe.powder(),recipe.result().effects().stream().map(f->new Effect(
                f.id().unwrapKey().orElseThrow().location().toString(),f.duration(),f.amplifier())).toList());
    }
    JsonObject encode(JsonObject before,Entry value){
        var doc=before==null?new JsonObject():before.deepCopy();
        if(before==null){
            doc.addProperty("type",TYPE);
        }
        var inputs=new JsonArray();
        for(var part:value.ingredients){
            var rule=StackRule.read(part.id,Objects.requireNonNull(part.components),registries);
            inputs.add(new Part(rule.id(),StackRule.json(rule.patch(),registries)).json());
        }
        doc.add("ingredients",inputs);
        doc.addProperty("blaze_powder",value.powder);
        var result=doc.has("result")?doc.getAsJsonObject("result"):new JsonObject();
        result.add("effects",EditorNetwork.JSON.toJsonTree(value.effects));
        doc.add("result",result);
        // Includes registry lookup, non-empty arrays, fuel, duration and amplifier bounds.
        if(!value.equals(decode(doc)))throw new IllegalArgumentException("Invalid brewing recipe");
        return doc;
    }
    BrewStore(StudioPack disk,Predicate<ResourceLocation> occupied,HolderLookup.Provider registries){
        this.registries=registries;
        this.disk=disk;this.occupied=occupied;
    }
    void load(String id,JsonObject doc)throws IOException{
        if(!doc.has("type")||!TYPE.equals(doc.get("type").getAsString()))return;
        StudioPack.id("b:"+id);
        var entry=decode(doc);
        disk.observe("b:"+id);
        documents.put(id,doc);original.put(id,entry);rows.put(id,entry);
    }
    private void read(ResourceManager manager,ResourceLocation id)throws IOException{
        String key="b:"+id;
        try{
            StudioPack.id(key);
            if(disk.project()||disk.keys().contains(key)){
                byte[] data=disk.read(StudioPack.file(key,false));
                if(data!=null){load(id.toString(),StudioPack.parse(data));return;}
                if(disk.keys().contains(key))return; // an intentional removal
            }
            var res=manager.getResource(resource(id));
            if(res.isEmpty())return;
            try(var reader=res.get().openAsReader()){
                load(id.toString(),JsonParser.parseReader(reader).getAsJsonObject());
            }
        }catch(RuntimeException ex){
            com.mojang.logging.LogUtils.getLogger().warn("Skipping unreadable brewing recipe {}",id,ex);
        }
    }
    private static BrewStore open(ServerPlayer p)throws IOException{
        var manager=p.getServer().getResourceManager();
        var recipes=p.getServer().getRecipeManager();
        var disk=StudioPack.open(p.getServer());
        var store=new BrewStore(disk,
            id->recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,id)).isPresent()||manager.getResource(resource(id)).isPresent(),p.registryAccess());
        store.populate(manager,recipes);return store;
    }
    void populate(ResourceManager manager,net.minecraft.world.item.crafting.RecipeManager recipes)throws IOException{
        // The recipe manager omits conditionally disabled documents. Still offer them for editing.
        var ids=new TreeSet<ResourceLocation>();
        for(var h:recipes.recipeMap().byType(Brew.TYPE))ids.add(h.id().location());
        for(var file:manager.listResources("recipe/cauldron_brewing",r->r.getPath().endsWith(".json")).keySet()){
            String path=file.getPath();
            ids.add(file.withPath(path.substring("recipe/".length(),path.length()-5)));
        }
        for(String key:disk.keys())if(key.startsWith("b:"))ids.add(StudioPack.id(key));
        for(var id:ids)read(manager,id);
    }
    static Reply handle(ServerPlayer p,Request req)throws IOException{
        if(!Studio.developer(p))throw new IllegalArgumentException();
        if(current==null)current=open(p);
        return current.apply(req);
    }
    private Reply snapshot(String status){
        return new Reply(status,new Snapshot(revision,new TreeMap<>(rows),new TreeMap<>(pending),disk.project()));
    }
    Reply apply(Request req)throws IOException{
        if(req==null)return snapshot("open");
        if(req.version!=revision)return snapshot("stale");
        String id=req.id,key="b:"+id;
        ResourceLocation location;
        try{location=StudioPack.id(key);}catch(RuntimeException invalid){return new Reply("bad_id",null);}
        Entry before=original.get(id),old=rows.get(id),next;
        boolean undo="undo".equals(req.op),remove="remove".equals(req.op);
        JsonObject output=null;
        if(undo){
            if(!pending.containsKey(id))return new Reply("invalid",null);
            next=before;
        }else if(remove){
            if(old==null)return new Reply("invalid",null);
            next=null;
        }else{
            if("add".equals(req.op)){
                if(!location.getPath().startsWith(FOLDER))return new Reply("bad_id",null);
                if(old!=null||before!=null||occupied.test(location)
                    ||disk.read(StudioPack.file(key,false))!=null)return new Reply("collision",null);
            }else if(!"edit".equals(req.op)||old==null)return new Reply("invalid",null);
            next=req.entry;
            try{output=encode(documents.get(id),next);}catch(RuntimeException ex){return new Reply("invalid",null);}
            if(next.equals(old))return snapshot("unchanged");
        }
        boolean revert=undo||Objects.equals(next,before);
        if(next!=null){
            // An undo can also reintroduce a sequence since used by another recipe.
            if(old==null||!old.ingredients.equals(next.ingredients))
                for(var row:rows.entrySet())if(!id.equals(row.getKey())&&next.ingredients.equals(row.getValue().ingredients))
                    return new Reply("duplicate",null);
            var proposed=new TreeMap<>(rows);proposed.put(id,next);
            if(EditorNetwork.JSON.toJson(proposed).length()>12*1024*1024)return new Reply("too_large",null);
        }
        disk.save(key,output,revert);
        if(next==null)rows.remove(id);else rows.put(id,next);
        if(revert)pending.remove(id);
        else pending.put(id,remove?"deleted":before==null?"added":"changed");
        revision++;
        return snapshot(revert?"undone":"saved");
    }
}
