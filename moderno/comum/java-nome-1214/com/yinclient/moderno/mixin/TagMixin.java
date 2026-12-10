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

/** Põe o cargo da equipe antes do nome e a vida depois dele sobre a cabeça. */
@Mixin(EntityRenderer.class)
public class TagMixin {

    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
    private void yin$tag(Entity entity, CallbackInfoReturnable<Component> info) {
        if (entity instanceof AbstractClientPlayer && info.getReturnValue() != null) {
            AbstractClientPlayer player = (AbstractClientPlayer) entity;
            String prefix = Hooks.nameTag(player.getName().getString(), player.getUUID());
            if (prefix != null) {
                info.setReturnValue(yin$build(prefix).append(info.getReturnValue()));
            }
            String suffix = Hooks.nameSuffix(player.getId());
            if (suffix != null) {
                info.setReturnValue(Component.empty().append(info.getReturnValue()).append(yin$glyphs(suffix)));
            }
        }
    }

    private static net.minecraft.network.chat.MutableComponent yin$build(String prefix) {
        return yin$glyphs(prefix).append(Component.literal(" §r"));
    }

    /** Texto com os ícones da fonte própria do client (cargos e corações) no lugar dos caracteres reservados. */
    private static net.minecraft.network.chat.MutableComponent yin$glyphs(String prefix) {
        net.minecraft.network.chat.MutableComponent result = Component.literal("");
        StringBuilder text = new StringBuilder();
        for (char c : prefix.toCharArray()) {
            if (c >= '' && c <= '') {
                if (text.length() > 0) {
                    result.append(Component.literal(text.toString()));
                    text.setLength(0);
                }
                result.append(com.yinclient.moderno.NameIcon.of(c));
            } else {
                text.append(c);
            }
        }
        return result.append(Component.literal(text.toString()));
    }
}
