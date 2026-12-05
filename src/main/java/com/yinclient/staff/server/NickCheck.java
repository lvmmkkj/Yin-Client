package com.yinclient.staff.server;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Diz se um nick pertence a uma conta original, que ninguém pode registrar para uma skin. */
public interface NickCheck {

    boolean isOriginal(String name) throws IOException;

    NickCheck MOJANG = new NickCheck() {
        @Override
        public boolean isOriginal(String name) throws IOException {
            URL url = new URL("https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(name, "UTF-8"));
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            try {
                int status = connection.getResponseCode();
                if (status == 200) {
                    return true;
                }
                if (status == 204 || status == 404) {
                    return false;
                }
                // Na dúvida, nada é registrado.
                throw new IOException("A Mojang respondeu " + status);
            } finally {
                connection.disconnect();
            }
        }
    };

    /** Só para testes no próprio computador. */
    NickCheck NONE = new NickCheck() {
        @Override
        public boolean isOriginal(String name) {
            return false;
        }
    };
}
