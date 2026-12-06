package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Põe o cargo da equipe antes do nome sobre a cabeça. */
@Mixin(EntityRenderer.class)
public class TagMixin {

    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void yin$tag(Entity entity, CallbackInfoReturnable<Component> info) {
        if (entity instanceof AbstractClientPlayer && info.getReturnValue() != null) {
            AbstractClientPlayer player = (AbstractClientPlayer) entity;
            String prefix = Hooks.nameTag(player.getName().getString(), player.getUUID());
            if (prefix != null) {
                info.setReturnValue(Component.literal(prefix + " §r").append(info.getReturnValue()));
            }
        }
    }
}
