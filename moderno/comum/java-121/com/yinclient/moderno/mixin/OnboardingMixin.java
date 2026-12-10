package com.yinclient.moderno.mixin;

import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import org.spongepowered.asm.mixin.Mixin;

/** A partir da 1.21 a tela de boas-vindas já usa o fundo da tela base, que o MenuBackgroundMixin troca. */
@Mixin(AccessibilityOnboardingScreen.class)
public class OnboardingMixin {
}
