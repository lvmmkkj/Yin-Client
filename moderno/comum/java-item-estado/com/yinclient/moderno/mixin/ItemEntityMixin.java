package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.ItemLay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: no lugar do flutuar e girar, o item deitado no chão. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityMixin {

    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void yin$lay(ItemEntityRenderState state, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo callback) {
        if (!Hooks.enabled("Item Physics") || state.item.isEmpty()) {
            return;
        }
        pose.pushPose();
        ItemLay.apply(pose, state.bobOffset, state.item.usesBlockLight());
        ItemEntityRenderer.renderMultipleFromCount(pose, buffers, light, state, RandomSource.create());
        pose.popPose();
        callback.cancel();
    }
}
