package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public class WeatherMixin {

    // Só o mundo desenhado na tela: o do servidor local continua com o clima dele.
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
    private void yin$rain(CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientLevel) {
            info.setReturnValue(Hooks.rain(info.getReturnValueF()));
        }
    }

    @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
    private void yin$thunder(CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientLevel) {
            info.setReturnValue(Hooks.thunder(info.getReturnValueF()));
        }
    }
}
