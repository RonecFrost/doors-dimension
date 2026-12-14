package com.ronecfrost.doors;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

final class DoorAttachments {
    private static String encode(ServerLevel l,ItemStack item){return item.save(l.registryAccess()).toString();}
    private static ItemStack decode(ServerLevel l,String data){
        try{return ItemStack.parseOptional(l.registryAccess(),TagParser.parseTag(data));}
        catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("Cannot decode attached Linking Node",ex);return ItemStack.EMPTY;}
    }
    static void migrate(MinecraftServer s){
        if(Realms.state.physicalNodesMigrated)return;
        // Old versions did not consume nodes. Grandfather existing endpoints
        // as attached nodes, once, without requiring players to relink everything.
        ServerLevel l=s.overworld();
        for(var link:Realms.state.links.values()){
            if(link.ritual)continue;
            for(var end:link.ends){
                if(Realms.state.nodes.containsKey(end.key()))continue;
                ItemStack stack=new ItemStack(DoorsMod.NOTE.get());
                CompoundTag tag=new CompoundTag();tag.putString("realm",link.realm);tag.putString("code",link.code);
                DoorsEvents.write(stack,tag);
                Realms.state.nodes.put(end.key(),encode(l,stack));
            }
        }
        Realms.state.physicalNodesMigrated=true;Realms.save();
    }
    static boolean attach(ServerLevel l,Realms.End end,ItemStack stack){
        if(Realms.state.nodes.containsKey(end.key())||stack.isEmpty())return false;
        ItemStack copy=stack.copy();copy.setCount(1);
        Realms.state.nodes.put(end.key(),encode(l,copy));
        stack.shrink(1);return true;
    }
    static void drop(ServerLevel l,Realms.End end){
        String data=Realms.state.nodes.get(end.key());if(data==null)return;
        ItemStack item=decode(l,data);if(item.isEmpty())return;
        var pos=end.pos();
        ItemEntity drop=new ItemEntity(l,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,item);
        if(l.addFreshEntity(drop))Realms.state.nodes.remove(end.key());
    }
    static void retrieve(ServerPlayer p,ServerLevel l,Realms.End end){
        if(!l.mayInteract(p,end.pos()))return;
        if(DoorLocks.locked(end)){DoorsEvents.msg(p,"This node cannot be removed while the connection is locked.");return;}
        String data=Realms.state.nodes.get(end.key());if(data==null)return;
        ItemStack item=decode(l,data);if(item.isEmpty())return;
        var link=Realms.linkAt(end);
        List<Realms.End> affected=new ArrayList<>();
        if(link!=null)for(var e:link.ends)PortalLogic.close(l.getServer(),e,affected);
        DoorLocks.clearPair(end);Realms.state.nodes.remove(end.key());Realms.remove(end);Realms.save();
        if(!p.getInventory().add(item)&&!item.isEmpty())p.drop(item,false);
        if(link!=null)for(var e:link.ends){ServerLevel level=e.level(l.getServer());if(level!=null)PortalLogic.syncNearby(level,e.pos());}
        PortalLogic.syncNearby(l,end.pos());DoorsEvents.msg(p,"Linking Node retrieved.");
    }
}
