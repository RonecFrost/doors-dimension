package com.ronecfrost.doors;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class PortalLogic {
    private static final int RANGE=96;
    // Use one clock for all dimensions, including dynamically loaded worlds.
    static long clock(MinecraftServer server){return server.overworld().getGameTime();}
    private static final long DOOR_CLOSE_DELAY=100L; // 5 seconds at 20 TPS
    static void cancelDoorClose(Realms.End endpoint){Realms.state.doorCloses.remove(endpoint.key());}
    static void linger(ServerLevel level,Realms.End endpoint){
        if(!DoorsEvents.door(level,endpoint.pos()))return;
        // A physical open door is independent of the magical gateway.
        DoorsEvents.setOpen(level,endpoint.pos(),true);
        Realms.state.doorCloses.put(endpoint.key(),clock(level.getServer())+DOOR_CLOSE_DELAY);
    }
    static void arrive(ServerLevel dest,Realms.End endpoint){
        if(DoorsEvents.door(dest,endpoint.pos())){
            Realms.open.remove(endpoint.key());
            linger(dest,endpoint);
        }
        syncNearby(dest,endpoint.pos());
    }
    static void finishDoorCloses(MinecraftServer server){
        long now=clock(server);
        var it=Realms.state.doorCloses.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Realms.End endpoint=Realms.End.fromKey(entry.getKey());
            if(Realms.open.containsKey(endpoint.key())){it.remove();continue;}
            ServerLevel l=endpoint.level(server);
            if(l==null||!l.hasChunkAt(endpoint.pos()))continue;
            if(!DoorsEvents.door(l,endpoint.pos())){it.remove();continue;}
            BlockState s=l.getBlockState(endpoint.pos());
            if(!s.getValue(DoorBlock.OPEN)){it.remove();continue;}
            if(now<entry.getValue())continue;
            // Redstone-powered doors belong to the redstone system, not this timer.
            if(!s.getValue(DoorBlock.POWERED))DoorsEvents.setOpen(l,endpoint.pos(),false);
            it.remove();
        }
    }
    // Always use the actual exit side, including when the preferred side is blocked.
    static float exitYaw(BlockPos door,BlockPos landing){
        int dx=landing.getX()-door.getX(),dz=landing.getZ()-door.getZ();
        if(dx>0)return -90.0f;
        if(dx<0)return 90.0f;
        return dz<0?180.0f:0.0f;
    }
    private record Nearby(Realms.Link link,Realms.End endpoint,Direction facing){}
    private static boolean near(ServerPlayer p,Realms.End e,int range){
        return e.world().equals(p.serverLevel().dimension().location().toString())&&p.distanceToSqr(Vec3.atCenterOf(e.pos()))<=range*(double)range;
    }
    // The 0.1.0 anchors were actual oak doors. Convert only known ritual endpoints,
    // and never touch ordinary coded doors or other blocks in the player's build.
    private static Direction facing(ServerLevel level,Realms.Link link,Realms.End e){
        BlockPos pos=e.pos();
        if(!level.hasChunkAt(pos))return null;
        BlockState state=level.getBlockState(pos);
        if(!link.ritual){
            if(!DoorsEvents.door(level,pos))return null;
            return state.getValue(DoorBlock.FACING);
        }
        if(link.facings==null)link.facings=new HashMap<>();
        String stored=link.facings.get(e.key());
        if(stored!=null){Direction d=Direction.byName(stored);return d==null?Direction.NORTH:d;}
        Direction d=state.getBlock() instanceof DoorBlock?state.getValue(DoorBlock.FACING):Direction.NORTH;
        if(state.is(Blocks.OAK_DOOR)&&DoorsEvents.door(level,pos)){
            level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        }
        link.facings.put(e.key(),d.getName());Realms.save();
        return d;
    }
    private static List<Nearby> nearby(ServerPlayer p,int range){
        ServerLevel l=p.serverLevel();List<Nearby> result=new ArrayList<>();
        for(var link:Realms.state.links.values()){
            if(link.ends.size()!=2||!Realms.anchored(link.realm))continue;
            for(var endpoint:link.ends){
                if(!near(p,endpoint,range))continue;
                if(!link.ritual&&(DoorLocks.locked(endpoint)||!Realms.open.containsKey(endpoint.key())))continue;
                Direction d=facing(l,link,endpoint);if(d==null)continue;
                if(!link.ritual&&!l.getBlockState(endpoint.pos()).getValue(DoorBlock.OPEN))continue;
                result.add(new Nearby(link,endpoint,d));
            }
        }
        return result;
    }
    static void sync(ServerPlayer p){
        List<DoorsNetwork.Plane> planes=new ArrayList<>(LichKeyLogic.planes(p,RANGE));
        nearby(p,RANGE).stream().sorted(Comparator.comparingDouble(n->p.distanceToSqr(Vec3.atCenterOf(n.endpoint.pos())))).limit(Math.max(0,512-planes.size()))
            .map(n->new DoorsNetwork.Plane(n.endpoint.pos(),n.facing.getAxis()==Direction.Axis.X)).forEach(planes::add);
        PacketDistributor.sendToPlayer(p,new DoorsNetwork.Portals(p.serverLevel().dimension().location().toString(),planes));
        DoorLocks.sync(p);
    }
    static void syncNearby(ServerLevel l,BlockPos pos){
        for(ServerPlayer p:l.players())if(p.distanceToSqr(Vec3.atCenterOf(pos))<=RANGE*(double)RANGE)sync(p);
    }
    /**
     * An anchor owns exactly one ritual portal pair. Remove the pair, never the realm
     * or any ordinary coded doors. Checking actual loaded block state also catches
     * explosion/command removal, while respecting cancelled player breaks.
     */
    static void cleanupAnchors(MinecraftServer server){
        Set<String> validLinks=new HashSet<>();
        List<Realms.End> affected=new ArrayList<>();
        boolean changed=false;
        var anchors=Realms.state.anchors.entrySet().iterator();
        while(anchors.hasNext()){
            var entry=anchors.next();
            Realms.End beacon=Realms.End.fromKey(entry.getKey());
            ServerLevel level=beacon.level(server);
            if(level!=null&&DoorsEvents.brokenRitual(level,beacon.pos())){
                anchors.remove();
                changed=true;
            }else if(entry.getValue().link!=null&&!entry.getValue().link.isEmpty()){
                validLinks.add(entry.getValue().link);
            }
        }
        // Also repair orphan ritual pairs left by 0.2.0.
        var links=Realms.state.links.entrySet().iterator();
        while(links.hasNext()){
            var entry=links.next();var link=entry.getValue();
            if(!link.ritual||validLinks.contains(entry.getKey()))continue;
            for(var endpoint:link.ends){
                Realms.open.remove(endpoint.key());
                affected.add(endpoint);
                // Only remove legacy physical ritual doors not yet migrated to planes.
                // Never remove a normal block built at an already migrated endpoint.
                ServerLevel level=endpoint.level(server);
                if(level!=null&&level.hasChunkAt(endpoint.pos())&&(link.facings==null||!link.facings.containsKey(endpoint.key()))){
                    BlockPos pos=endpoint.pos();
                    if(level.getBlockState(pos).is(Blocks.OAK_DOOR)&&DoorsEvents.door(level,pos)){
                        level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),2);
                        level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
                    }
                }
            }
            links.remove();changed=true;
        }
        // Losing the last anchor closes every currently open coded door in the realm.
        // Keep the link records so restoring an anchor restores access.
        for(var link:Realms.state.links.values()){
            if(link.ritual||Realms.anchored(link.realm))continue;
            for(var endpoint:link.ends)close(server,endpoint,affected);
        }
        if(changed)Realms.save();
        if(changed||!affected.isEmpty()){
            for(var endpoint:affected){
                ServerLevel level=endpoint.level(server);
                if(level!=null)syncNearby(level,endpoint.pos());
            }
        }
    }
    static void close(MinecraftServer server,Realms.End endpoint,List<Realms.End> affected){
        if(Realms.open.remove(endpoint.key())!=null){
            ServerLevel l=endpoint.level(server);
            if(l!=null&&l.hasChunkAt(endpoint.pos())&&DoorsEvents.door(l,endpoint.pos()))DoorsEvents.setOpen(l,endpoint.pos(),false);
            affected.add(endpoint);
        }
    }
    static void cleanupDoors(MinecraftServer server){
        List<Realms.End> affected=new ArrayList<>();
        boolean changed=false;
        var links=Realms.state.links.entrySet().iterator();
        while(links.hasNext()){
            var link=links.next().getValue();if(link.ritual)continue;
            var ends=link.ends.iterator();boolean removed=false;
            while(ends.hasNext()){
                var endpoint=ends.next();ServerLevel l=endpoint.level(server);
                if(l==null||!l.hasChunkAt(endpoint.pos())||DoorsEvents.door(l,endpoint.pos()))continue;
                DoorAttachments.drop(l,endpoint);
                cancelDoorClose(endpoint);
                DoorLocks.clearPair(endpoint);
                ends.remove();close(server,endpoint,affected);affected.add(endpoint);removed=true;changed=true;
            }
            if(removed){
                for(var endpoint:link.ends){close(server,endpoint,affected);affected.add(endpoint);}
            }
            if(link.ends.isEmpty()){links.remove();changed=true;}
        }
        if(changed){
            Realms.save();
            for(var endpoint:affected){ServerLevel l=endpoint.level(server);if(l!=null)syncNearby(l,endpoint.pos());}
        }
    }
    static void expire(MinecraftServer server){
        // Close temporary portals even if all players have walked away.
        for(var link:Realms.state.links.values()){
            if(link.ritual)continue;
            for(var e:link.ends){
                Long until=Realms.open.get(e.key());if(until==null)continue;
                ServerLevel l=e.level(server);if(l==null)continue;
                if(l.getGameTime()<until){
                    if(!l.hasChunkAt(e.pos()))continue;
                    if(DoorsEvents.door(l,e.pos())&&l.getBlockState(e.pos()).getValue(DoorBlock.OPEN))continue;
                }
                Realms.open.remove(e.key());
                if(l.hasChunkAt(e.pos())&&DoorsEvents.door(l,e.pos()))DoorsEvents.setOpen(l,e.pos(),false);
                syncNearby(l,e.pos());
            }
        }
    }
    static void tick(ServerPlayer p){
        ServerLevel l=p.serverLevel();long now=l.getGameTime();
        if(p.tickCount%5==0)sync(p);
        // A new key portal is an intentional action; old arrival cooldowns must
        // never prevent its use. It is consumed atomically when entered.
        if(LichKeyLogic.enter(p))return;
        long global=clock(l.getServer());
        if(DoorsEvents.cooldown.getOrDefault(p.getUUID(),0L)>global)return;
        DoorsEvents.cooldown.remove(p.getUUID());
        for(Nearby n:nearby(p,3)){
            var a=n.endpoint;BlockPos pos=a.pos();
            double dx=Math.abs(p.getX()-pos.getX()-0.5),dz=Math.abs(p.getZ()-pos.getZ()-0.5);
            boolean x=n.facing.getAxis()==Direction.Axis.X;
            if((x?dx:dz)>0.28||(x?dz:dx)>0.5||p.getY()<pos.getY()-0.1||p.getY()>pos.getY()+1.9)continue;
            var link=n.link;var b=link.ends.get(0).equals(a)?link.ends.get(1):link.ends.get(0);
            if(!link.ritual&&DoorLocks.locked(a))continue;
            ServerLevel dest=b.level(l.getServer());
            if(dest==null){DoorsEvents.msg(p,"Destination is not loaded.");DoorsEvents.cooldown.put(p.getUUID(),global+20);return;}
            dest.getChunkAt(b.pos());Direction face=facing(dest,link,b);
            if(face==null){if(!link.ritual)cleanupDoors(l.getServer());DoorsEvents.msg(p,"Destination door is missing.");return;}
            BlockPos landing=b.pos().relative(face);
            if(!clear(dest,landing))landing=b.pos().relative(face.getOpposite());
            if(!clear(dest,landing)){DoorsEvents.msg(p,"Destination is obstructed.");DoorsEvents.cooldown.put(p.getUUID(),global+20);return;}
            if(!link.ritual){
                // Consume the gateway immediately, but leave the physical door
                // open for five seconds so it shuts naturally behind the traveler.
                Realms.open.remove(a.key());
                linger(l,a);
                syncNearby(l,a.pos());
            }
            arrive(dest,b);
            // Only permanent anchor planes need a bounce guard after arrival;
            // an ordinary newly opened portal may be used immediately.
            if(link.ritual)DoorsEvents.cooldown.put(p.getUUID(),global+40);
            p.teleportTo(dest,landing.getX()+0.5,landing.getY(),landing.getZ()+0.5,exitYaw(b.pos(),landing),p.getXRot());
            sync(p);
            return;
        }
    }
    private static boolean clear(ServerLevel l,BlockPos p){
        return l.getBlockState(p).getCollisionShape(l,p).isEmpty()&&l.getBlockState(p.above()).getCollisionShape(l,p.above()).isEmpty();
    }
}
