package com.ronecfrost.doors.mixin;
import com.ronecfrost.doors.Realms;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(BlockAndTintGetter.class)
public interface LevelLightMixin {
    @Inject(method="getRawBrightness",at=@At("HEAD"),cancellable=true)
    private void doors$raw(BlockPos p,int dark,CallbackInfoReturnable<Integer> cir){if((Object)this instanceof Level l&&Realms.isRealm(l))cir.setReturnValue(15);}
    @Inject(method="getBrightness",at=@At("HEAD"),cancellable=true)
    private void doors$light(LightLayer layer,BlockPos p,CallbackInfoReturnable<Integer> cir){if((Object)this instanceof Level l&&Realms.isRealm(l)&&layer==LightLayer.BLOCK)cir.setReturnValue(15);}
}
