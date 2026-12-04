package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Horário e clima visuais. Só o mundo do cliente é alterado: o servidor interno
 * roda em outra thread e precisa dos valores verdadeiros.
 */
@Mixin(World.class)
public class MixinWorld {

    @Inject(method = "getCelestialAngle", at = @At("HEAD"), cancellable = true)
    private void yinclient$skyTime(float partialTicks, CallbackInfoReturnable<Float> cir) {
        World world = (World) (Object) this;
        if (!world.isRemote) {
            return;
        }
        long time = world.getWorldTime();
        long shown = ClientCore.getInstance().getModules().modifySkyTime(time);
        if (shown != time) {
            cir.setReturnValue(world.provider.calculateCelestialAngle(shown, partialTicks));
        }
    }

    @Inject(method = "getRainStrength", at = @At("RETURN"), cancellable = true)
    private void yinclient$rain(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (((World) (Object) this).isRemote) {
            cir.setReturnValue(ClientCore.getInstance().getModules().modifyRainStrength(cir.getReturnValueF()));
        }
    }

    @Inject(method = "getThunderStrength", at = @At("RETURN"), cancellable = true)
    private void yinclient$thunder(float partialTicks, CallbackInfoReturnable<Float> cir) {
        if (((World) (Object) this).isRemote) {
            cir.setReturnValue(ClientCore.getInstance().getModules().modifyThunderStrength(cir.getReturnValueF()));
        }
    }
}
