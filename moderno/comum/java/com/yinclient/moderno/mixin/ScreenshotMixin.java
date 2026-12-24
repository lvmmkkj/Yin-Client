package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/** Com os botões do Yin no chat, o aviso do jogo sobre a captura salva some: como no 1.8.9, fica um só. */
@Mixin(Screenshot.class)
public class ScreenshotMixin {

    @ModifyVariable(method = "grab", at = @At("HEAD"), argsOnly = true)
    private static Consumer<Component> yin$quiet(Consumer<Component> original) {
        return message -> {
            boolean saved = message.getContents() instanceof TranslatableContents
                    && "screenshot.success".equals(((TranslatableContents) message.getContents()).getKey());
            if (!saved || !Hooks.announcesScreenshots()) {
                original.accept(message);
            }
        };
    }
}
