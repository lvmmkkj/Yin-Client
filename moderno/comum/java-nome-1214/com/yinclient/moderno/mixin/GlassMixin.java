package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Limpa o miolo das texturas de vidro quando o módulo está ligado, deixando só a moldura. */
@Mixin(SpriteContents.class)
public abstract class GlassMixin {

    @Final
    @Shadow
    private NativeImage originalImage;

    private boolean yin$done;

    @Inject(method = "increaseMipLevel", at = @At("HEAD"))
    private void yin$mips(int levels, CallbackInfo info) {
        yin$glass(info);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void yin$glass(CallbackInfo info) {
        if (yin$done) {
            return;
        }
        String path = ((SpriteContents) (Object) this).name().getPath();
        boolean clear = path.equals("block/glass");
        boolean stained = path.endsWith("_stained_glass");
        if (!clear && !stained) {
            return;
        }
        int mode = Hooks.glassMode();
        Hooks.glassApplied = mode;
        yin$done = true;
        if (mode == 0 || stained && mode < 2) {
            return;
        }
        int keep = stained ? 35 : 0;
        int width = originalImage.getWidth();
        int border = Math.max(1, width / 16);
        for (int y = border; y < originalImage.getHeight() - border && y < width - border; y++) {
            for (int x = border; x < width - border; x++) {
                int argb = originalImage.getPixel(x, y);
                originalImage.setPixel(x, y, argb & 0x00FFFFFF | (argb >>> 24) * keep / 100 << 24);
            }
        }
    }
}
