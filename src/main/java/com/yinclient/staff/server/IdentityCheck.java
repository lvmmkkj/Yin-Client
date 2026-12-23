package com.yinclient.staff.server;

import com.google.gson.JsonObject;
import com.yinclient.staff.common.Wire;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Confirma que quem se conectou controla a conta do Minecraft com aquele nome. */
public interface IdentityCheck {

    /** @return o id fixo da conta, ou {@code null} se não confirmou */
    String confirms(String name, String proofId) throws IOException;

    /** Mesma consulta que os servidores de jogo originais fazem à Mojang. */
    IdentityCheck MOJANG = new IdentityCheck() {
        @Override
        public String confirms(String name, String proofId) throws IOException {
            URL url = new URL("https://sessionserver.mojang.com/session/minecraft/hasJoined?username="
                    + URLEncoder.encode(name, "UTF-8") + "&serverId=" + proofId);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            try {
                if (connection.getResponseCode() != 200) {
                    return null;
                }
                StringBuilder body = new StringBuilder();
                try (BufferedReader in = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), Wire.UTF_8))) {
                    String line;
                    while ((line = in.readLine()) != null && body.length() < 65536) {
                        body.append(line);
                    }
                }
                JsonObject profile = Wire.parse(body.toString());
                return profile != null && Wire.text(profile, "name").equalsIgnoreCase(name)
                        && !Wire.text(profile, "id").isEmpty() ? Wire.text(profile, "id") : null;
            } finally {
                connection.disconnect();
            }
        }
    };

    /** Só para testes no próprio computador, onde o jogo roda sem conta original. */
    IdentityCheck LOCAL_TEST = new IdentityCheck() {
        @Override
        public String confirms(String name, String proofId) {
            return "local-" + name.toLowerCase(java.util.Locale.ROOT);
        }
    };
}
