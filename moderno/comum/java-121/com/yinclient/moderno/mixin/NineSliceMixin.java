package com.yinclient.moderno.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** Só a 1.20.1 precisa trocar a folha dos botões; aqui eles já usam os sprites do Yin. */
@Mixin(Minecraft.class)
public class NineSliceMixin {
}
