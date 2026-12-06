package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class FovMixin {

    /** Até a 1.21.1 o campo de visão é um double, depois um float. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void yin$zoom(Camera camera, float partialTick, boolean useSetting,
                          CallbackInfoReturnable<Number> info) {
        // Sem a opção do jogador é a mão sendo desenhada.
        if (!useSetting) {
            return;
        }
        float divisor = Hooks.fovDivisor();
        if (divisor == 1.0F) {
            return;
        }
        Object fov = info.getReturnValue();
        if (fov instanceof Float) {
            info.setReturnValue((Float) fov / divisor);
        } else {
            info.setReturnValue((Double) fov / divisor);
        }
    }
}
