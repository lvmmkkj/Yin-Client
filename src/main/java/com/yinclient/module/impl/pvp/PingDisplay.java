package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;

public class PingDisplay extends TextHudModule {

    private final BooleanSetting colorByPing = register(new BooleanSetting("Cor pela latência", true));

    public PingDisplay() {
        super("Ping Display", "Mostra a latência até o servidor.", Category.PVP, 99, 1, "Ping");
    }

    /** Latência em ms, ou -1 enquanto o servidor não a informa. */
    private static int ping() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.getNetHandler() == null) {
            return -1;
        }
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        int reported = info == null ? -1 : info.getResponseTime();
        if (reported > 0 || mc.isSingleplayer()) {
            return reported;
        }
        // Há servidores que informam sempre 0; resta a medida feita pela lista de servidores.
        ServerData server = mc.getCurrentServerData();
        return server != null && server.pingToServer > 0 ? (int) server.pingToServer : -1;
    }

    @Override
    protected String value() {
        int ping = ping();
        return (ping < 0 ? "--" : Integer.toString(ping)) + " ms";
    }

    @Override
    protected String widestValue() {
        return "000 ms";
    }

    @Override
    protected Integer labelColor() {
        int ping = ping();
        if (!colorByPing.get() || ping < 0) {
            return null;
        }
        if (ping < 80) {
            return 0xFF7CC4FF;
        }
        return ping < 150 ? 0xFFF2C94C : 0xFFE5636B;
    }
}
