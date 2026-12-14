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
    static void register(RegisterPayloadHandlersEvent event){
        var r=event.registrar("1");
        r.playToClient(Open.TYPE,Open.CODEC,(p,c)->c.enqueueWork(()->DoorsScreen.open(p)));
        r.playToServer(Submit.TYPE,Submit.CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer player)DoorsEvents.submit(player,p.text);}));
    }
    static void open(ServerPlayer p,String mode,String text){PacketDistributor.sendToPlayer(p,new Open(mode,text));}
}
