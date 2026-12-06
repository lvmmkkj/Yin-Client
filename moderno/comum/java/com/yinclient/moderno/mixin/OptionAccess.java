package com.yinclient.moderno.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OptionInstance.class)
public interface OptionAccess {

    @Accessor("value")
    void yin$setRaw(Object value);
}
