package com.yinclient.account;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Requisição HTTP mínima, separada para o login poder ser verificado sem rede. */
interface Http {

    final class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    /** @param body corpo para POST, ou {@code null} para GET. */
    Response send(String url, String contentType, String body, String bearer) throws IOException;

    Http DEFAULT = (url, contentType, body, bearer) -> {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        // Um redirecionamento não pode levar credenciais para outro endereço.
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept", "application/json");
        if (bearer != null) {
            connection.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        try {
            if (body != null) {
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", contentType);
                connection.setDoOutput(true);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            if (stream != null) {
                try (InputStream input = stream) {
                    byte[] buffer = new byte[4096];
                    for (int read = input.read(buffer); read >= 0; read = input.read(buffer)) {
                        text.write(buffer, 0, read);
                    }
                }
            }
            return new Response(status, new String(text.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            connection.disconnect();
        }
    };
}
