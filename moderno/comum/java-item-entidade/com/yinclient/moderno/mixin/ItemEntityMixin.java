package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.ItemLay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Physics: no lugar do flutuar e girar, o item deitado no chão. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityMixin {

    @Inject(method = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
    private void yin$lay(ItemEntity item, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers,
                         int light, CallbackInfo callback) {
        if (!Hooks.enabled("Item Physics")) {
            return;
        }
        // Volta ao ponto da entidade, sem o flutuar nem o giro do jogo.
        pose.popPose();
        pose.pushPose();
        boolean block = Minecraft.getInstance().getItemRenderer()
                .getModel(item.getItem(), item.level(), null, item.getId()).isGui3d();
        ItemLay.apply(pose, item.bobOffs, block);
    }
}
