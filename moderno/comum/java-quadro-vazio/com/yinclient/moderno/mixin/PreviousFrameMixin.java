package com.yinclient.moderno.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Só a 1.21.4 precisa guardar o quadro anterior por conta própria. */
@Mixin(Minecraft.class)
public class PreviousFrameMixin {
}
