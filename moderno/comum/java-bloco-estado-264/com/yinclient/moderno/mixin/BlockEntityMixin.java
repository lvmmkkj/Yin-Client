package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** Baús, placas e cabeças escondidos atrás de paredes não são desenhados. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityMixin {

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private void yin$cull(BlockEntity block, float partialTick, ModelFeatureRenderer.CrumblingOverlay crumbling, boolean outline,
                          CallbackInfoReturnable<BlockEntityRenderState> callback) {
        if (!Hooks.drawsBlock(block)) {
            callback.setReturnValue(null);
        }
    }
}
