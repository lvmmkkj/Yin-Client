package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O Forge 1.8.9 não tem evento de fechamento do jogo, por isso o Mixin. */
@Mixin(Minecraft.class)
public class MixinMinecraft {

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void yinclient$onShutdown(CallbackInfo ci) {
        ClientCore.getInstance().onShutdown();
    }
}
