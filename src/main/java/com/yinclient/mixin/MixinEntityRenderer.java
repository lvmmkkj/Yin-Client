package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer {

    @Shadow
    private void setupViewBobbing(float partialTicks) {
    }

    /** Só a chamada da câmera; a da mão, em outro método, continua. */
    @Redirect(method = "setupCameraTransform", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/EntityRenderer;setupViewBobbing(F)V"))
    private void yinclient$cameraBobbing(EntityRenderer renderer, float partialTicks) {
        if (!ClientCore.getInstance().getModules().hidesCameraBobbing()) {
            setupViewBobbing(partialTicks);
        }
    }

    /** Só a visão do mundo lê a preferência; a mão usa um valor fixo e não muda. */
    @Redirect(method = "getFOVModifier", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/settings/GameSettings;fovSetting:F"))
    private float yinclient$baseFov(GameSettings settings) {
        return ClientCore.getInstance().getModules().modifyBaseFov(settings.fovSetting);
    }

    /** Os 14 graus são o giro máximo da câmera ao levar dano; a queda ao morrer não muda. */
    @ModifyConstant(method = "hurtCameraEffect", constant = @Constant(floatValue = 14.0F))
    private float yinclient$hurtShake(float degrees) {
        return ClientCore.getInstance().getModules().modifyHurtShake(degrees);
    }
}
