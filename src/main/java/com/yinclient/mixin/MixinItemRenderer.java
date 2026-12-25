package com.yinclient.mixin;

import com.yinclient.module.impl.visual.OldAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O jogo passa balanço zero à mão que está usando um item; o módulo devolve o balanço. */
@Mixin(ItemRenderer.class)
public class MixinItemRenderer {

    @Unique
    private float yinclient$partialTicks;

    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void yinclient$remember(float partialTicks, CallbackInfo ci) {
        yinclient$partialTicks = partialTicks;
    }

    @ModifyArg(method = "renderItemInFirstPerson", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V"))
    private float yinclient$swingWhileUsing(float swing) {
        Minecraft mc = Minecraft.getMinecraft();
        if (swing != 0 || !OldAnimations.active() || mc.thePlayer == null) {
            return swing;
        }
        return mc.thePlayer.getSwingProgress(yinclient$partialTicks);
    }
}
