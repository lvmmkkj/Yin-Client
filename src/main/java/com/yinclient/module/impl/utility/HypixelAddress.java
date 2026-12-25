package com.yinclient.module.impl.utility;

import java.util.Locale;

public final class HypixelAddress {

    private HypixelAddress() {
    }

    /** Só o domínio oficial: "hypixel.net.outro.com" não vale. */
    public static boolean matches(String address) {
        if (address == null) {
            return false;
        }
        String host = address.trim().toLowerCase(Locale.ROOT).split(":")[0];
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net");
    }
}
