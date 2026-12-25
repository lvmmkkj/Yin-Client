package com.yinclient.moderno.mixin;

import com.yinclient.moderno.core.BlurSwitch;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

/** Acrescenta o Motion Blur aos efeitos de tela do quadro. */
@Mixin(GameRenderer.class)
public class MotionBlurMixin {

    @ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
    private List<Identifier> yin$blur(List<Identifier> effects) {
        if (BlurSwitch.level() == 0) {
            return effects;
        }
        List<Identifier> all = new ArrayList<>(effects);
        all.add(Identifier.fromNamespaceAndPath("yinclient", "motionblur_" + BlurSwitch.level()));
        return all;
    }
}
