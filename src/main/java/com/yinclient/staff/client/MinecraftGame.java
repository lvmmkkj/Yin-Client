package com.yinclient.staff.client;

import net.minecraft.client.Minecraft;

/** O jogador desta sessão do jogo. */
public final class MinecraftGame implements StaffService.Game {

    @Override
    public String playerName() {
        return Minecraft.getMinecraft().getSession().getUsername();
    }

    /** O token da sessão vai somente para a Mojang, pela biblioteca do próprio jogo. */
    @Override
    public void prove(String proofId) throws Exception {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getSessionService().joinServer(mc.getSession().getProfile(), mc.getSession().getToken(), proofId);
    }
}
