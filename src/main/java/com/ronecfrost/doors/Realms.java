package com.ronecfrost.doors;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.*;
import java.util.*;

public final class Realms {
    public static final int SURFACE=11;
    public static final String PREFIX="realm/";
    static final Gson GSON=new GsonBuilder().setPrettyPrinting().create();
    static class State { Map<String,Realm> realms=new LinkedHashMap<>(); Map<String,Anchor> anchors=new LinkedHashMap<>(); Map<String,Link> links=new LinkedHashMap<>(); Map<String,End> keys=new LinkedHashMap<>(); Map<String,String> locks=new LinkedHashMap<>(); Map<String,String> nodes=new LinkedHashMap<>(); Map<String,Long> doorCloses=new LinkedHashMap<>(); boolean physicalNodesMigrated; }
    static class Realm { String id,name,originWorld; int originX,originZ; Realm(String n,ServerLevel l,BlockPos p){id=UUID.randomUUID().toString();name=n;originWorld=l.dimension().location().toString();originX=p.getX();originZ=p.getZ();} }
    static record End(String world,int x,int y,int z) {
        static End at(Level l,BlockPos p){return new End(l.dimension().location().toString(),p.getX(),p.getY(),p.getZ());}
        static End fromKey(String key){String[] parts=key.split(java.util.regex.Pattern.quote("|"),-1);if(parts.length!=4)throw new IllegalArgumentException("Invalid endpoint key");return new End(parts[0],Integer.parseInt(parts[1]),Integer.parseInt(parts[2]),Integer.parseInt(parts[3]));}
        BlockPos pos(){return new BlockPos(x,y,z);}
        String key(){return world+"|"+x+"|"+y+"|"+z;}
        ServerLevel level(MinecraftServer s){return s.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(world)));}
    }
    static class Anchor { String realm; String link; Anchor(String r,String l){realm=r;link=l;} }
    static class Link { String realm,code; boolean ritual; Map<String,String> facings=new HashMap<>(); List<End> ends=new ArrayList<>(); Link(String r,String c,boolean ritual){realm=r;code=c;this.ritual=ritual;} }
    static State state=new State();
    static Path file;
    static final Set<String> opening=new HashSet<>();
    static final Map<String,Long> open=new HashMap<>();
    static ResourceLocation id(String uuid){return ResourceLocation.fromNamespaceAndPath(DoorsMod.ID,PREFIX+uuid);}
    public static boolean isRealm(Level l){return l.dimension().location().getNamespace().equals(DoorsMod.ID)&&l.dimension().location().getPath().startsWith(PREFIX);}
    public static String realmId(Level l){return isRealm(l)?l.dimension().location().getPath().substring(PREFIX.length()):"";}
    static Realm find(String id){return state.realms.values().stream().filter(r->r.id.equals(id)).findFirst().orElse(null);}
    static void read(MinecraftServer s){
        file=s.getWorldPath(LevelResource.ROOT).resolve("doors-dimension.json");
        opening.clear();open.clear();state=new State();
        try{if(Files.exists(file)){State loaded=GSON.fromJson(Files.readString(file),State.class);if(loaded!=null)state=loaded;}}
        catch(Exception e){throw new IllegalStateException("Unable to read Doors Dimension data; refusing to overwrite it",e);}
        if(state.keys==null)state.keys=new LinkedHashMap<>();
        if(state.locks==null)state.locks=new LinkedHashMap<>();
        if(state.nodes==null)state.nodes=new LinkedHashMap<>();
        if(state.doorCloses==null)state.doorCloses=new LinkedHashMap<>();
        DoorAttachments.migrate(s);
        for(Realm r:state.realms.values())load(s,r);
    }
    static void save(){
        if(file==null)throw new IllegalStateException("Realm store not initialized");
        try{Path temp=file.resolveSibling(file.getFileName()+".tmp");Files.writeString(temp,GSON.toJson(state));
            try{Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception e){throw new IllegalStateException("Cannot save Doors Dimension data",e);}
    }
    static ServerLevel level(MinecraftServer s,String uuid){return s.getLevel(ResourceKey.create(Registries.DIMENSION,id(uuid)));}
    static ServerLevel load(MinecraftServer server,Realm r){
        ServerLevel existing=level(server,r.id);if(existing!=null)return existing;
        if(!opening.add(r.id))return null;
        try{
            String json="{\"layers\":[{\"height\":1,\"block\":\"minecraft:bedrock\"},{\"height\":10,\"block\":\"doorsdimension:voidstone\"}],\"biome\":\"minecraft:the_void\",\"structure_overrides\":[],\"lakes\":false,\"features\":false}";
            var settings=FlatLevelGeneratorSettings.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,server.registryAccess()),JsonParser.parseString(json)).getOrThrow();
            var generator=new FlatLevelSource(settings);
            var type=new DimensionType(OptionalLong.of(6000),false,false,false,false,1.0,true,false,0,256,256,BlockTags.INFINIBURN_OVERWORLD,ResourceLocation.fromNamespaceAndPath("minecraft","the_end"),1.0f,new DimensionType.MonsterSettings(false,false,ConstantInt.of(0),0));
            Class<?> api=Class.forName("dev.galacticraft.dynamicdimensions.api.DynamicDimensionRegistry");
            Object registry=api.getMethod("from",MinecraftServer.class).invoke(null,server);
            // Never call createDynamicDimension: that would delete previous region data.
            return (ServerLevel)api.getMethod("loadDynamicDimension",ResourceLocation.class,ChunkGenerator.class,DimensionType.class).invoke(registry,id(r.id),generator,type);
        }catch(Exception e){opening.remove(r.id);throw new IllegalStateException("Dynamic Dimensions could not load realm "+r.name,e);}
    }
    // A realm is accessible while at least one established, intact anchor remains.
    // Unloaded anchor chunks retain their last known valid state without force-loading.
    static boolean anchored(String realm){return state.anchors.values().stream().anyMatch(a->realm.equals(a.realm));}
    static boolean keyReserved(End e){return state.keys.containsValue(e);}
    static Link linkAt(End e){return state.links.values().stream().filter(l->l.ends.contains(e)).findFirst().orElse(null);}
    static void remove(End e){
        var it=state.links.entrySet().iterator(); boolean changed=false;
        while(it.hasNext()){var entry=it.next();var l=entry.getValue();if(l.ends.remove(e)){changed=true;open.remove(e.key());for(End remaining:l.ends)open.remove(remaining.key());if(l.ends.isEmpty())it.remove();}}
        if(changed)save();
    }
}
