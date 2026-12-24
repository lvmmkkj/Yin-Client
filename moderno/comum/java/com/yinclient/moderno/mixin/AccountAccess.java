package com.yinclient.moderno.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A sessão do jogo, para a troca de conta. */
@Mixin(Minecraft.class)
public interface AccountAccess {

    @Accessor("userApiService")
    UserApiService yin$userApi();

    @Accessor("profileKeyPairManager")
    ProfileKeyPairManager yin$keys();

    @Mutable
    @Accessor("user")
    void yin$user(User user);

    @Mutable
    @Accessor("userApiService")
    void yin$userApi(UserApiService service);

    @Mutable
    @Accessor("profileKeyPairManager")
    void yin$keys(ProfileKeyPairManager keys);
}
