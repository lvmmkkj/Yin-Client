package com.yinclient.staff.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Cargo tirado dos cargos que a conta vinculada tem no servidor do Discord. Configuração em
 * {@code discord.json}:
 * <pre>{"servidor": "ID", "cargos": {"ID do cargo": "MODERADOR"}}</pre>
 * O token do bot vem da variável de ambiente {@code YIN_DISCORD_BOT_TOKEN} e existe apenas
 * no servidor.
 */
final class DiscordRoles implements RoleSource {

    private static final Pattern ID = Pattern.compile("\\d{15,22}");

    private final String guild;
    private final Map<String, Role> roles;
    private final String botToken;

    private DiscordRoles(String guild, Map<String, Role> roles, String botToken) {
        this.guild = guild;
        this.roles = roles;
        this.botToken = botToken;
    }

    static boolean validId(String id) {
        return id != null && ID.matcher(id).matches();
    }

    static DiscordRoles load(File file, String botToken) throws IOException {
        if (botToken == null || botToken.isEmpty()) {
            throw new IOException("Defina YIN_DISCORD_BOT_TOKEN para usar o discord.json");
        }
        try {
            JsonObject config = new JsonParser()
                    .parse(new String(Files.readAllBytes(file.toPath()), Wire.UTF_8)).getAsJsonObject();
            String guild = config.get("servidor").getAsString();
            Map<String, Role> roles = new HashMap<String, Role>();
            for (Map.Entry<String, JsonElement> entry : config.getAsJsonObject("cargos").entrySet()) {
                Role role = Role.parse(entry.getValue().getAsString());
                if (!validId(entry.getKey()) || !role.isStaff()) {
                    throw new IOException("Cargo inválido em discord.json: " + entry.getKey());
                }
                roles.put(entry.getKey(), role);
            }
            if (!validId(guild)) {
                throw new IOException("ID de servidor inválido em discord.json");
            }
            return new DiscordRoles(guild, roles, botToken);
        } catch (RuntimeException e) {
            throw new IOException("discord.json fora do formato esperado", e);
        }
    }

    @Override
    public Role roleOf(Account account) throws IOException {
        if (!validId(account.discordId)) {
            return Role.MEMBRO;
        }
        URL url = new URL("https://discord.com/api/v10/guilds/" + guild + "/members/" + account.discordId);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Authorization", "Bot " + botToken);
        connection.setRequestProperty("User-Agent", "DiscordBot (https://discord.com, 1)");
        try {
            int status = connection.getResponseCode();
            if (status == 404) {
                // Saiu do servidor do Discord.
                return Role.MEMBRO;
            }
            if (status != 200) {
                throw new IOException("Discord respondeu " + status);
            }
            try (Reader in = new InputStreamReader(connection.getInputStream(), Wire.UTF_8)) {
                return highest(new JsonParser().parse(in).getAsJsonObject(), roles);
            } catch (RuntimeException e) {
                throw new IOException("Resposta inesperada do Discord", e);
            }
        } finally {
            connection.disconnect();
        }
    }

    /** O maior cargo de equipe entre os cargos do membro. */
    static Role highest(JsonObject member, Map<String, Role> roles) {
        Role result = Role.MEMBRO;
        for (JsonElement id : member.getAsJsonArray("roles")) {
            Role role = roles.get(id.getAsString());
            if (role != null && role.ordinal() > result.ordinal()) {
                result = role;
            }
        }
        return result;
    }
}
