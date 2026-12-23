package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** Baús, placas e cabeças escondidos atrás de paredes não são desenhados. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void yin$cull(BlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers,
                          CallbackInfo callback) {
        if (!Hooks.drawsBlock(block)) {
            callback.cancel();
        }
    }
}
