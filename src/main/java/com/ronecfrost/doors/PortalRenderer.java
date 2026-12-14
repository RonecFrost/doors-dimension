package com.ronecfrost.doors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.List;

@EventBusSubscriber(modid=DoorsMod.ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class PortalRenderer {
    private static DoorsNetwork.Portals snapshot=new DoorsNetwork.Portals("",List.of());
    static void accept(DoorsNetwork.Portals data){snapshot=data;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){snapshot=new DoorsNetwork.Portals("",List.of());}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES||snapshot.planes().isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||!mc.level.dimension().location().toString().equals(snapshot.world()))return;
        Vec3 cam=e.getCamera().getPosition();
        PoseStack pose=e.getPoseStack();
        if(pose==null){pose=new PoseStack();pose.mulPose(e.getModelViewMatrix());}
        pose.pushPose();
        pose.translate(-cam.x,-cam.y,-cam.z);
        Matrix4f matrix=pose.last().pose();
        var buffers=mc.renderBuffers().bufferSource();RenderType type=RenderType.endGateway();
        VertexConsumer out=buffers.getBuffer(type);
        for(var plane:snapshot.planes()){
            var p=plane.pos();if(!mc.level.hasChunkAt(p))continue;
            float x=p.getX(),y=p.getY(),z=p.getZ();
            // Two opposite windings make the 1 x 2 plane visible from both sides.
            if(plane.xAxis())quad(out,matrix,x+.5f,y,z,x+.5f,y+2,z+1);
            else quad(out,matrix,x,y,z+.5f,x+1,y+2,z+.5f);
        }
        buffers.endBatch(type);pose.popPose();
    }
    private static void quad(VertexConsumer v,Matrix4f m,float x0,float y0,float z0,float x1,float y1,float z1){
        v.addVertex(m,x0,y0,z0);v.addVertex(m,x1,y0,z1);v.addVertex(m,x1,y1,z1);v.addVertex(m,x0,y1,z0);
        v.addVertex(m,x0,y1,z0);v.addVertex(m,x1,y1,z1);v.addVertex(m,x1,y0,z1);v.addVertex(m,x0,y0,z0);
    }
}
