package com.yinclient.moderno.game;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.network.EventLoopGroupHolder;

import java.net.UnknownHostException;

/** O que muda entre versões para criar, consultar e entrar num servidor. */
final class ServerLink {

    private ServerLink() {
    }

    static ServerData create(String name, String address) {
        return new ServerData(name, address, ServerData.Type.OTHER);
    }

    static void ping(ServerStatusPinger pinger, ServerData data) throws UnknownHostException {
        pinger.pingServer(data, () -> {
        }, () -> {
        }, EventLoopGroupHolder.remote(Minecraft.getInstance().options.useNativeTransport()));
    }

    static void connect(ServerData data) {
        ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), ServerAddress.parseString(data.ip),
                data, false, null);
    }
}
