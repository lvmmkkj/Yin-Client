package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mostra o nome do próprio jogador em terceira pessoa. */
@Mixin(LivingEntityRenderer.class)
public class NameMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void yin$start(CallbackInfo info) {
        Hooks.drawing = true;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void yin$end(CallbackInfo info) {
        Hooks.drawing = false;
    }

    @Inject(method = "shouldShowName", at = @At("RETURN"), cancellable = true)
    private void yin$own(LivingEntity entity, CallbackInfoReturnable<Boolean> info) {
        Minecraft mc = Minecraft.getInstance();
        if (!info.getReturnValueZ() && entity == mc.player && !mc.options.getCameraType().isFirstPerson()
                && Hooks.showsOwnName()) {
            info.setReturnValue(true);
        }
    }
}
