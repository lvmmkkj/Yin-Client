package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public class PlayerFovMixin {

    /** Os parâmetros do método mudam entre as versões, e nenhum deles é usado. */
    @Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
    private void yin$modifier(CallbackInfoReturnable<Float> info) {
        float original = info.getReturnValueF();
        float chosen = Hooks.fovModifier(this, original);
        if (chosen != original) {
            info.setReturnValue(chosen);
        }
    }
}
