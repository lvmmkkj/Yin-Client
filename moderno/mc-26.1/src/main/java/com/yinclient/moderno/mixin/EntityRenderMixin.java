package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Só o desenho é pulado: a entidade continua no mundo, com as mesmas colisões. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderMixin {

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    /** Na 26.1 shouldRender não recebe mais o partialTick. */
    private void yin$cull(Entity entity, Frustum frustum, double x, double y, double z,
                          CallbackInfoReturnable<Boolean> info) {
        if (info.getReturnValueZ() && !Hooks.draws(entity, x, y, z)) {
            info.setReturnValue(false);
        }
    }
}
