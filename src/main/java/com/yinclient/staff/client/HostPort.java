package com.yinclient.staff.client;

import com.yinclient.staff.common.Wire;

import java.util.Locale;

/**
 * Endereço digitado como "servidor" ou "servidor:porta" (conexão direta), ou como
 * "wss://servidor" (WebSocket, usado em hospedagens de sites).
 */
final class HostPort {

    final String host;
    final int port;

    final boolean web;

    private HostPort(String host, int port, boolean web) {
        this.host = host;
        this.port = port;
        this.web = web;
    }

    static HostPort parse(String text) {
        String value = text.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        // "ws://" só dispensa o certificado no próprio computador, como a conexão direta.
        boolean plain = lower.startsWith("ws://");
        boolean web = plain || lower.startsWith("wss://");
        if (web) {
            value = value.substring(plain ? 5 : 6);
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        // Os endereços da Discloud só publicam sites.
        String name = value.toLowerCase(Locale.ROOT);
        web |= name.endsWith(".discloud.dev") || name.endsWith(".discloud.app");
        int colon = value.lastIndexOf(':');
        String host = colon < 0 ? value : value.substring(0, colon);
        int port = !web ? Wire.DEFAULT_PORT : plain ? 80 : 443;
        if (colon >= 0) {
            String digits = value.substring(colon + 1);
            port = digits.matches("\\d{1,5}") ? Integer.parseInt(digits) : 0;
        }
        if (host.isEmpty() || host.indexOf('/') >= 0 || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Endereço do servidor de equipe inválido. Use servidor:porta.");
        }
        return new HostPort(host, port, web);
    }
}
