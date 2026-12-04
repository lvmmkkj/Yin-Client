package com.yinclient.screenshot;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * Envia uma imagem ao catbox.moe, sem conta, e devolve o link público. Só é chamado depois
 * de o jogador confirmar na tela de capturas.
 */
public final class ShotUploader {

    public static final String HOST = "catbox.moe";
    private static final String ENDPOINT = "https://catbox.moe/user/api.php";
    private static final Pattern LINK = Pattern.compile("https://files\\.catbox\\.moe/[A-Za-z0-9]{1,32}\\.png");
    private static final long MAX_BYTES = 20L * 1024 * 1024;
    private static final int MAX_ANSWER = 512;
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private final String endpoint;

    public ShotUploader() {
        this(ENDPOINT);
    }

    ShotUploader(String endpoint) {
        this.endpoint = endpoint;
    }

    public String upload(File file) throws IOException {
        if (file.length() > MAX_BYTES) {
            throw new IOException("Imagem grande demais para enviar (máximo 20 MB)");
        }
        byte[] image = Files.readAllBytes(file.toPath());
        if (image.length < 8 || (image[0] & 0xFF) != 0x89 || image[1] != 'P' || image[2] != 'N' || image[3] != 'G') {
            throw new IOException("O arquivo não é uma imagem PNG");
        }
        String boundary = "----yin" + Long.toHexString(new SecureRandom().nextLong());
        byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"reqtype\"\r\n\r\n"
                + "fileupload\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"fileToUpload\"; "
                + "filename=\"captura.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(UTF_8);
        byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(UTF_8);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("User-Agent", "YinClient");
            connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            connection.setFixedLengthStreamingMode(head.length + image.length + tail.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(head);
                out.write(image);
                out.write(tail);
            }
            int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("O serviço de imagens recusou o envio (código " + status + ")");
            }
            String answer;
            try (InputStream in = connection.getInputStream()) {
                answer = read(in).trim();
            }
            if (!LINK.matcher(answer).matches()) {
                throw new IOException("O serviço de imagens deu uma resposta inesperada");
            }
            return answer;
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] chunk = new byte[256];
        int count;
        while (data.size() <= MAX_ANSWER && (count = in.read(chunk)) > 0) {
            data.write(chunk, 0, count);
        }
        return new String(data.toByteArray(), UTF_8);
    }
}
