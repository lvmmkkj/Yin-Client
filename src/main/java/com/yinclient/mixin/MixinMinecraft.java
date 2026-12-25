package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.utility.CpsLimiter;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O Forge 1.8.9 não tem evento de fechamento do jogo, por isso o Mixin. */
@Mixin(Minecraft.class)
public class MixinMinecraft {

    @Unique
    private long yinclient$lastShot;

    /** Um aperto do F2 chegava a salvar duas capturas iguais, com duas mensagens no chat. */
    @Inject(method = "dispatchKeypresses", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/ScreenShotHelper;saveScreenshot(Ljava/io/File;IILnet/minecraft/client/shader/Framebuffer;)"
                    + "Lnet/minecraft/util/IChatComponent;"))
    private void yinclient$oneShot(CallbackInfo ci) {
        long now = System.currentTimeMillis();
        if (now - yinclient$lastShot < 500) {
            ci.cancel();
        }
        yinclient$lastShot = now;
    }

    @Inject(method = "clickMouse", at = @At("HEAD"), cancellable = true)
    private void yinclient$leftLimit(CallbackInfo ci) {
        if (!CpsLimiter.allow(0)) {
            ci.cancel();
        }
    }

    @Inject(method = "rightClickMouse", at = @At("HEAD"), cancellable = true)
    private void yinclient$rightLimit(CallbackInfo ci) {
        if (!CpsLimiter.allow(1)) {
            ci.cancel();
        }
    }

    @Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
    private void yinclient$onShutdown(CallbackInfo ci) {
        ClientCore.getInstance().onShutdown();
        // Com a janela já fechada, a tela "salvando" lança um erro que o jogo engole, e ele sai sem esperar o
        // servidor interno: dois desligamentos ao mesmo tempo. Sem a tela, a espera acontece.
        ((Minecraft) (Object) this).loadingScreen = null;
    }
}
