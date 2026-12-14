package com.ronecfrost.doors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

public final class DustBlock extends Block {
    public static final int[][] OFFSETS={{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
    // Retained for compatibility with existing saved block states. All new dust is manual.
    public static final BooleanProperty MANUAL=BooleanProperty.create("manual");
    public static final BooleanProperty[] CONNECTIONS=Arrays.stream(new String[]{"n","ne","e","se","s","sw","w","nw"}).map(BooleanProperty::create).toArray(BooleanProperty[]::new);
    public DustBlock(Properties p) { super(p); BlockState s=stateDefinition.any(); for(var prop:CONNECTIONS)s=s.setValue(prop,false); registerDefaultState(s.setValue(MANUAL,true)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(CONNECTIONS); b.add(MANUAL); }
    // Full thin selection area allows clicking any direction even when only a dot is visible.
    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return Block.box(0,0,0,16,1,16); }
    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos p) { return level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState(); }
    private static void setArm(Level level,BlockPos p,int i,boolean value){
        BlockState s=level.getBlockState(p);
        if(!(s.getBlock() instanceof DustBlock))return;
        level.setBlock(p,s.setValue(CONNECTIONS[i],value).setValue(MANUAL,true),3);
    }
    private static void draw(Level level,BlockPos p,int i,boolean value){
        setArm(level,p,i,value);
        // A deliberately drawn line joins both ends when the adjacent tile exists.
        // Placement itself never draws a connection.
        int[] off=OFFSETS[i];BlockPos q=p.offset(off[0],0,off[1]);
        if(level.hasChunkAt(q))setArm(level,q,(i+4)%8,value);
    }
    public static void edit(Level level,BlockPos p,Vec3 hit,boolean reset) {
        BlockState s=level.getBlockState(p);if(!(s.getBlock() instanceof DustBlock))return;
        double x=hit.x-p.getX()-.5,z=hit.z-p.getZ()-.5;
        if(reset||Math.max(Math.abs(x),Math.abs(z))<.13){
            for(int i=0;i<8;i++)if(level.getBlockState(p).getValue(CONNECTIONS[i]))draw(level,p,i,false);
            return;
        }
        int i=Math.floorMod((int)Math.round(Math.atan2(x,-z)/(Math.PI/4)),8);
        draw(level,p,i,!s.getValue(CONNECTIONS[i]));
    }
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        super.onPlace(s,l,p,old,moved);
        if(l instanceof net.minecraft.server.level.ServerLevel sl&&!old.is(this))RitualDrawing.dustPlaced(sl,p);
    }
    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos p, BlockPos q) {
        if(d==Direction.DOWN&&!canSurvive(s,l,p))return Blocks.AIR.defaultBlockState();
        return s;
    }
}
