package com.yinclient;

import com.yinclient.core.ClientCore;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

/** Ponto de entrada do Forge. Toda a lógica fica em {@link ClientCore}. */
@Mod(modid = YinClient.MOD_ID, name = YinClient.NAME, version = YinClient.VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class YinClient {

    public static final String MOD_ID = "yinclient";
    public static final String NAME = "Yin Client";
    // Manter igual a "version" em gradle.properties.
    public static final String VERSION = "0.12.0";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientCore.getInstance().onStart();
    }
}
