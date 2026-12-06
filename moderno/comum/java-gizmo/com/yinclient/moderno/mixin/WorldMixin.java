package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.game.GizmoPainter;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class WorldMixin {

    @Inject(method = "emitGizmos", at = @At("HEAD"))
    private void yin$world(CallbackInfo info) {
        Hooks.world(new GizmoPainter());
    }
}
