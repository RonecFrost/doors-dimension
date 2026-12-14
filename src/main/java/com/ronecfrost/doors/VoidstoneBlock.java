package com.ronecfrost.doors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
public final class VoidstoneBlock extends Block {
    public VoidstoneBlock(Properties properties) { super(properties); }
    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!Realms.isRealm(level) || pos.getY()<1 || pos.getY()>10) return;
        Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        BlockPos target=pos.relative(d);
        if (level.hasChunkAt(target) && level.getBlockState(target).isAir()) level.setBlockAndUpdate(target,defaultBlockState());
    }
}
