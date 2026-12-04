package com.yinclient.util;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.Sys;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;

/** Abre arquivos, pastas e endereços no programa padrão do sistema. */
public final class Desktops {

    private Desktops() {
    }

    public static boolean open(File file) {
        return browse(file.toURI());
    }

    public static boolean browse(URI address) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(address);
                return true;
            }
        } catch (Exception e) {
            LogManager.getLogger("YinClient").warn("O sistema não abriu pelo método padrão", e);
        }
        return Sys.openURL(address.toString());
    }
}
