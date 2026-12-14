package com.ronecfrost.doors;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

final class RitualDrawing {
    private static final Map<Long,Integer> MASKS=new HashMap<>();
    static {
        path(new int[][]{{-2,-4},{-1,-4},{0,-4},{1,-4},{2,-4},{3,-3},{4,-2},{4,-1},{4,0},{4,1},{4,2},{3,3},{2,4},{1,4},{0,4},{-1,4},{-2,4},{-3,3},{-4,2},{-4,1},{-4,0},{-4,-1},{-4,-2},{-3,-3},{-2,-4}});
        path(new int[][]{{0,-3},{1,-2},{2,-1},{3,0},{2,1},{1,2},{0,3},{-1,2},{-2,1},{-3,0},{-2,-1},{-1,-2},{0,-3}});
        path(new int[][]{{0,-4},{0,-3},{0,-2},{0,-1},{0,0},{0,1},{0,2},{0,3},{0,4}});
        path(new int[][]{{-4,0},{-3,0},{-2,0},{-1,0},{0,0},{1,0},{2,0},{3,0},{4,0}});
        if(MASKS.size()!=44||!MASKS.keySet().equals(DoorsEvents.RITUAL))throw new IllegalStateException("Ritual drawing and required dust positions disagree");
    }
    private static void arm(int[] p,int i){
        if(p[0]==0&&p[1]==0)return;
        MASKS.merge(BlockPos.asLong(p[0],0,p[1]),1<<i,(a,b)->a|b);
    }
    private static void path(int[][] points){
        for(int n=1;n<points.length;n++){
            int[] a=points[n-1],b=points[n];
            for(int i=0;i<8;i++){
                int[] d=DustBlock.OFFSETS[i];
                if(b[0]-a[0]==d[0]&&b[1]-a[1]==d[1]){arm(a,i);arm(b,(i+4)%8);break;}
            }
        }
    }
    static void dustPlaced(ServerLevel l,BlockPos dust){
        for(long offset:DoorsEvents.RITUAL){
            BlockPos q=BlockPos.of(offset),beacon=dust.offset(-q.getX(),0,-q.getZ());
            if(l.hasChunkAt(beacon)&&l.getBlockState(beacon).is(Blocks.BEACON))tryComplete(l,beacon);
        }
    }
    static void tryComplete(ServerLevel l,BlockPos beacon){
        if(!l.hasChunkAt(beacon)||!l.getBlockState(beacon).is(Blocks.BEACON))return;
        for(long o:DoorsEvents.RITUAL){
            BlockPos q=beacon.offset(BlockPos.of(o));
            if(!l.hasChunkAt(q)||!l.getBlockState(q).is(DoorsMod.DUST.get()))return;
        }
        draw(l,beacon);
    }
    static void draw(ServerLevel l,BlockPos beacon){
        for(var entry:MASKS.entrySet()){
            BlockPos q=beacon.offset(BlockPos.of(entry.getKey()));
            BlockState old=l.getBlockState(q),s=old;
            if(!(s.getBlock() instanceof DustBlock))continue;
            for(int i=0;i<8;i++)s=s.setValue(DustBlock.CONNECTIONS[i],(entry.getValue()&(1<<i))!=0);
            s=s.setValue(DustBlock.MANUAL,true);
            if(s!=old)l.setBlock(q,s,3);
        }
    }
}
