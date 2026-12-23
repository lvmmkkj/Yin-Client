package com.yinclient.staff.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yinclient.staff.common.SkinPng;
import com.yinclient.staff.common.Wire;
import org.apache.logging.log4j.LogManager;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Skins compartilhadas entre usuários do client. Mostrar a própria e ver as dos outros são
 * escolhas separadas, e as duas começam desligadas. Tudo roda na thread do jogo.
 */
public final class SkinShare {

    /** A ligação com o servidor do client. */
    public interface Server {
        /** Um número diferente a cada nova ligação que respondeu; 0 sem ligação. */
        int session();

        void send(JsonObject packet);
    }

    /** A skin que a pessoa escolheu, pronta para enviar. */
    public static final class Own {
        final byte[] png;
        final boolean thin;
        final String id;

        public byte[] png() {
            return png;
        }

        public Own(byte[] png, boolean thin) {
            this.png = png;
            this.thin = thin;
            this.id = SkinPng.hash(png) + (thin ? "f" : "l");
        }
    }

    /** A skin de outro jogador, já conferida e guardada. */
    public static final class Remote {
        public final String hash;
        public final boolean thin;
        public final File file;
        private boolean saved;

        private Remote(String hash, boolean thin, File file) {
            this.hash = hash;
            this.thin = thin;
            this.file = file;
        }

        /** Consulta o disco só até a imagem chegar: isto roda a cada quadro. */
        private boolean ready() {
            if (!saved) {
                saved = file.isFile();
            }
            return saved;
        }
    }

    private static final long ASK_MILLIS = 60000;
    /** Quem está experimentando skins não envia uma a cada clique. */
    private static final long SETTLE_MILLIS = 3000;
    private static final int MAX_CACHE = 500;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final File settings;
    private final File cache;
    private final Server server;
    private final Consumer<String> notice;
    private final LongSupplier clock;

    private boolean sharing;
    private boolean viewing;
    private final Set<String> hidden = new HashSet<String>();
    /** A chave de cada nick; é o que prova que o registro é deste computador. */
    private final Map<String, String> keys = new LinkedHashMap<String, String>();
    /** Nicks que o servidor ainda mostra, para retirar quando o compartilhamento é desligado. */
    private final Set<String> published = new HashSet<String>();

    private int session;
    /** O último estado enviado nesta ligação, para não repetir. */
    private String sent = "";
    private String pending = "";
    private long pendingAt;
    private final Set<String> clearing = new HashSet<String>();
    private final Map<String, Long> asked = new HashMap<String, Long>();
    private final Map<String, Remote> known = new HashMap<String, Remote>();
    private final Set<String> fetching = new HashSet<String>();
    private String status = "";

    public SkinShare(File directory, Server server, Consumer<String> notice) {
        this(directory, server, notice, System::currentTimeMillis);
    }

    SkinShare(File directory, Server server, Consumer<String> notice, LongSupplier clock) {
        this.settings = new File(directory, "skins-compartilhar.json");
        this.cache = new File(directory, "skins-outros");
        this.server = server;
        this.notice = notice;
        this.clock = clock;
        load();
    }

    public boolean isSharing() {
        return sharing;
    }

    public boolean isViewing() {
        return viewing;
    }

    public void setSharing(boolean value) {
        sharing = value;
        sent = "";
        pending = "";
        clearing.clear();
        status = "";
        save();
    }

    public void setViewing(boolean value) {
        viewing = value;
        asked.clear();
        known.clear();
        fetching.clear();
        save();
    }

    /** O andamento do compartilhamento da própria skin. */
    public String status() {
        return status;
    }

    /** Trata um comando de skin digitado no chat. */
    public void command(String command, String argument) {
        String name = argument.trim();
        if ("skinver".equals(command)) {
            setViewing(!viewing);
            notice.accept(viewing ? "Você agora vê as skins compartilhadas." : "Skins compartilhadas ocultas.");
            return;
        }
        if (!Wire.validName(name)) {
            notice.accept("Uso: /" + command + " <nick>");
            return;
        }
        if ("skinocultar".equals(command)) {
            boolean hide = !hidden.remove(key(name));
            if (hide) {
                hidden.add(key(name));
            }
            asked.remove(key(name));
            known.remove(key(name));
            save();
            notice.accept(hide ? "Skin de " + name + " ocultada." : "Skin de " + name + " voltou a aparecer.");
            return;
        }
        if (server.session() == 0) {
            notice.accept("Sem ligação com o servidor do client.");
        } else if ("skindenunciar".equals(command)) {
            server.send(Wire.packet("skin_report", "user", name));
            // Quem denuncia não quer continuar vendo.
            hidden.add(key(name));
            known.remove(key(name));
            save();
        } else if ("skinliberar".equals(command)) {
            server.send(Wire.packet("skin_release", "user", name));
        } else {
            JsonObject packet = Wire.packet("skin_remove", "user", name);
            packet.addProperty("ban", "skinbanir".equals(command) ? "1" : "");
            server.send(packet);
        }
    }

