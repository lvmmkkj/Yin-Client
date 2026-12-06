package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.game.LinePainter;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class WorldMixin {

    /** O jogo chama duas vezes por quadro, antes e depois do que é translúcido. */
    @Inject(method = "render", at = @At("HEAD"))
    private void yin$world(PoseStack poses, Frustum frustum, MultiBufferSource.BufferSource buffers,
                           double x, double y, double z, boolean translucent, CallbackInfo info) {
        if (!translucent) {
            LinePainter painter = new LinePainter(poses, buffers, x, y, z);
            Hooks.world(painter);
            painter.flush();
        }
    }
}
