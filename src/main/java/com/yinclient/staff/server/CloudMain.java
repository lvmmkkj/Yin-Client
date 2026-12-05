package com.yinclient.staff.server;

/**
 * Partida em uma hospedagem de sites: atende por WebSocket na porta 8080, e a hospedagem cuida
 * do certificado. A equipe vem da variável {@code YIN_EQUIPE}.
 */
public final class CloudMain {

    private CloudMain() {
    }

    public static void main(String[] args) throws Exception {
        // Conferir imagens não precisa de tela.
        System.setProperty("java.awt.headless", "true");
        ServerMain.main(new String[]{"--web"});
    }
}
