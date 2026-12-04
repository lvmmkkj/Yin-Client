package com.yinclient.mixin;

import com.yinclient.render.RenderBudget;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Com o FPS baixo, a reconstrução de pedaços distantes ganha menos tempo por quadro. */
@Mixin(RenderGlobal.class)
public class MixinRenderGlobal {

    @ModifyVariable(method = "updateChunks", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private long yinclient$chunkBudget(long deadline) {
        float share = RenderBudget.chunkWork;
        if (share >= 1.0F) {
            return deadline;
        }
        long now = System.nanoTime();
        return now + (long) (Math.max(0, deadline - now) * share);
    }
}
