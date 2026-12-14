package com.ronecfrost.doors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class VoidstoneBlock extends Block {
    private static final int REGEN_DELAY=300; // 15 seconds at 20 TPS
    public VoidstoneBlock(Properties properties) { super(properties); }
    private boolean originalLayer(Level level,BlockPos p){return Realms.isRealm(level)&&p.getY()>=1&&p.getY()<=10;}
    private boolean hasGap(Level level,BlockPos pos){
        for(Direction d:Direction.Plane.HORIZONTAL){
            BlockPos q=pos.relative(d);
            if(level.hasChunkAt(q)&&level.getBlockState(q).isAir())return true;
        }
        return false;
    }
    private void schedule(ServerLevel level,BlockPos pos){
        if(originalLayer(level,pos)&&hasGap(level,pos))level.scheduleTick(pos,this,REGEN_DELAY);
    }
    // Removing a neighboring block triggers a shape update even if our state is unchanged.
    @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){
        if(d.getAxis().isHorizontal()&&other.isAir()&&l instanceof ServerLevel level&&originalLayer(level,p))
            level.scheduleTick(p,this,REGEN_DELAY);
        return s;
    }
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        super.onPlace(s,l,p,old,moved);
        if(l instanceof ServerLevel level&&!old.is(this))schedule(level,p);
    }
    // Vanilla random ticks are a cheap recovery mechanism for pre-existing gaps
    // and edges of chunks that were unloaded when a neighbor was removed.
    @Override protected void randomTick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){schedule(level,pos);}
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(!originalLayer(level,pos))return;
        for(Direction d:Direction.Plane.HORIZONTAL){
            BlockPos q=pos.relative(d);
            if(level.hasChunkAt(q)&&level.getBlockState(q).isAir()){
                level.setBlockAndUpdate(q,defaultBlockState());
                // New exposed stone propagates one face per interval, never diagonally.
                schedule(level,q);
            }
        }
        schedule(level,pos);
    }
}
