package com.yinclient.moderno.game;

import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.yinclient.moderno.mixin.ProfileAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import java.util.concurrent.CompletableFuture;

/** O que o jogo guarda sobre a conta além da sessão, da 1.20.4 em diante. */
final class SessionProfile {

    private SessionProfile() {
    }

    /** @return o que devolve o perfil de agora */
    static Runnable save() {
        ProfileAccess access = (ProfileAccess) Minecraft.getInstance();
        CompletableFuture<ProfileResult> profile = access.yin$profile();
        CompletableFuture<UserApiService.UserProperties> properties = access.yin$properties();
        return () -> {
            access.yin$profile(profile);
            access.yin$properties(properties);
        };
    }

    /** Busca a skin e as permissões da conta nova sem travar o jogo. */
    static void load(User user, UserApiService api, Object service, boolean online) {
        Minecraft mc = Minecraft.getInstance();
        ProfileAccess access = (ProfileAccess) mc;
        access.yin$profile(CompletableFuture.completedFuture(null));
        access.yin$properties(CompletableFuture.completedFuture(UserApiService.OFFLINE_PROPERTIES));
        if (!online) {
            return;
        }
        MinecraftSessionService sessions = (MinecraftSessionService) service;
        CompletableFuture.supplyAsync(() -> sessions.fetchProfile(user.getProfileId(), true))
                .thenAcceptAsync(result -> {
                    // Outra troca pode ter acontecido enquanto a resposta não vinha.
                    if (mc.getUser() == user) {
                        access.yin$profile(CompletableFuture.completedFuture(result));
                    }
                }, mc);
        CompletableFuture.supplyAsync(() -> {
            try {
                return api.fetchProperties();
            } catch (com.mojang.authlib.exceptions.AuthenticationException e) {
                return UserApiService.OFFLINE_PROPERTIES;
            }
        }).thenAcceptAsync(result -> {
            if (mc.getUser() == user) {
                access.yin$properties(CompletableFuture.completedFuture(result));
            }
        }, mc);
    }
}
