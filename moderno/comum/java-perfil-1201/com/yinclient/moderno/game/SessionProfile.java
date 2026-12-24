package com.yinclient.moderno.game;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.properties.PropertyMap;
import com.yinclient.moderno.mixin.ProfileAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

/** O que a 1.20.1 guarda sobre a conta além da sessão. */
final class SessionProfile {

    private SessionProfile() {
    }

    /** @return o que devolve o perfil de agora */
    static Runnable save() {
        PropertyMap properties = ((ProfileAccess) Minecraft.getInstance()).yin$properties();
        PropertyMap kept = new PropertyMap();
        kept.putAll(properties);
        return () -> {
            properties.clear();
            properties.putAll(kept);
        };
    }

    /** Vazias, as propriedades são buscadas de novo pelo jogo para a conta nova. */
    static void load(User user, UserApiService api, Object service, boolean online) {
        ((ProfileAccess) Minecraft.getInstance()).yin$properties().clear();
    }
}
