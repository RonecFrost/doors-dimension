package com.ronecfrost.doors.mixin;
import com.ronecfrost.doors.Realms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LevelRenderer.class)
public class RenderLightMixin {
    @Inject(method="getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",at=@At("HEAD"),cancellable=true,require=0)
    private static void doors$render(BlockAndTintGetter l,BlockState s,BlockPos p,CallbackInfoReturnable<Integer> cir){var level=Minecraft.getInstance().level;if(level!=null&&Realms.isRealm(level))cir.setReturnValue(0xF000F0);}
}
