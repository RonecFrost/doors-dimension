package com.ronecfrost.doors;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class DoorLocks {
    static String owner(Realms.End end){
        String id=Realms.state.locks.get(end.key());
        if(id!=null&&Realms.state.keys.containsKey(id))return id;
        var link=Realms.linkAt(end);
        if(link!=null&&!link.ritual)for(var other:link.ends){
            id=Realms.state.locks.get(other.key());if(id!=null&&Realms.state.keys.containsKey(id))return id;
        }
        return "";
    }
    static boolean locked(Realms.End end){return !owner(end).isBlank();}
    static void clearPair(Realms.End end){
        Realms.state.locks.remove(end.key());var link=Realms.linkAt(end);
        if(link!=null&&!link.ritual)for(var e:link.ends)Realms.state.locks.remove(e.key());
    }
    static void toggle(ServerPlayer p,ServerLevel l,BlockPos pos,ItemStack stack){
        if(!l.mayInteract(p,pos)||!DoorsEvents.door(l,pos))return;
        String key=DoorsEvents.note(stack).getString("lichKey");
        if(!Realms.state.keys.containsKey(key)){DoorsEvents.msg(p,"Bind this Lich Key first.");return;}
        var end=Realms.End.at(l,pos);var link=Realms.linkAt(end);
        if((link==null||link.ritual||link.ends.size()!=2)&&!Realms.keyReserved(end))return;
        String owner=owner(end);
        if(!owner.isBlank()&&!owner.equals(key))return;
        List<Realms.End> pair=link==null?List.of(end):List.copyOf(link.ends);
        if(owner.equals(key)){clearPair(end);DoorsEvents.msg(p,"Door connection unlocked.");}
        else{
            Realms.state.locks.put(end.key(),key);
            List<Realms.End> affected=new ArrayList<>();
            for(var e:pair)PortalLogic.close(l.getServer(),e,affected);
            DoorsEvents.msg(p,"Door connection locked.");
        }
        Realms.save();LichKeyLogic.cleanup(l.getServer());
        for(var e:pair){ServerLevel level=e.level(l.getServer());if(level!=null)PortalLogic.syncNearby(level,e.pos());}
        sync(p);
    }
    static void sync(ServerPlayer p){
        ItemStack held=p.getMainHandItem();
        String id=held.is(DoorsMod.LICH_KEY.get())?DoorsEvents.note(held).getString("lichKey"):"";
        List<BlockPos> visible=new ArrayList<>();
        if(!id.isBlank()&&Realms.state.keys.containsKey(id)){
            String world=p.serverLevel().dimension().location().toString();
            Set<Realms.End> candidates=new HashSet<>();
            for(var entry:Realms.state.locks.entrySet())if(id.equals(entry.getValue())){
                var end=Realms.End.fromKey(entry.getKey());candidates.add(end);
                var link=Realms.linkAt(end);if(link!=null&&!link.ritual)candidates.addAll(link.ends);
            }
            for(var end:candidates)if(end.world().equals(world)&&p.distanceToSqr(Vec3.atCenterOf(end.pos()))<=64&&visible.size()<128)visible.add(end.pos());
        }
        PacketDistributor.sendToPlayer(p,new DoorsNetwork.LockView(p.serverLevel().dimension().location().toString(),id,List.copyOf(visible)));
    }
    static void destroyKey(MinecraftServer server,ItemStack stack){
        if(!stack.is(DoorsMod.LICH_KEY.get()))return;
        String key=DoorsEvents.note(stack).getString("lichKey");if(key.isBlank())return;
        boolean changed=Realms.state.keys.remove(key)!=null;
        changed|=Realms.state.locks.values().removeIf(key::equals);
        LichKeyLogic.remove(server,key);
        if(changed){Realms.save();for(ServerPlayer p:server.getPlayerList().getPlayers())sync(p);}
    }
    // The item entity is leaving for good, not unloading or moving dimensions.
    // Normal player/hopper pickup empties the stack first.
    static void entityLeft(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof ItemEntity item
            &&!item.getItem().isEmpty()&&item.getRemovalReason()!=null&&item.getRemovalReason().shouldDestroy())
            destroyKey(l.getServer(),item.getItem());
    }
    static void cleanup(MinecraftServer server){
        boolean changed=Realms.state.locks.entrySet().removeIf(entry->{
            if(!Realms.state.keys.containsKey(entry.getValue()))return true;
            var end=Realms.End.fromKey(entry.getKey());var link=Realms.linkAt(end);
            return !Realms.keyReserved(end)&&(link==null||link.ritual||link.ends.size()!=2);
        });
        if(changed){Realms.save();for(ServerPlayer p:server.getPlayerList().getPlayers())sync(p);}
    }
}
