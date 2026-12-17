package com.yinclient.moderno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fora de um mundo o jogo prende os menus em 60 quadros por segundo, e em monitores mais rápidos a tela
 * inicial e os menus do client pareciam travados. Usa o limite escolhido nas opções.
 */
@Mixin(Minecraft.class)
public class MenuFpsMixin {

    /** Até a 1.21.1 o limite sai deste método do próprio jogo. */
    @ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"), require = 0)
    private int yin$menuFps(int limit) {
        return com.yinclient.moderno.core.Hooks.menuFps(limit);
    }
}
