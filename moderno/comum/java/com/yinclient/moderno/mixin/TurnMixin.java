package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Freelook, o mouse gira a câmera e o jogador continua olhando para onde olhava. */
@Mixin(Entity.class)
public class TurnMixin {

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void yin$turn(double x, double y, CallbackInfo info) {
        if (Hooks.turn(this, x, y)) {
            info.cancel();
        }
    }
}
