package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public class ServerAddress extends TextHudModule {

    public ServerAddress() {
        super("Server Address", "Mostra o endereço do servidor conectado.", Category.UTILITY, 50, 14, "Servidor");
    }

    @Override
    protected String value() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isIntegratedServerRunning()) {
            return "Um jogador";
        }
        ServerData server = mc.getCurrentServerData();
        if (server == null || server.serverIP == null) {
            return mc.theWorld == null && isPreview() ? "mc.exemplo.com" : "-";
        }
        return server.serverIP;
    }

    @Override
    protected String widestValue() {
        return "Um jogador";
    }
}
