package com.yinclient.staff.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.yinclient.staff.common.Wire;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Chamadas HTTP do bot (Discord e GitHub), com uma nova tentativa quando o limite (429) é atingido. */
final class DiscordRest {

    static final String API = "https://discord.com/api/v10";
    private static final String AGENT = "DiscordBot (https://github.com/lvmmkkj/Yin-Client, 1)";

    private final String token;

    DiscordRest(String token) {
        this.token = token;
    }

    static final class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        boolean ok() {
            return status >= 200 && status < 300;
        }

        JsonElement json() throws IOException {
            try {
                return new JsonParser().parse(body);
            } catch (RuntimeException e) {
                throw new IOException("resposta inesperada");
            }
        }
    }

    /** Chamada à API do Discord, com o token do bot. */
    Response discord(String method, String path, String body) throws IOException {
        return call(method, API + path, body, "Bot " + token);
    }

    /** Chamada sem token (GitHub, webhooks de interação). */
    static Response open(String method, String address, String body) throws IOException {
        return call(method, address, body, null);
    }

    private static Response call(String method, String address, String body, String auth) throws IOException {
        for (int attempt = 0; ; attempt++) {
            HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent", AGENT);
            if (auth != null) {
                connection.setRequestProperty("Authorization", auth);
            }
            try {
                if (body != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(body.getBytes(Wire.UTF_8));
                    }
                }
                int status = connection.getResponseCode();
                String text = read(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
                if (status == 429 && attempt == 0) {
                    double wait = 1;
                    try {
                        wait = new JsonParser().parse(text).getAsJsonObject().get("retry_after").getAsDouble();
                    } catch (RuntimeException e) {
                        // Sem o tempo, espera um segundo.
                    }
                    sleep((long) Math.min(30000, Math.max(250, wait * 1000)));
                    continue;
                }
                return new Response(status, text);
            } finally {
                connection.disconnect();
            }
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int read; (read = stream.read(buffer)) > 0; ) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), Wire.UTF_8);
        }
    }

    static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
