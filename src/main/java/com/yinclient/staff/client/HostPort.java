package com.yinclient.staff.client;

import com.yinclient.staff.common.Wire;

/** Endereço digitado como "servidor" ou "servidor:porta". */
final class HostPort {

    final String host;
    final int port;

    private HostPort(String host, int port) {
        this.host = host;
        this.port = port;
    }

    static HostPort parse(String text) {
        String value = text.trim();
        int colon = value.lastIndexOf(':');
        String host = colon < 0 ? value : value.substring(0, colon);
        int port = Wire.DEFAULT_PORT;
        if (colon >= 0) {
            String digits = value.substring(colon + 1);
            port = digits.matches("\\d{1,5}") ? Integer.parseInt(digits) : 0;
        }
        if (host.isEmpty() || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Endereço do servidor de equipe inválido. Use servidor:porta.");
        }
        return new HostPort(host, port);
    }
}
