package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ScreenShotHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;

/** Troca a mensagem "captura salva" pela que tem botões. */
@Mixin(ScreenShotHelper.class)
public class MixinScreenShotHelper {

    @Inject(method = "saveScreenshot(Ljava/io/File;Ljava/lang/String;IILnet/minecraft/client/shader/Framebuffer;)"
            + "Lnet/minecraft/util/IChatComponent;", at = @At("RETURN"), cancellable = true)
    private static void yinclient$saved(File directory, String name, int width, int height, Framebuffer buffer,
                                        CallbackInfoReturnable<IChatComponent> info) {
        info.setReturnValue(ClientCore.getInstance().onScreenshot(info.getReturnValue()));
    }
}
