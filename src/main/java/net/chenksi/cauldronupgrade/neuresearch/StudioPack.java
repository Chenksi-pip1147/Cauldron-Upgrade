package net.chenksi.cauldronupgrade.neuresearch;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/** Only a marked development tree can receive project writes. Release builds always use a world pack. */
final class StudioPack {
    static final String NAME="cauldron_upgrade_recipes";
    static final String INDEX="data/cauldron_upgrade/editor/index.json";
    static final Gson GSON=new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path root;
    private final boolean project;
    private final String metadata;
    private final TreeMap<String,Boolean> bindings=new TreeMap<>();
    private final Map<String,Backup> journal=new HashMap<>();
    private record Backup(Boolean binding,byte[] body){}
    private final Map<String,byte[]> observed=new HashMap<>();
    private final Map<String,Boolean> initialBindings;
    private final byte[] initialIndex;

    static Path projectResources(Path game,boolean production){
        if(production)return null;
        for(Path p=game.toAbsolutePath().normalize();p!=null;p=p.getParent()){
            var resources=p.resolve("src/main/resources");
            if(Files.isRegularFile(p.resolve("cauldron_upgrade.project"))&&Files.isDirectory(resources.resolve("assets")))
                return resources;
        }
        return null;
    }
    static Path projectResources(){return projectResources(FMLPaths.GAMEDIR.get(),FMLEnvironment.production);}
    static StudioPack open(MinecraftServer server)throws IOException{
        Path resources=projectResources();
        return resources==null?new StudioPack(server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(NAME))
            :new StudioPack(resources,true);
    }
    static boolean exists(MinecraftServer server){return Files.exists(server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(NAME));}
    StudioPack(Path path)throws IOException{this(path,false);}
    StudioPack(Path path,boolean project)throws IOException{
        root=path.toAbsolutePath().normalize();
        this.project=project;
        metadata=project?INDEX:"pack.mcmeta";
        initialIndex=read(metadata);
        if(initialIndex!=null){
            var entries=parse(initialIndex).getAsJsonObject(NAME);
            if(entries==null)throw new IOException("Unmanaged editor metadata");
            for(var entry:entries.entrySet()){
                id(entry.getKey());
                bindings.put(entry.getKey(),entry.getValue().getAsBoolean());
            }
        }else if(!project&&Files.exists(root))throw new IOException("Unmanaged data pack");
        initialBindings=Map.copyOf(bindings);
        observed.put(metadata,initialIndex);
    }
    static JsonObject parse(byte[] bytes){
        return JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
    }
    Set<String> keys(){return Collections.unmodifiableSet(bindings.keySet());}
    boolean project(){return project;}
    void observe(String key)throws IOException{
        String path=file(key,false);
        byte[] data=read(path);
        if(data!=null&&BrewStore.TYPE.equals(parse(data).get("type").getAsString()))observed.put(path,data);
    }
    private static void segment(String name){
        if(!name.matches("[a-z0-9_-][a-z0-9_.-]*")||name.endsWith(".")||name.matches("(con|prn|aux|nul|com[1-9]|lpt[1-9])([.].*)?"))
            throw new IllegalArgumentException("Unsafe resource path");
    }
    static ResourceLocation id(String key){
        if(key==null||key.length()>220||!key.startsWith("b:"))throw new IllegalArgumentException();
        var id=new ResourceLocation(key.substring(2));
        if(!id.toString().equals(key.substring(2)))throw new IllegalArgumentException();
        segment(id.getNamespace());
        for(String part:id.getPath().split("/",-1))segment(part);
        return id;
    }
    static String resource(String key,boolean icon){return "recipes/"+id(key).getPath()+".json";}
    static String file(String key,boolean icon){return "data/"+id(key).getNamespace()+"/"+resource(key,icon);}
    private Path safe(String name)throws IOException{return safe(root,name);}
    static Path safe(Path root,String name)throws IOException{
        var f=root.resolve(name).normalize();
        if(!f.startsWith(root))throw new IOException("Invalid pack path");
        for(Path at=f;at!=null&&at.startsWith(root);at=at.getParent())
            if(Files.isSymbolicLink(at)||Files.exists(at)&&Files.readAttributes(at,java.nio.file.attribute.BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS).isOther())
                throw new IOException("Linked pack path");
        return f;
    }
    byte[] read(String path)throws IOException{
        var f=safe(path);return Files.exists(f)?Files.readAllBytes(f):null;
    }
    private void put(String path,byte[] data)throws IOException{put(root,path,data);}
    static void put(Path root,String path,byte[] data)throws IOException{
        var f=safe(root,path);
        if(data==null){Files.deleteIfExists(f);return;}
        Files.createDirectories(f.getParent());
        var tmp=Files.createTempFile(f.getParent(),"brew-",".tmp");
        try{
            Files.write(tmp,data);
            try{Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,f,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    static byte[] encode(Object o){return (GSON.toJson(o)+"\n").getBytes(StandardCharsets.UTF_8);}
    static void filter(List<Map<String,String>> list,String key,boolean icon){
        list.add(Map.of("namespace",Pattern.quote(id(key).getNamespace()),"path",Pattern.quote(resource(key,icon))));
    }
    static JsonObject header(List<Map<String,String>> filters){
        var header=new JsonObject();
        header.add("pack",GSON.toJsonTree(Map.of("pack_format",15,"description","Cauldron Upgrade • Recipes")));
        header.add("filter",GSON.toJsonTree(Map.of("block",filters)));
        return header;
    }
    void save(String key,JsonObject doc,boolean undo)throws IOException{
        var next=new TreeMap<>(bindings);
        var changes=new LinkedHashMap<String,byte[]>();
        String path=file(key,false);
        var previous=new Backup(bindings.get(key),observed.get(path));
        if(undo){
            var saved=Objects.requireNonNull(journal.get(key));
            changes.put(path,saved.body());
            if(saved.binding()==null)next.remove(key);else next.put(key,saved.binding());
        }else{
            if(!project&&!bindings.containsKey(key)&&read(path)!=null)throw new IOException("Unmanaged resource");
            changes.put(path,doc==null?null:encode(doc));
            next.put(key,doc==null);
        }
        var filters=new ArrayList<Map<String,String>>();
        next.forEach((k,removed)->{if(removed)filter(filters,k,false);});
        var meta=project?new JsonObject():header(filters);
        meta.add(NAME,GSON.toJsonTree(next));
        changes.put(metadata,project&&initialBindings.equals(next)?initialIndex:encode(meta));
        var written=new ArrayDeque<String>();
        try{
            for(var e:changes.entrySet()){
                var name=e.getKey();var old=observed.get(name);
                if(!Arrays.equals(old,read(name)))throw new IOException("Concurrent change to "+name);
                if(Arrays.equals(old,e.getValue()))continue;
                put(name,e.getValue());written.push(name);
            }
        }catch(IOException|RuntimeException ex){
            for(var f:written)try{put(f,observed.get(f));}catch(IOException rollback){ex.addSuppressed(rollback);}
            throw ex;
        }
        observed.putAll(changes);
        if(undo)journal.remove(key);else journal.putIfAbsent(key,previous);
        bindings.clear();bindings.putAll(next);
    }
}
