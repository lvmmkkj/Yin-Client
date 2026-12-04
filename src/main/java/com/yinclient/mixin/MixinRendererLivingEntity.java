package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** O jogo nunca desenha o nome de quem está controlando a câmera. */
@Mixin(RendererLivingEntity.class)
public class MixinRendererLivingEntity {

    @Inject(method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z", at = @At("HEAD"), cancellable = true)
    private void yinclient$ownName(EntityLivingBase entity, CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getMinecraft();
        if (entity == mc.thePlayer && mc.gameSettings.thirdPersonView != 0 && Minecraft.isGuiEnabled()
                && !(mc.currentScreen instanceof GuiContainer) && !entity.isInvisible()
                && (ClientCore.getInstance().getModules().showsOwnName()
                || ClientCore.getInstance().ownBadge() != null)) {
            cir.setReturnValue(true);
        }
    }
}
