package com.yinclient.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/** A versão publicada mais recente, como o GitHub a descreve. */
final class Release {

    /** Só arquivos publicados neste repositório são aceitos. */
    static final String DOWNLOADS = "https://github.com/lvmmkkj/Yin-Client/releases/download/";
    private static final Pattern VERSION = Pattern.compile("\\d{1,4}(\\.\\d{1,4}){1,3}");
    private static final Pattern DIGEST = Pattern.compile("sha256:[0-9a-f]{64}");

    final String version;
    final String file;
    final String address;
    final String sha256;

    private Release(String version, String file, String address, String sha256) {
        this.version = version;
        this.file = file;
        this.address = address;
        this.sha256 = sha256;
    }

    static Release parse(String json) throws IOException {
        return parse(json, "yinclient-");
    }

    /** @param prefix o começo do nome do arquivo, antes do número da versão */
    static Release parse(String json, String prefix) throws IOException {
        try {
            JsonObject root = new JsonParser().parse(json).getAsJsonObject();
            String version = root.get("tag_name").getAsString().replaceFirst("^v", "");
            if (!VERSION.matcher(version).matches()) {
                throw new IOException("Versão publicada em formato inesperado");
            }
            String file = prefix + version + ".jar";
            for (JsonElement element : root.getAsJsonArray("assets")) {
                JsonObject asset = element.getAsJsonObject();
                if (!file.equals(asset.get("name").getAsString())) {
                    continue;
                }
                String address = asset.get("browser_download_url").getAsString();
                String digest = asset.get("digest").getAsString();
                if (!address.equals(DOWNLOADS + "v" + version + "/" + file) || !DIGEST.matcher(digest).matches()) {
                    throw new IOException("Arquivo publicado com endereço ou assinatura inesperados");
                }
                return new Release(version, file, address, digest.substring(7));
            }
            throw new IOException("A versão publicada não tem o arquivo " + file);
        } catch (RuntimeException e) {
            throw new IOException("Resposta inesperada ao procurar versões", e);
        }
    }

    /** Compara número a número: 0.10.0 é mais nova que 0.9.1. */
    static boolean isNewer(String candidate, String current) {
        String[] first = candidate.split("\\.");
        String[] second = current.split("\\.");
        for (int i = 0; i < Math.max(first.length, second.length); i++) {
            int a = i < first.length ? Integer.parseInt(first[i]) : 0;
            int b = i < second.length ? Integer.parseInt(second[i]) : 0;
            if (a != b) {
                return a > b;
            }
        }
        return false;
    }

    /** @return se o conteúdo baixado é exatamente o arquivo publicado */
    boolean matches(byte[] content) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte part : MessageDigest.getInstance("SHA-256").digest(content)) {
                hex.append(String.format("%02x", part & 0xFF));
            }
            return sha256.contentEquals(hex);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
