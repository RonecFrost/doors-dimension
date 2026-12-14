package com.ronecfrost.doors;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;

public final class DoorsEvents {
    record Pending(String kind,Realms.End anchor,InteractionHand hand,long time){}
    static final Map<UUID,Pending> pending=new HashMap<>();
    static final Map<UUID,Long> cooldown=new HashMap<>();
    static final Set<Long> RITUAL=new HashSet<>();
    static {
        // 9x9 octagon, diamond and four spokes; all offsets relative to the beacon.
        int[][] points={{-2,-4},{-1,-4},{0,-4},{1,-4},{2,-4},{-3,-3},{3,-3},{-4,-2},{4,-2},{-4,-1},{4,-1},{-4,0},{4,0},{-4,1},{4,1},{-4,2},{4,2},{-3,3},{3,3},{-2,4},{-1,4},{0,4},{1,4},{2,4},{0,-3},{0,-2},{0,-1},{1,-2},{2,-1},{3,0},{2,0},{1,0},{2,1},{1,2},{0,3},{0,2},{0,1},{-1,2},{-2,1},{-3,0},{-2,0},{-1,0},{-2,-1},{-1,-2}};
        for(var a:points)RITUAL.add(BlockPos.asLong(a[0],0,a[1]));
    }
    static boolean ritual(Level l,BlockPos p){
        if(!l.getBlockState(p).is(Blocks.BEACON))return false;
        for(long o:RITUAL){BlockPos q=BlockPos.of(o);if(!l.getBlockState(p.offset(q)).is(DoorsMod.DUST.get()))return false;}
        return true;
    }
    static void msg(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
    static CompoundTag note(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    static void write(ItemStack stack,CompoundTag tag){stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));}
    static BlockPos lower(Level l,BlockPos p){BlockState s=l.getBlockState(p);return s.getBlock() instanceof DoorBlock&&s.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER?p.below():p;}
    static boolean door(Level l,BlockPos p){return l.getBlockState(p).getBlock() instanceof DoorBlock&&l.getBlockState(p.above()).getBlock()==l.getBlockState(p).getBlock();}
    static void cancel(PlayerInteractEvent.RightClickBlock e){e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);}
    @SubscribeEvent public static void started(ServerStartedEvent e){pending.clear();cooldown.clear();Realms.read(e.getServer());}
    @SubscribeEvent public static void stopping(ServerStoppingEvent e){Realms.save();pending.clear();cooldown.clear();}
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        Level l=e.getLevel();BlockPos pos=e.getPos();ItemStack stack=e.getItemStack();
        boolean beacon=ritual(l,pos);boolean linking=stack.is(DoorsMod.NOTE.get());
        if(!beacon&&!(linking&&l.getBlockState(pos).getBlock() instanceof DoorBlock))return;
        cancel(e);if(!(e.getEntity() instanceof ServerPlayer p)||!(l instanceof ServerLevel level))return;
        if(beacon){
            var endpoint=Realms.End.at(l,pos);var anchor=Realms.state.anchors.get(endpoint.key());
            if(linking){
                if(anchor==null){msg(p,"Establish the anchor first.");return;}
                CompoundTag t=note(stack);t.putString("realm",anchor.realm);write(stack,t);
                var r=Realms.find(anchor.realm);msg(p,"Node attuned to "+(r==null?anchor.realm:r.name));return;
            }
            String name=anchor==null?"":Realms.find(anchor.realm).name;
            pending.put(p.getUUID(),new Pending("anchor",endpoint,e.getHand(),l.getGameTime()));DoorsNetwork.open(p,"anchor",name);
        }else{
            if(!level.mayInteract(p,pos)){msg(p,"You cannot modify this door.");return;}
            apply(p,level,lower(l,pos),stack);
        }
    }
    @SubscribeEvent public static void item(PlayerInteractEvent.RightClickItem e){
        if(!e.getItemStack().is(DoorsMod.NOTE.get()))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getEntity() instanceof ServerPlayer p){
            pending.put(p.getUUID(),new Pending("note",null,e.getHand(),p.level().getGameTime()));
            DoorsNetwork.open(p,"note",note(e.getItemStack()).getString("code"));
        }
    }
    static void submit(ServerPlayer p,String raw){
        Pending request=pending.remove(p.getUUID());if(request==null||p.level().getGameTime()-request.time()>1200)return;
        String text=raw.trim();if(text.isEmpty()||text.length()>64||text.codePoints().anyMatch(Character::isISOControl)){msg(p,"Invalid name or code.");return;}
        if(request.kind().equals("note")){
            ItemStack stack=p.getItemInHand(request.hand());if(!stack.is(DoorsMod.NOTE.get()))return;
            CompoundTag t=note(stack);t.putString("code",text);write(stack,t);stack.set(DataComponents.CUSTOM_NAME,Component.literal("Linking Node: "+text));msg(p,"Node inscribed.");return;
        }
        var endpoint=request.anchor();ServerLevel l=p.serverLevel();BlockPos at=endpoint.pos();
        if(!endpoint.world().equals(l.dimension().location().toString())||p.distanceToSqr(Vec3.atCenterOf(at))>64||!ritual(l,at)||!l.mayInteract(p,at)){msg(p,"Ritual is no longer available.");return;}
        try{establish(p,l,at,text);}catch(Exception ex){com.mojang.logging.LogUtils.getLogger().error("Could not establish Doors Dimension",ex);msg(p,"Anchor failed: check the server log.");}
    }
    static void establish(ServerPlayer p,ServerLevel l,BlockPos at,String name){
        var location=Realms.End.at(l,at);var existing=Realms.state.anchors.get(location.key());
        var r=Realms.state.realms.get(name);
        if(existing!=null){msg(p,"This beacon is already anchored. Break it to rebind.");return;}
        boolean newRealm=r==null;
        if(newRealm){r=new Realms.Realm(name,l,at);}
        boolean internal=Realms.realmId(l).equals(r.id);
        if(!internal){
            long dx=((long)at.getX()-r.originX)*20L,dz=((long)at.getZ()-r.originZ)*20L;
            if(Math.abs(dx)>29_999_900||Math.abs(dz)>29_999_900){msg(p,"Hub would exceed the world border.");return;}
            if(!l.getBlockState(at.above()).isAir()||!l.getBlockState(at.above(2)).isAir()){msg(p,"Clear two blocks above the beacon.");return;}
        }
        if(newRealm){Realms.state.realms.put(name,r);Realms.save();}
        ServerLevel target=Realms.load(l.getServer(),r);
        if(internal){Realms.state.anchors.put(location.key(),new Realms.Anchor(r.id,""));Realms.save();msg(p,"Anchor established inside "+name);return;}
        final String realm=r.id,realmName=name;
        final int x=(int)(((long)at.getX()-r.originX)*20L),z=(int)(((long)at.getZ()-r.originZ)*20L);
        if(target==null){msg(p,"Realm is loading. Interact again in a moment.");return;}
        finishAnchor(p,l,at,target,realm,realmName,x,z);
    }
    static void finishAnchor(ServerPlayer p,ServerLevel source,BlockPos beacon,ServerLevel target,String realm,String name,int x,int z){
        BlockPos a=beacon.above(),b=new BlockPos(x,Realms.SURFACE,z);
        target.getChunkAt(b);
        // Never overwrite a player's construction; look for a nearby free entrance.
        BlockPos free=null;
        for(int radius=0;radius<=8&&free==null;radius++)for(int dx=-radius;dx<=radius&&free==null;dx++)for(int dz=-radius;dz<=radius;dz++){
            BlockPos q=b.offset(dx,0,dz);
            if(target.getBlockState(q).isAir()&&target.getBlockState(q.above()).isAir()&&target.getBlockState(q.below()).isFaceSturdy(target,q.below(),Direction.UP)){free=q;break;}
        }
        if(free==null){msg(p,"No free hub entrance at the destination.");return;}
        if(!source.getBlockState(a).isAir()||!source.getBlockState(a.above()).isAir()||!ritual(source,beacon))return;
        Direction facing=p.getDirection().getOpposite();
        putDoor(source,a,facing);putDoor(target,free,facing.getOpposite());
        String key="anchor:"+UUID.randomUUID();
        var link=new Realms.Link(realm,key,true);link.ends.add(Realms.End.at(source,a));link.ends.add(Realms.End.at(target,free));
        Realms.state.links.put(key,link);Realms.state.anchors.put(Realms.End.at(source,beacon).key(),new Realms.Anchor(realm,key));Realms.save();
        msg(p,"Anchor established: "+name+" (hub "+free.getX()+", "+free.getZ()+")");
    }
    static void putDoor(ServerLevel l,BlockPos p,Direction facing){
        BlockState base=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,facing);
        l.setBlock(p,base.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER),2);
        l.setBlock(p.above(),base.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),3);
    }
    static void apply(ServerPlayer p,ServerLevel l,BlockPos pos,ItemStack stack){
        CompoundTag t=note(stack);String realm=t.getString("realm"),code=t.getString("code");
        if(Realms.find(realm)==null||code.isBlank()){msg(p,"Attune and inscribe this node first.");return;}
        if(!door(l,pos))return;
        var endpoint=Realms.End.at(l,pos);var old=Realms.linkAt(endpoint);
        if(old!=null){
            if(p.isShiftKeyDown()&&!old.ritual&&old.realm.equals(realm)&&old.code.equals(code)){Realms.remove(endpoint);msg(p,"Door unlinked.");}
            else msg(p,"This door is already linked.");return;
        }
        String key=realm+"|"+code;
        var link=Realms.state.links.get(key);
        if(link==null)link=new Realms.Link(realm,code,false);
        if(link.ends.size()>=2){msg(p,"This code already has two endpoints.");return;}
        if(link.ends.size()==1&&!Realms.realmId(l).equals(realm)&&!link.ends.getFirst().world().equals(Realms.id(realm).toString())){msg(p,"At least one door must be inside the attuned dimension.");return;}
        link.ends.add(endpoint);Realms.state.links.put(key,link);Realms.save();msg(p,link.ends.size()==2?"Doors linked.":"First endpoint inscribed.");
    }
    @SubscribeEvent public static void punch(PlayerInteractEvent.LeftClickBlock e){
        if(!e.getEntity().isShiftKeyDown()||!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof DoorBlock))return;
        if(!(e.getEntity() instanceof ServerPlayer p)||!(e.getLevel() instanceof ServerLevel l))return;
        var endpoint=Realms.End.at(l,lower(l,e.getPos()));var link=Realms.linkAt(endpoint);
        if(link==null||link.ends.size()!=2)return;
        e.setCanceled(true);
        if(e.getAction()!=PlayerInteractEvent.LeftClickBlock.Action.START)return;
        if(Realms.open.remove(endpoint.key())!=null){setOpen(l,endpoint.pos(),false);return;}
        Realms.open.put(endpoint.key(),l.getGameTime()+200);setOpen(l,endpoint.pos(),true);
    }
    static void setOpen(ServerLevel l,BlockPos p,boolean open){
        for(BlockPos q:List.of(p,p.above())){BlockState s=l.getBlockState(q);if(s.getBlock() instanceof DoorBlock)l.setBlock(q,s.setValue(DoorBlock.OPEN,open),3);}
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!p.isAlive())return;
        ServerLevel l=p.serverLevel();long now=l.getGameTime();
        if(cooldown.getOrDefault(p.getUUID(),0L)>now)return;
        BlockPos center=p.blockPosition();
        for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=0;dy++)for(int dz=-1;dz<=1;dz++){
            BlockPos pos=center.offset(dx,dy,dz);
            if(!door(l,pos)||l.getBlockState(pos).getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
            var a=Realms.End.at(l,pos);Long until=Realms.open.get(a.key());if(until==null)continue;
            if(until<now){Realms.open.remove(a.key());setOpen(l,pos,false);continue;}
            if(Math.abs(p.getX()-(pos.getX()+0.5))>0.49||Math.abs(p.getZ()-(pos.getZ()+0.5))>0.49)continue;
            if(p.getY()<pos.getY()-0.1||p.getY()>pos.getY()+1.9)continue;
            var link=Realms.linkAt(a);if(link==null||link.ends.size()!=2)continue;
            var b=link.ends.get(0).equals(a)?link.ends.get(1):link.ends.get(0);
            ServerLevel dest=b.level(l.getServer());
            if(dest==null){msg(p,"Destination is not loaded.");cooldown.put(p.getUUID(),now+20);return;}
            dest.getChunkAt(b.pos());
            if(!door(dest,b.pos())){Realms.remove(b);msg(p,"Destination door is missing.");return;}
            Direction face=dest.getBlockState(b.pos()).getValue(DoorBlock.FACING);
            BlockPos landing=b.pos().relative(face);if(!dest.getBlockState(landing).getCollisionShape(dest,landing).isEmpty()||!dest.getBlockState(landing.above()).getCollisionShape(dest,landing.above()).isEmpty())landing=b.pos().relative(face.getOpposite());
            if(!dest.getBlockState(landing).getCollisionShape(dest,landing).isEmpty()||!dest.getBlockState(landing.above()).getCollisionShape(dest,landing.above()).isEmpty()){msg(p,"Destination is obstructed.");cooldown.put(p.getUUID(),now+20);return;}
            cooldown.put(p.getUUID(),dest.getGameTime()+40);p.teleportTo(dest,landing.getX()+0.5,landing.getY(),landing.getZ()+0.5,p.getYRot(),p.getXRot());
            return;
        }
    }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        BlockPos p=e.getPos();
        if(e.getState().getBlock() instanceof DoorBlock)Realms.remove(Realms.End.at(l,lower(l,p)));
        if(e.getState().is(Blocks.BEACON)){var a=Realms.state.anchors.remove(Realms.End.at(l,p).key());if(a!=null){Realms.save();}}
    }
}
