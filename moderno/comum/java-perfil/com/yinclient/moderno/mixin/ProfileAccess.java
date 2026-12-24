package com.yinclient.moderno.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** O perfil (skin) e as permissões da conta, que o jogo busca uma vez ao abrir. */
@Mixin(Minecraft.class)
public interface ProfileAccess {

    @Accessor("profileFuture")
    CompletableFuture<ProfileResult> yin$profile();

    @Accessor("userPropertiesFuture")
    CompletableFuture<UserApiService.UserProperties> yin$properties();

    @Mutable
    @Accessor("profileFuture")
    void yin$profile(CompletableFuture<ProfileResult> profile);

    @Mutable
    @Accessor("userPropertiesFuture")
    void yin$properties(CompletableFuture<UserApiService.UserProperties> properties);
}
