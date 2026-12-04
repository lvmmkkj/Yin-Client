package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O ícone acompanha o nome: só aparece quando, e onde, o jogo desenha o nome. */
@Mixin(Render.class)
public class MixinRender {

    @Inject(method = "renderLivingLabel", at = @At("TAIL"))
    private void yinclient$nameIcon(Entity entity, String text, double x, double y, double z, int maxDistance,
                                    CallbackInfo callback) {
        ClientCore.getInstance().onNameLabel(entity, text, x, y, z, maxDistance);
    }
}
