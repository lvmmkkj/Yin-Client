package com.yinclient.staff.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.staff.common.Wire;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Diz se um Discord vinculado libera os cosméticos exclusivos: quem impulsiona o servidor ou tem
 * o cargo de apoiador ({@code YIN_DISCORD_APOIADOR}, opcional).
 */
final class DiscordPerks {

    private final String guild;
    private final String role;
    private final String botToken;

    private DiscordPerks(String guild, String role, String botToken) {
        this.guild = guild;
        this.role = role;
        this.botToken = botToken;
    }

    /** @return {@code null} sem o token do bot ou com um servidor inválido */
    static DiscordPerks fromEnvironment() {
        String token = env("YIN_DISCORD_BOT_TOKEN");
        String guild = env("YIN_DISCORD_SERVIDOR");
        if (guild.isEmpty()) {
            guild = DiscordBot.DEFAULT_GUILD;
        }
        return token.isEmpty() || !DiscordRoles.validId(guild) ? null
                : new DiscordPerks(guild, env("YIN_DISCORD_APOIADOR"), token);
    }

    private static String env(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value.trim();
    }

    boolean supporter(String discordId) throws IOException {
        if (!DiscordRoles.validId(discordId)) {
            return false;
        }
        URL url = new URL("https://discord.com/api/v10/guilds/" + guild + "/members/" + discordId);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        connection.setRequestProperty("User-Agent", "DiscordBot (https://discord.com, 1)");
        try {
            int status = connection.getResponseCode();
            if (status == 404) {
                return false;
            }
            if (status != 200) {
                throw new IOException("Discord respondeu " + status);
            }
            try (Reader in = new InputStreamReader(connection.getInputStream(), Wire.UTF_8)) {
                return supporter(new JsonParser().parse(in).getAsJsonObject(), role);
            } catch (RuntimeException e) {
                throw new IOException("Resposta inesperada do Discord", e);
            }
        } finally {
            connection.disconnect();
        }
    }

    static boolean supporter(JsonObject member, String role) {
        JsonElement boost = member.get("premium_since");
        if (boost != null && !boost.isJsonNull()) {
            return true;
        }
        for (JsonElement id : member.getAsJsonArray("roles")) {
            if (id.getAsString().equals(role)) {
                return true;
            }
        }
        return false;
    }
}
