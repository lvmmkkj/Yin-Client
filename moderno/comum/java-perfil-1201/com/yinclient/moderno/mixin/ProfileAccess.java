package com.yinclient.moderno.mixin;

import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A skin da conta, que a 1.20.1 busca quando está vazia. */
@Mixin(Minecraft.class)
public interface ProfileAccess {

    @Accessor("profileProperties")
    PropertyMap yin$properties();
}
