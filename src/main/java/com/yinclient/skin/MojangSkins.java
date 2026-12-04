package com.yinclient.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.account.AccountList;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Busca nos serviços públicos da Mojang a skin de um nick original. */
final class MojangSkins {

    private static final String PROFILE = "https://api.mojang.com/users/profiles/minecraft/";
    private static final String SESSION = "https://sessionserver.mojang.com/session/minecraft/profile/";
    private static final Pattern ID = Pattern.compile("[0-9a-fA-F]{32}");
    private static final Pattern TEXTURE = Pattern.compile("https?://textures\\.minecraft\\.net/texture/([0-9a-fA-F]+)");
    private static final int MAX_TEXTURE = 256 * 1024;

    /** Requisição separada para a leitura das respostas poder ser verificada sem rede. */
    interface Fetcher {
        /** @return o corpo da resposta, ou {@code null} se não houver nada nesse endereço */
        byte[] get(String url, int limit) throws IOException;
    }

    static final class Skin {
        /** O nick como a conta o escreve. */
        final String name;
        final byte[] png;
        final boolean thin;

        Skin(String name, byte[] png, boolean thin) {
            this.name = name;
            this.png = png;
            this.thin = thin;
        }
    }

    private MojangSkins() {
    }

    /** As mensagens das exceções são mostradas ao usuário. */
    static Skin fetch(String nick, Fetcher http) throws IOException {
        if (!AccountList.isValidName(nick)) {
            throw new IOException("Use de 3 a 16 letras, números ou _.");
        }
        byte[] found = http.get(PROFILE + nick, 4096);
        if (found == null || found.length == 0) {
            throw new IOException("Não há conta original com esse nick.");
        }
        try {
            JsonObject profile = object(found);
            String id = profile.get("id").getAsString();
            String name = profile.get("name").getAsString();
            if (!ID.matcher(id).matches() || !AccountList.isValidName(name)) {
                throw new IOException("A Mojang respondeu de um jeito inesperado.");
            }
            byte[] session = http.get(SESSION + id, 32 * 1024);
            if (session == null) {
                throw new IOException("A Mojang não devolveu o perfil desse nick.");
            }
            for (JsonElement property : object(session).getAsJsonArray("properties")) {
                JsonObject entry = property.getAsJsonObject();
                if (!"textures".equals(entry.get("name").getAsString())) {
                    continue;
                }
                JsonObject textures = object(Base64.getDecoder().decode(entry.get("value").getAsString()))
                        .getAsJsonObject("textures");
                if (!textures.has("SKIN")) {
                    break;
                }
                JsonObject skin = textures.getAsJsonObject("SKIN");
                Matcher address = TEXTURE.matcher(skin.get("url").getAsString());
                // Só o servidor de texturas da própria Mojang.
                if (!address.matches()) {
                    throw new IOException("A skin veio de um endereço desconhecido.");
                }
                boolean thin = skin.has("metadata") && skin.getAsJsonObject("metadata").has("model")
                        && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                byte[] png = http.get("https://textures.minecraft.net/texture/" + address.group(1), MAX_TEXTURE);
                if (png == null) {
                    throw new IOException("A imagem da skin não foi encontrada.");
                }
                return new Skin(name, png, thin);
            }
            throw new IOException("Essa conta usa a skin padrão do jogo.");
        } catch (RuntimeException e) {
            throw new IOException("A Mojang respondeu de um jeito inesperado.", e);
        }
    }

    private static JsonObject object(byte[] json) {
        return new JsonParser().parse(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    static final Fetcher HTTP = (url, limit) -> {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent", "YinClient");
        try {
            int status = connection.getResponseCode();
            if (status == 204 || status == 404) {
                return null;
            }
            if (status == 429) {
                throw new IOException("A Mojang pediu para esperar um pouco. Tente em um minuto.");
            }
            if (status != 200) {
                throw new IOException("A Mojang não respondeu (código " + status + ").");
            }
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[4096];
                for (int read = input.read(buffer); read >= 0; read = input.read(buffer)) {
                    body.write(buffer, 0, read);
                    if (body.size() > limit) {
                        throw new IOException("A resposta veio grande demais.");
                    }
                }
            }
            return body.toByteArray();
        } finally {
            connection.disconnect();
        }
    };
}
