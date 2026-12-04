package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderManager.class)
public class MixinRenderManager {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void yinclient$cull(Entity entity, ICamera camera, double x, double y, double z,
                                CallbackInfoReturnable<Boolean> cir) {
        if (!ClientCore.getInstance().getModules().rendersEntity(entity, entity.getDistanceSq(x, y, z))) {
            cir.setReturnValue(false);
        }
    }
}
