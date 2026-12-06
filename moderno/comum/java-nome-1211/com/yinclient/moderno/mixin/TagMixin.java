package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Põe o cargo da equipe antes do nome, só enquanto o jogo desenha o nome sobre a cabeça. */
@Mixin(Player.class)
public class TagMixin {

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void yin$tag(CallbackInfoReturnable<Component> info) {
        if (Hooks.drawing && (Object) this instanceof AbstractClientPlayer) {
            AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
            String prefix = Hooks.nameTag(player.getName().getString(), player.getUUID());
            if (prefix != null) {
                info.setReturnValue(Component.literal(prefix + " §r").append(info.getReturnValue()));
            }
        }
    }
}
