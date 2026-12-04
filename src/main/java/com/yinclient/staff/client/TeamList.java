package com.yinclient.staff.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A equipe publicada pelo dono do client no próprio repositório. As etiquetas aparecem
 * sozinhas para quem está na lista, identificado pelo UUID da conta original, que é o
 * servidor de jogo quem confirma. Só quem pode alterar o repositório muda a lista.
 */
public final class TeamList {

    private static final Logger LOGGER = LogManager.getLogger("YinClient");
    private static final Pattern ID = Pattern.compile(
            "[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}");
    private static final int LIMIT = 64 * 1024;
    private static final long REFRESH_MILLIS = 15 * 60 * 1000;

    private final String address;
    private volatile Map<UUID, StaffService.Member> members = Collections.emptyMap();
    private volatile Set<String> blocked = Collections.emptySet();
    private long nextAt;
    private volatile boolean loading;

    /** @param address endereço https da lista; vazio desliga o recurso */
    public TeamList(String address) {
        this.address = address.trim().startsWith("https://") ? address.trim() : "";
    }

    /** Membro com essa conta, ou {@code null}. Contas sem autenticação nunca são reconhecidas. */
    public StaffService.Member find(UUID id) {
        return id == null || id.version() != 4 ? null : members.get(id);
    }

    /** Verdadeiro para quem perdeu o acesso aos cosméticos, pelo nick ou pela conta. */
    public boolean isBlocked(String name, UUID id) {
        Set<String> current = blocked;
        return !current.isEmpty() && (name != null && current.contains(name.toLowerCase(Locale.ROOT))
                || id != null && current.contains(id.toString()));
    }

    /** Os nicks em minúsculas e os UUIDs da seção "bloqueados" da lista. */
    public static Set<String> parseBlocked(String text) {
        Set<String> result = new HashSet<String>();
        JsonElement root = new JsonParser().parse(text);
        JsonElement list = root.isJsonObject() ? root.getAsJsonObject().get("bloqueados") : null;
        if (list == null || !list.isJsonArray()) {
            return result;
        }
        for (JsonElement element : list.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String name = Wire.text(entry, "nick");
            if (Wire.validName(name)) {
                result.add(name.toLowerCase(Locale.ROOT));
            }
            UUID id = uuid(Wire.text(entry, "uuid").trim());
            if (id != null) {
                result.add(id.toString());
            }
        }
        return result;
    }

    private static UUID uuid(String text) {
        if (!ID.matcher(text).matches()) {
            return null;
        }
        String hex = text.replace("-", "");
        return new UUID(Long.parseUnsignedLong(hex.substring(0, 16), 16),
                Long.parseUnsignedLong(hex.substring(16), 16));
    }

    /** Chamado todo tick; baixa a lista de tempos em tempos, fora da thread do jogo. */
    public void tick() {
        long now = System.currentTimeMillis();
        if (address.isEmpty() || loading || now < nextAt) {
            return;
        }
        nextAt = now + REFRESH_MILLIS;
        loading = true;
        Thread thread = new Thread(() -> {
            try {
                String text = download(address);
                members = parse(text);
                blocked = parseBlocked(text);
            } catch (IOException | RuntimeException e) {
                // Sem rede, vale a última lista recebida.
                LOGGER.info("Lista da equipe indisponível: " + e.getClass().getSimpleName());
            } finally {
                loading = false;
            }
        }, "Yin Client - equipe");
        thread.setDaemon(true);
        thread.start();
    }

    public static Map<UUID, StaffService.Member> parse(String text) {
        Map<UUID, StaffService.Member> result = new HashMap<UUID, StaffService.Member>();
        JsonElement root = new JsonParser().parse(text);
        JsonElement list = root.isJsonObject() ? root.getAsJsonObject().get("equipe") : null;
        if (list == null || !list.isJsonArray()) {
            return result;
        }
        for (JsonElement element : list.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            UUID id = uuid(Wire.text(entry, "uuid").trim());
            Role role = Role.parse(Wire.text(entry, "cargo"));
            String name = Wire.text(entry, "nick");
            if (id != null && role.isStaff() && Wire.validName(name)) {
                result.put(id, StaffService.listed(name, role, Wire.clean(Wire.text(entry, "tag"), Wire.TAG_LENGTH)));
            }
        }
        return result;
    }

    private static String download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent", "YinClient");
        try {
            if (connection.getResponseCode() != 200) {
                throw new IOException("resposta " + connection.getResponseCode());
            }
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                byte[] buffer = new byte[4096];
                for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                    text.write(buffer, 0, read);
                    if (text.size() > LIMIT) {
                        throw new IOException("lista grande demais");
                    }
                }
            }
            return new String(text.toByteArray(), Wire.UTF_8);
        } finally {
            connection.disconnect();
        }
    }
}
