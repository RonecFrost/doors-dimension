package com.ronecfrost.doors;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class DoorsNetwork {
    public record Open(String mode,String text) implements CustomPacketPayload {
        static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(DoorsMod.ID,"open"));
        static final StreamCodec<FriendlyByteBuf,Open> CODEC=StreamCodec.of((b,v)->{b.writeUtf(v.mode,16);b.writeUtf(v.text,64);},b->new Open(b.readUtf(16),b.readUtf(64)));
        public Type<Open> type(){return TYPE;}
    }
    public record Submit(String text) implements CustomPacketPayload {
        static final Type<Submit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(DoorsMod.ID,"submit"));
        static final StreamCodec<FriendlyByteBuf,Submit> CODEC=StreamCodec.of((b,v)->b.writeUtf(v.text,64),b->new Submit(b.readUtf(64)));
        public Type<Submit> type(){return TYPE;}
    }
    public record Plane(net.minecraft.core.BlockPos pos,boolean xAxis){}
    public record Portals(String world,java.util.List<Plane> planes) implements CustomPacketPayload {
        static final Type<Portals> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(DoorsMod.ID,"portals"));
        static final StreamCodec<FriendlyByteBuf,Portals> CODEC=StreamCodec.of((b,v)->{
            b.writeUtf(v.world,256);b.writeVarInt(v.planes.size());
            for(Plane plane:v.planes){b.writeBlockPos(plane.pos());b.writeBoolean(plane.xAxis());}
        },b->{
            String world=b.readUtf(256);int count=b.readVarInt();
            if(count<0||count>512)throw new IllegalArgumentException("Invalid portal count");
            java.util.List<Plane> planes=new java.util.ArrayList<>(count);
            for(int i=0;i<count;i++)planes.add(new Plane(b.readBlockPos(),b.readBoolean()));
            return new Portals(world,java.util.List.copyOf(planes));
        });
        public Type<Portals> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("2");
        r.playToClient(Portals.TYPE,Portals.CODEC,(p,c)->c.enqueueWork(()->PortalRenderer.accept(p)));
        r.playToClient(Open.TYPE,Open.CODEC,(p,c)->c.enqueueWork(()->DoorsScreen.open(p)));
        r.playToServer(Submit.TYPE,Submit.CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer player)DoorsEvents.submit(player,p.text);}));
    }
    static void open(ServerPlayer p,String mode,String text){PacketDistributor.sendToPlayer(p,new Open(mode,text));}
}
