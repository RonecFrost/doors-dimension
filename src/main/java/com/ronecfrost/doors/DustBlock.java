package com.ronecfrost.doors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

public final class DustBlock extends Block {
    public static final int[][] OFFSETS={{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0},{-1,-1}};
    public static final BooleanProperty MANUAL=BooleanProperty.create("manual");
    public static final BooleanProperty[] CONNECTIONS=Arrays.stream(new String[]{"n","ne","e","se","s","sw","w","nw"}).map(BooleanProperty::create).toArray(BooleanProperty[]::new);
    public DustBlock(Properties p) { super(p); BlockState s=stateDefinition.any(); for(var prop:CONNECTIONS)s=s.setValue(prop,false); registerDefaultState(s.setValue(MANUAL,false)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(CONNECTIONS); b.add(MANUAL); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return Block.box(0,0,0,16,1,16); }
    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos p) { return level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return connections(c.getLevel(),c.getClickedPos(),defaultBlockState()); }
    private BlockState connections(Level l,BlockPos p,BlockState s) {
        if(s.getValue(MANUAL))return s;
        for(int i=0;i<8;i++){var o=OFFSETS[i]; var n=l.getBlockState(p.offset(o[0],0,o[1])); s=s.setValue(CONNECTIONS[i],n.is(this)||n.is(Blocks.BEACON));}
        return s;
    }
    public static void edit(Level level,BlockPos p,net.minecraft.world.phys.Vec3 hit,boolean reset) {
        BlockState s=level.getBlockState(p);if(!(s.getBlock() instanceof DustBlock dust))return;
        if(reset){level.setBlock(p,dust.connections(level,p,s.setValue(MANUAL,false)),3);return;}
        double x=hit.x-p.getX()-.5,z=hit.z-p.getZ()-.5;
        if(Math.max(Math.abs(x),Math.abs(z))<.13){
            // Center click toggles all arms on/off; edge click toggles one.
            boolean any=false;for(var prop:CONNECTIONS)any|=s.getValue(prop);
            for(var prop:CONNECTIONS)s=s.setValue(prop,!any);
        }else{
            int i=Math.floorMod((int)Math.round(Math.atan2(x,-z)/(Math.PI/4)),8);
            s=s.cycle(CONNECTIONS[i]);
        }
        level.setBlock(p,s.setValue(MANUAL,true),3);
    }
    public static void refresh(Level level,BlockPos p) {
        if(level.isClientSide)return;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            BlockPos at=p.offset(x,0,z); BlockState s=level.getBlockState(at);
            if(s.getBlock() instanceof DustBlock dust){BlockState next=dust.connections(level,at,s); if(s!=next)level.setBlock(at,next,2);}
        }
    }
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){super.onPlace(s,l,p,old,moved);if(!old.is(this))refresh(l,p);}
    @Override protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){super.onRemove(s,l,p,next,moved);if(!next.is(this))refresh(l,p);}
    @Override protected BlockState updateShape(BlockState s, Direction d, BlockState other, LevelAccessor l, BlockPos p, BlockPos q) {
        if(d==Direction.DOWN&&!canSurvive(s,l,p))return Blocks.AIR.defaultBlockState();
        return s;
    }
}