    /**
     * Chamado algumas vezes por segundo; envia no máximo um pedido por vez.
     *
     * @param nick    a conta em uso
     * @param own     a skin escolhida para ela, se for uma conta offline; senão {@code null}
     * @param present nicks offline que o jogo está mostrando
     */
    public void tick(String nick, Own own, Collection<String> present) {
        int current = server.session();
        if (current == 0) {
            return;
        }
        if (current != session) {
            session = current;
            sent = "";
            clearing.clear();
            asked.clear();
            fetching.clear();
        }
        if (!publish(nick, own) && viewing && !ask(present)) {
            fetch();
        }
    }

    private boolean publish(String nick, Own own) {
        String name = key(nick);
        if (!sharing) {
            // Desligar retira todas as contas que este computador publicou.
            for (String other : published) {
                if (clearing.add(other)) {
                    clear(other);
                    return true;
                }
            }
            return false;
        }
        String state = own != null ? name + "+" + own.id : name + "-";
        if (state.equals(sent) || own == null && !published.contains(name)) {
            return false;
        }
        long now = clock.getAsLong();
        if (!state.equals(pending)) {
            pending = state;
            pendingAt = now;
        }
        if (now - pendingAt < SETTLE_MILLIS) {
            return false;
        }
        sent = state;
        if (own == null) {
            clear(nick);
            return true;
        }
        JsonObject packet = Wire.packet("skin_set", "user", nick);
        packet.addProperty("key", keyOf(name));
        packet.addProperty("thin", own.thin ? "1" : "");
        packet.addProperty("png", Base64.getEncoder().encodeToString(own.png));
        status = "Enviando a sua skin...";
        server.send(packet);
        return true;
    }

    private void clear(String nick) {
        JsonObject packet = Wire.packet("skin_clear", "user", nick);
        packet.addProperty("key", keyOf(key(nick)));
        server.send(packet);
    }

    private boolean ask(Collection<String> present) {
        long now = clock.getAsLong();
        List<String> wanted = new ArrayList<String>();
        for (String name : present) {
            String id = key(name);
            Long last = asked.get(id);
            if (Wire.validName(name) && !hidden.contains(id) && (last == null || now - last >= ASK_MILLIS)) {
                asked.put(id, now);
                wanted.add(name);
                if (wanted.size() == Wire.NAMES_PER_QUERY) {
                    break;
                }
            }
        }
        if (wanted.isEmpty()) {
            return false;
        }
        StringBuilder names = new StringBuilder();
        for (String name : wanted) {
            names.append(names.length() == 0 ? "" : ",").append(name);
        }
        server.send(Wire.packet("skin_find", "names", names.toString()));
        return true;
    }

    private void fetch() {
        for (Remote remote : known.values()) {
            if (!remote.ready() && fetching.add(remote.hash)) {
                server.send(Wire.packet("skin_get", "hash", remote.hash));
                return;
            }
        }
    }

    /** @return a skin compartilhada desse nick, pronta para usar, ou {@code null} */
    public Remote find(String name) {
        if (!viewing || name == null) {
            return null;
        }
        Remote remote = known.get(key(name));
        return remote != null && remote.ready() ? remote : null;
    }

    public void receive(JsonObject packet) {
        String type = Wire.text(packet, "t");
        String text = Wire.clean(Wire.text(packet, "text"), 200);
        String user = key(Wire.text(packet, "user"));
        if ("skins".equals(type)) {
            if (viewing) {
                listed(packet);
            }
        } else if ("skin".equals(type)) {
            store(Wire.text(packet, "hash"), Wire.text(packet, "png"));
        } else if ("skin_ok".equals(type)) {
            status = "Sua skin está visível para quem usa o client.";
            if (published.add(user)) {
                save();
            }
        } else if ("skin_cleared".equals(type)) {
            status = "Sua skin deixou de ser compartilhada.";
            sent = "";
            if (published.remove(user)) {
                save();
            }
        } else if ("skin_refused".equals(type)) {
            status = text;
            notice.accept(text);
        } else if ("skin_note".equals(type)) {
            notice.accept(text);
        }
    }

