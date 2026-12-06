package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class FovMixin {

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void yin$zoom(CallbackInfoReturnable<Float> info) {
        float divisor = Hooks.fovDivisor();
        if (divisor != 1.0F) {
            info.setReturnValue(info.getReturnValueF() / divisor);
        }
    }
}
