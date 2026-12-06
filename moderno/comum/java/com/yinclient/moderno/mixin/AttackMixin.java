package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Só observa o golpe; nada do que é enviado ao servidor muda. */
@Mixin(MultiPlayerGameMode.class)
public class AttackMixin {

    @Inject(method = "attack", at = @At("HEAD"))
    private void yin$attack(Player player, Entity target, CallbackInfo info) {
        Hooks.attack(target);
    }
}