    private void listed(JsonObject packet) {
        // Quem foi perguntado e não veio na resposta deixou de compartilhar.
        for (String name : Wire.text(packet, "asked").split(",")) {
            known.remove(key(name));
        }
        JsonElement list = packet.get("list");
        if (list == null || !list.isJsonArray()) {
            return;
        }
        for (JsonElement element : (JsonArray) list) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            String name = Wire.text(entry, "user");
            String hash = Wire.text(entry, "hash");
            if (Wire.validName(name) && SkinPng.validHash(hash) && !hidden.contains(key(name))
                    && asked.containsKey(key(name))) {
                known.put(key(name), new Remote(hash, "1".equals(Wire.text(entry, "thin")),
                        new File(cache, hash + ".png")));
            }
        }
    }

    private void store(String hash, String encoded) {
        if (!SkinPng.validHash(hash) || !fetching.contains(hash)) {
            return;
        }
        try {
            byte[] data = Base64.getDecoder().decode(encoded);
            // O que chega tem de ser o que foi pedido, e uma skin de verdade.
            if (!SkinPng.hash(data).equals(hash) || SkinPng.normalize(data) == null) {
                return;
            }
            Files.createDirectories(cache.toPath());
            trim();
            Files.write(new File(cache, hash + ".png").toPath(), data);
        } catch (IOException | IllegalArgumentException e) {
            LogManager.getLogger("YinClient").warn("Skin recebida não pôde ser guardada", e);
        }
    }

    /** A cópia local não cresce sem fim: passado o limite, sai a mais antiga. */
    private void trim() {
        File[] files = cache.listFiles();
        if (files == null || files.length < MAX_CACHE) {
            return;
        }
        File oldest = files[0];
        for (File file : files) {
            if (file.lastModified() < oldest.lastModified()) {
                oldest = file;
            }
        }
        if (!oldest.delete()) {
            LogManager.getLogger("YinClient").warn("Não foi possível limpar as skins guardadas");
        }
    }

    private String keyOf(String name) {
        String key = keys.get(name);
        if (key == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            StringBuilder text = new StringBuilder();
            for (byte b : bytes) {
                text.append(String.format("%02x", b & 0xFF));
            }
            key = text.toString();
            keys.put(name, key);
            save();
        }
        return key;
    }

    private void load() {
        if (!settings.exists()) {
            return;
        }
        try {
            JsonObject saved = Wire.parse(new String(Files.readAllBytes(settings.toPath()), Wire.UTF_8));
            if (saved == null) {
                return;
            }
            sharing = "1".equals(Wire.text(saved, "mostrar"));
            viewing = "1".equals(Wire.text(saved, "ver"));
            read(saved, "ocultos", hidden);
            read(saved, "publicados", published);
            JsonElement stored = saved.get("chaves");
            if (stored != null && stored.isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : stored.getAsJsonObject().entrySet()) {
                    keys.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Opções de skin ilegíveis", e);
        }
    }

    private static void read(JsonObject saved, String field, Set<String> into) {
        JsonElement array = saved.get(field);
        if (array != null && array.isJsonArray()) {
            for (JsonElement element : (JsonArray) array) {
                into.add(element.getAsString());
            }
        }
    }

    private static JsonArray array(Set<String> values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(new JsonPrimitive(value));
        }
        return array;
    }

    private void save() {
        JsonObject saved = new JsonObject();
        saved.addProperty("mostrar", sharing ? "1" : "");
        saved.addProperty("ver", viewing ? "1" : "");
        saved.add("ocultos", array(hidden));
        saved.add("publicados", array(published));
        JsonObject stored = new JsonObject();
        for (Map.Entry<String, String> entry : keys.entrySet()) {
            stored.addProperty(entry.getKey(), entry.getValue());
        }
        saved.add("chaves", stored);
        try {
            Files.createDirectories(settings.getAbsoluteFile().getParentFile().toPath());
            Files.write(settings.toPath(), saved.toString().getBytes(Wire.UTF_8));
        } catch (IOException e) {
            LogManager.getLogger("YinClient").error("Falha ao gravar as opções de skin", e);
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
