package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.utility.FriendRequest;
import com.yinclient.module.impl.utility.HypixelAddress;

/** Aceita pedidos de amizade, só no Hypixel. */
final class AutoFriend extends YinModule {

    private final Platform platform;

    AutoFriend(Platform platform) {
        super("AutoFriend", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void chat(String line) {
        String name = FriendRequest.sender(line);
        if (name != null && platform.inWorld() && HypixelAddress.matches(platform.serverAddress())) {
            platform.sendChat("/friend accept " + name);
        }
    }
}
