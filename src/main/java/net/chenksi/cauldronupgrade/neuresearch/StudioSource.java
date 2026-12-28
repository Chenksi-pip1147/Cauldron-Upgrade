package net.chenksi.cauldronupgrade.neuresearch;

import java.io.*;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.minecraft.server.packs.resources.IoSupplier;

/** Overlay the editor index on the build output during development reloads. */
final class StudioSource extends AbstractPackMetadataResources implements PackResources {
    static final String ID="cauldron_upgrade:recipe_sources";
    private final Map<Identifier,byte[]> files=new TreeMap<>();
    private final Set<String> namespaces=new TreeSet<>();
    private final byte[] header;

    static Pack create(Path root){
        var location=new PackLocationInfo(ID,Component.literal("Cauldron Upgrade • Development"),PackSource.BUILT_IN,Optional.empty());
        var supplier=new Pack.ResourcesSupplier(){
            public PackResources openMetadata(PackLocationInfo info){
                return new StudioSource(info,null);
            }
            public java.util.stream.Stream<PackResources> openResources(PackLocationInfo info,Pack.Metadata meta){
                try{return java.util.stream.Stream.of(new StudioSource(info,new StudioPack(root,true)));}
                catch(IOException ex){throw new UncheckedIOException(ex);}
            }
        };
        return Objects.requireNonNull(Pack.readMetaAndCreate(location,supplier,PackType.SERVER_DATA,
            new PackSelectionConfig(true,Pack.Position.TOP,true))).hidden();
    }
    StudioSource(PackLocationInfo location,StudioPack project){
        super(location);
        var filters=new ArrayList<Map<String,String>>();
        if(project!=null)try{
            for(var key:project.keys())include(project,key,false,filters);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        header=StudioPack.encode(StudioPack.header(filters));
    }
    private void include(StudioPack project,String key,boolean icon,List<Map<String,String>> filters)throws IOException{
        var id=StudioPack.id(key);
        namespaces.add(id.getNamespace());
        var bytes=project.read(StudioPack.file(key,icon));
        if(bytes==null)StudioPack.filter(filters,key,icon);
        else files.put(id.withPath(StudioPack.resource(key,icon)),bytes);
    }
    @Override public IoSupplier<InputStream> getRootResource(String... path){
        return path.length==1&&"pack.mcmeta".equals(path[0])?()->new ByteArrayInputStream(header):null;
    }
    @Override public IoSupplier<InputStream> getResource(PackType type,Identifier id){
        var bytes=type==PackType.SERVER_DATA?files.get(id):null;
        return bytes==null?null:()->new ByteArrayInputStream(bytes);
    }
    @Override public void listResources(PackType type,String namespace,String path,PackResources.ResourceOutput out){
        if(type!=PackType.SERVER_DATA)return;
        String prefix=path.isEmpty()?"":path+"/";
        files.forEach((id,data)->{
            if(namespace.equals(id.getNamespace())&&id.getPath().startsWith(prefix))out.accept(id,()->new ByteArrayInputStream(data));
        });
    }
    @Override public Set<String> getNamespaces(PackType type){
        return type==PackType.SERVER_DATA?Collections.unmodifiableSet(namespaces):Set.of();
    }
    @Override public void close(){}
}
