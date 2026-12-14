package com.ronecfrost.doors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;
import java.util.*;

final class LichKeyLogic {
    private static final int LIFETIME=300;
    private record Escape(String key,UUID owner,Realms.End source,Realms.End target,Direction facing,long expires){}
    private static final Map<String,Escape> active=new LinkedHashMap<>();
    static void reset(){active.clear();}
    private static String realm(Realms.End e){
        String prefix=DoorsMod.ID+":"+Realms.PREFIX;
        return e.world().startsWith(prefix)?e.world().substring(prefix.length()):"";
    }
    static void remove(MinecraftServer server,String key){
        Escape e=active.remove(key);
        if(e!=null){
            ServerLevel l=e.source.level(server);
            if(l!=null)PortalLogic.syncNearby(l,e.source.pos());
        }
    }
    private static boolean valid(ServerLevel l,Realms.End e){
        return l!=null&&l.hasChunkAt(e.pos())&&DoorsEvents.door(l,e.pos())&&Realms.linkAt(e)==null;
    }
    static void bind(ServerPlayer p,ServerLevel l,BlockPos pos,ItemStack stack){
        if(!Realms.isRealm(l)){DoorsEvents.msg(p,"Bind the key to a door inside a Doors Dimension.");return;}
        if(!l.mayInteract(p,pos)||!DoorsEvents.door(l,pos))return;
        PortalLogic.cleanupAnchors(l.getServer());PortalLogic.cleanupDoors(l.getServer());cleanup(l.getServer());
        String realm=Realms.realmId(l);
        if(!Realms.anchored(realm)){DoorsEvents.msg(p,"This dimension has no active anchor.");return;}
        Realms.End e=Realms.End.at(l,pos);
        if(Realms.linkAt(e)!=null){DoorsEvents.msg(p,"That door is already linked.");return;}
        CompoundTag t=DoorsEvents.note(stack);
        String key=t.getString("lichKey");
        if(key.isBlank()||!Realms.state.keys.containsKey(key))key=UUID.randomUUID().toString();
        for(var b:Realms.state.keys.entrySet()){
            if(b.getValue().equals(e)&&!b.getKey().equals(key)){DoorsEvents.msg(p,"That door is already reserved by another Lich Key.");return;}
        }
        remove(l.getServer(),key);
        Realms.state.keys.put(key,e);Realms.save();
        var r=Realms.find(realm);
        t.putString("lichKey",key);t.putString("realmName",r==null?realm:r.name);
        t.putString("destination",pos.getX()+", "+pos.getY()+", "+pos.getZ());
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
        DoorsEvents.msg(p,"Lich Key bound to "+t.getString("realmName"));
    }
    private static boolean air(ServerLevel l,BlockPos q){
        return l.hasChunkAt(q)&&l.getBlockState(q).getCollisionShape(l,q).isEmpty()
            &&l.getBlockState(q.above()).getCollisionShape(l,q.above()).isEmpty();
    }
    private static boolean clear(ServerLevel l,BlockPos q){
        return l.hasChunkAt(q)&&l.getWorldBorder().isWithinBounds(q)
            &&l.getBlockState(q).getCollisionShape(l,q).isEmpty()
            &&l.getBlockState(q.above()).getCollisionShape(l,q.above()).isEmpty();
    }
    private static BlockPos landing(ServerLevel dest,Realms.End e){
        Direction face=dest.getBlockState(e.pos()).getValue(DoorBlock.FACING);
        BlockPos a=e.pos().relative(face),b=e.pos().relative(face.getOpposite());
        if(clear(dest,a))return a;
        return clear(dest,b)?b:null;
    }
    static void open(ServerPlayer p,ItemStack stack){
        ServerLevel l=p.serverLevel();MinecraftServer server=l.getServer();
        PortalLogic.cleanupAnchors(server);PortalLogic.cleanupDoors(server);cleanup(server);
        String key=DoorsEvents.note(stack).getString("lichKey");
        Realms.End target=Realms.state.keys.get(key);
        if(target==null){DoorsEvents.msg(p,"This Lich Key needs a destination door.");return;}
        if(DoorLocks.locked(target)){DoorsEvents.msg(p,"The destination door cannot be opened.");return;}
        if(!Realms.anchored(realm(target))){DoorsEvents.msg(p,"The destination dimension has no active anchor.");return;}
        ServerLevel dest=target.level(server);
        if(dest==null){DoorsEvents.msg(p,"Destination is not loaded.");return;}
        dest.getChunkAt(target.pos());
        if(!valid(dest,target)){cleanup(server);DoorsEvents.msg(p,"The destination door is missing or linked.");return;}
        if(landing(dest,target)==null){DoorsEvents.msg(p,"The destination is obstructed.");return;}
        // Re-activation replaces the previous portal, even if aimed at exactly
        // the same position. There is no persistent used flag or item cooldown.
        for(var old:new ArrayList<>(active.values()))if(old.owner.equals(p.getUUID())||old.key.equals(key))remove(server,old.key);
        Direction face=p.getDirection();BlockPos origin=p.blockPosition(),chosen=null;
        // Prefer two blocks ahead; one block is enough in tight spaces. No physical block is placed.
        for(int distance=1;distance<=2;distance++){
            BlockPos q=origin.relative(face,distance);
            if(!air(l,q)||!l.getWorldBorder().isWithinBounds(q)||!l.mayInteract(p,q)||!l.mayInteract(p,q.above()))break;
            Realms.End e=Realms.End.at(l,q);
            if(Realms.linkAt(e)!=null||active.values().stream().anyMatch(v->v.source.equals(e)))break;
            chosen=q;
        }
        if(chosen==null){DoorsEvents.msg(p,"There is no room to open an escape portal.");return;}
        Realms.End source=Realms.End.at(l,chosen);
        active.put(key,new Escape(key,p.getUUID(),source,target,face,PortalLogic.clock(server)+LIFETIME));
        PortalLogic.syncNearby(l,chosen);
        DoorsEvents.msg(p,"Escape portal opened.");
    }
    static List<DoorsNetwork.Plane> planes(ServerPlayer p,int range){
        return active.values().stream().filter(e->e.source.world().equals(p.serverLevel().dimension().location().toString())
            &&PortalLogic.clock(p.serverLevel().getServer())<e.expires&&Realms.anchored(realm(e.target))&&!DoorLocks.locked(e.target)&&p.distanceToSqr(Vec3.atCenterOf(e.source.pos()))<=range*(double)range)
            .limit(512).map(e->new DoorsNetwork.Plane(e.source.pos(),e.facing.getAxis()==Direction.Axis.X)).toList();
    }
    static boolean enter(ServerPlayer p){
        ServerLevel l=p.serverLevel();MinecraftServer server=l.getServer();
        for(var e:new ArrayList<>(active.values())){
            if(!e.source.world().equals(l.dimension().location().toString()))continue;
            BlockPos q=e.source.pos();
            double dx=Math.abs(p.getX()-q.getX()-.5),dz=Math.abs(p.getZ()-q.getZ()-.5);
            boolean x=e.facing.getAxis()==Direction.Axis.X;
            if((x?dx:dz)>.28||(x?dz:dx)>.5||p.getY()<q.getY()-.1||p.getY()>q.getY()+1.9)continue;
            if(PortalLogic.clock(server)>=e.expires||!air(l,q)||!Realms.anchored(realm(e.target))||!e.target.equals(Realms.state.keys.get(e.key))||DoorLocks.locked(e.target)){remove(server,e.key);continue;}
            ServerLevel dest=e.target.level(server);
            if(dest==null){remove(server,e.key);return false;}
            dest.getChunkAt(e.target.pos());
            if(!valid(dest,e.target)){cleanup(server);return false;}
            BlockPos landing=landing(dest,e.target);
            if(landing==null){remove(server,e.key);DoorsEvents.msg(p,"The escape destination is obstructed.");return false;}
            // Consume the portal before traversal: no second player can use it.
            remove(server,e.key);
            DoorsEvents.cooldown.remove(p.getUUID());
            PortalLogic.arrive(dest,e.target);
            p.teleportTo(dest,landing.getX()+.5,landing.getY(),landing.getZ()+.5,PortalLogic.exitYaw(e.target.pos(),landing),p.getXRot());
            PortalLogic.sync(p);
            return true;
        }
        return false;
    }
    static void cleanup(MinecraftServer server){
        boolean changed=false;
        var it=Realms.state.keys.entrySet().iterator();
        while(it.hasNext()){
            var b=it.next();Realms.End target=b.getValue();ServerLevel l=target.level(server);
            if(l!=null&&l.hasChunkAt(target.pos())&&!valid(l,target)){it.remove();changed=true;}
        }
        if(changed)Realms.save();
        for(var e:new ArrayList<>(active.values())){
            ServerLevel l=e.source.level(server);
            if(l==null||PortalLogic.clock(server)>=e.expires||!air(l,e.source.pos())||!Realms.anchored(realm(e.target))||!e.target.equals(Realms.state.keys.get(e.key))||DoorLocks.locked(e.target))remove(server,e.key);
        }
    }
}
