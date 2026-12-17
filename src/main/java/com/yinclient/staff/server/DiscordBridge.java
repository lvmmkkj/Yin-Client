package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Wire;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Liga a aba Yin Global a um canal de texto do Discord da comunidade, nos dois sentidos.
 * <ul>
 *     <li>Minecraft → Discord: um webhook do próprio canal, com o nick e a cabeça do jogador.
 *     Sem permissão para webhooks, o bot escreve {@code **nick**: mensagem}.</li>
 *     <li>Discord → Minecraft: o canal é lido pela API a cada {@link #POLL_MILLIS}; mensagens de
 *     bots e do próprio webhook ficam de fora.</li>
 * </ul>
 * Punições valem nos dois lados para quem vinculou o nick ({@code /vincular} no jogo, depois
 * {@code !vincular <código>} no canal): silêncio e banimento no Yin viram castigo (timeout) no
 * Discord, e castigo ou banimento no Discord, lidos do registro de auditoria, viram silêncio ou
 * banimento no Yin. A equipe com nick vinculado modera pelo canal com {@code !mute}, {@code !ban}...
 * <p>
 * Variáveis: {@code YIN_DISCORD_BOT_TOKEN} e {@code YIN_DISCORD_CHAT_CANAL}. O bot precisa ver o
 * canal, ler o histórico, enviar mensagens, gerenciar webhooks, castigar membros e ver o registro
 * de auditoria; no portal do Discord, a opção Message Content Intent.
 */
final class DiscordBridge implements ChatHub.DiscordSide {

    private static final String API = "https://discord.com/api/v10";
    private static final long POLL_MILLIS = 2500;
    private static final long AUDIT_MILLIS = 20000;
    private static final long MAX_TIMEOUT = 28L * 24 * 3600 * 1000 - 60000;
    private static final String DEFAULT_GUILD = "1578744723126882364";
    private static final Pattern LINK = Pattern.compile("!vincular\\s+(\\d{6})");
    private static final int MAX_DISCORD = 1900;
    private static final Pattern USER_MENTION = Pattern.compile("<@!?(\\d{15,22})>");
    private static final Pattern ROLE_MENTION = Pattern.compile("<@&\\d{15,22}>");
    private static final Pattern CHANNEL_MENTION = Pattern.compile("<#\\d{15,22}>");
    private static final Pattern EMOJI = Pattern.compile("<a?:(\\w{1,32}):\\d{15,22}>");

    private final String token;
    private final String channel;
    private final ChatHub hub;
    private final BlockingQueue<JsonObject> outgoing = new LinkedBlockingQueue<JsonObject>(200);
    private volatile boolean running = true;
    private String botId = "";
    private String webhookId = "";
    private String webhookUrl = "";
    private String lastSeen = "";
    private String guild = DEFAULT_GUILD;
    private String lastAudit = "";
    private long nextAudit;

    private DiscordBridge(String token, String channel, ChatHub hub) {
        this.token = token;
        this.channel = channel;
        this.hub = hub;
    }

    /** Liga a ponte se as duas variáveis estiverem definidas; senão não faz nada. */
    static DiscordBridge startFromEnvironment(ChatHub hub) {
        String token = System.getenv("YIN_DISCORD_BOT_TOKEN");
        String channel = System.getenv("YIN_DISCORD_CHAT_CANAL");
        if (token == null || token.trim().isEmpty() || channel == null || channel.trim().isEmpty()) {
            return null;
        }
        if (!DiscordRoles.validId(channel.trim())) {
            System.out.println("YIN_DISCORD_CHAT_CANAL não é um ID de canal; ponte com o Discord desligada.");
            return null;
        }
        DiscordBridge bridge = new DiscordBridge(token.trim(), channel.trim(), hub);
        hub.discord(bridge);
        Thread reader = new Thread(bridge::readLoop, "Yin - Discord leitura");
        reader.setDaemon(true);
        reader.start();
        Thread writer = new Thread(bridge::writeLoop, "Yin - Discord envio");
        writer.setDaemon(true);
        writer.start();
        return bridge;
    }

    void stop() {
        running = false;
        hub.discord(null);
    }

    // ---------- Minecraft → Discord ----------

    @Override
    public void message(JsonObject message) {
        // Fila cheia (Discord fora do ar): descarta em vez de segurar o chat.
        outgoing.offer(message);
    }

    /** Punição aplicada no Yin: castigo no Discord da conta vinculada, e um aviso no canal. */
    @Override
    public void punished(String action, String user, long until, String reason, String by) {
        JsonObject task = Wire.packet("punish", "action", action);
        task.addProperty("user", user);
        task.addProperty("until", Long.toString(until));
        task.addProperty("reason", reason);
        task.addProperty("by", by);
        outgoing.offer(task);
    }

    private void applyPunishment(JsonObject task) throws IOException {
        String action = Wire.text(task, "action");
        String user = Wire.text(task, "user");
        String reason = Wire.text(task, "reason");
        String text = "mute".equals(action) ? "🔇 **" + escape(user) + "** foi silenciado no chat do Yin por "
                + ChatText.duration(Long.parseLong(Wire.text(task, "until")) - System.currentTimeMillis())
                : "ban".equals(action) ? "⛔ **" + escape(user) + "** foi banido do chat do Yin"
                : "unmute".equals(action) ? "🔊 **" + escape(user) + "** pode falar de novo no chat do Yin"
                : "✅ **" + escape(user) + "** foi desbanido do chat do Yin";
        say(text + (reason.isEmpty() ? "." : ": " + escape(reason)));
        String member = hub.discordOf(user);
        if (member == null) {
            return;
        }
        long until = "mute".equals(action) ? Long.parseLong(Wire.text(task, "until"))
                : "ban".equals(action) ? System.currentTimeMillis() + MAX_TIMEOUT : 0;
        until = Math.min(until, System.currentTimeMillis() + MAX_TIMEOUT);
        JsonObject body = new JsonObject();
        if (until > 0) {
            java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
            iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            body.addProperty("communication_disabled_until", iso.format(new java.util.Date(until)));
        } else {
            body.add("communication_disabled_until", com.google.gson.JsonNull.INSTANCE);
        }
        Response response = request("PATCH", API + "/guilds/" + guild + "/members/" + member, body.toString(), true,
                "Yin: " + Wire.text(task, "by"));
        if (response.status >= 300) {
            System.out.println("Discord: castigo de " + user + " recusado (" + response.status
                    + "); o bot precisa de Castigar membros e de cargo acima do membro.");
        }
    }

    /** Mensagem do próprio bot no canal, sem menções. */
    private void say(String text) throws IOException {
        JsonObject body = new JsonObject();
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        body.add("allowed_mentions", mentions);
        body.addProperty("content", cut(text));
        request("POST", API + "/channels/" + channel + "/messages", body.toString(), true);
    }

    private void writeLoop() {
        while (running) {
            try {
                JsonObject message = outgoing.poll(5, TimeUnit.SECONDS);
                if (message == null) {
                    continue;
                }
                if ("punish".equals(Wire.text(message, "t"))) {
                    applyPunishment(message);
                } else if ("reply".equals(Wire.text(message, "t"))) {
                    say(Wire.text(message, "text"));
                } else {
                    post(message);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                System.out.println("Discord (envio): " + e.getMessage());
                sleep(3000);
            }
        }
    }

    private void post(JsonObject message) throws IOException {
        String user = Wire.text(message, "user");
        boolean pirate = "1".equals(Wire.text(message, "off"));
        String shown = (pirate ? "~" : "") + user;
        String text = ChatText.visible(Wire.text(message, "text"));
        if (text.trim().isEmpty()) {
            return;
        }
        text = escape(text);
        JsonObject body = new JsonObject();
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        body.add("allowed_mentions", mentions);
        if (!webhookUrl.isEmpty()) {
            String role = Wire.text(message, "role");
            body.addProperty("username", shown + (role.isEmpty() || "MEMBRO".equals(role) ? "" : " · " + label(role))
                    + " (Yin)");
            body.addProperty("avatar_url", "https://mc-heads.net/avatar/" + (pirate ? "MHF_Steve" : user) + "/64");
            body.addProperty("content", cut(text));
            int status = request("POST", webhookUrl + "?wait=false", body.toString(), false).status;
            if (status == 404 || status == 401) {
                // Webhook apagado no Discord: tenta recriar na próxima mensagem.
                webhookUrl = "";
                webhookId = "";
            }
            return;
        }
        body.addProperty("content", cut("**" + escape(shown) + "**: " + text));
        request("POST", API + "/channels/" + channel + "/messages", body.toString(), true);
    }

    private String label(String role) {
        String chosen = hub.roleLabel(role);
        if (chosen != null) {
            return chosen;
        }
        switch (role) {
            case "AJUDANTE":
                return "Suporte";
            case "GERENTE":
                return "Gerente";
            case "MODERADOR":
                return "Moderador";
            case "DESENVOLVEDOR":
                return "Desenvolvedor";
            case "DONO":
                return "Administrador";
            default:
                return "Equipe";
        }
    }

    /** Sem formatação acidental do Discord. */
    private static String escape(String text) {
        return text.replaceAll("([*_`~|>\\\\])", "\\\\$1");
    }

    private static String cut(String text) {
        return text.length() > MAX_DISCORD ? text.substring(0, MAX_DISCORD) : text;
    }

    // ---------- Discord → Minecraft ----------

    private void readLoop() {
        while (running) {
            try {
                if (botId.isEmpty()) {
                    prepare();
                }
                poll();
                if (System.currentTimeMillis() >= nextAudit) {
                    nextAudit = System.currentTimeMillis() + AUDIT_MILLIS;
                    audit();
                }
                sleep(POLL_MILLIS);
            } catch (Exception e) {
                System.out.println("Discord (leitura): " + e.getMessage());
                sleep(15000);
            }
        }
    }

    /** Quem é o bot, o webhook do canal e a última mensagem, para não repetir o passado. */
    private void prepare() throws IOException {
        Response me = request("GET", API + "/users/@me", null, true);
        if (me.status != 200) {
            throw new IOException("token do bot recusado (" + me.status + ")");
        }
        botId = Wire.text(me.json().getAsJsonObject(), "id");
        Response info = request("GET", API + "/channels/" + channel, null, true);
        if (info.status == 200 && !Wire.text(info.json().getAsJsonObject(), "guild_id").isEmpty()) {
            guild = Wire.text(info.json().getAsJsonObject(), "guild_id");
        }
        findWebhook();
        lastAudit = "";
        audit();
        Response latest = request("GET", API + "/channels/" + channel + "/messages?limit=1", null, true);
        if (latest.status != 200) {
            botId = "";
            throw new IOException("sem acesso ao canal " + channel + " (" + latest.status + ")");
        }
        JsonArray list = latest.json().getAsJsonArray();
        lastSeen = list.size() == 0 ? "0" : Wire.text(list.get(0).getAsJsonObject(), "id");
        System.out.println("Ponte com o Discord ligada no canal " + channel
                + (webhookUrl.isEmpty() ? " (sem webhook: o bot escreve as mensagens)." : " (webhook)."));
    }

    private void findWebhook() {
        try {
            Response list = request("GET", API + "/channels/" + channel + "/webhooks", null, true);
            if (list.status == 200) {
                for (JsonElement element : list.json().getAsJsonArray()) {
                    JsonObject hook = element.getAsJsonObject();
                    JsonElement owner = hook.get("user");
                    boolean ours = owner != null && owner.isJsonObject()
                            && botId.equals(Wire.text(owner.getAsJsonObject(), "id"));
                    if (ours && hook.has("token") && "Yin Chat".equals(Wire.text(hook, "name"))) {
                        useWebhook(hook);
                        return;
                    }
                }
                JsonObject body = new JsonObject();
                body.addProperty("name", "Yin Chat");
                Response made = request("POST", API + "/channels/" + channel + "/webhooks", body.toString(), true);
                if (made.status == 200) {
                    useWebhook(made.json().getAsJsonObject());
                }
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("Discord: sem webhook (" + e.getMessage() + "); o bot escreve as mensagens.");
        }
    }

    private void useWebhook(JsonObject hook) {
        webhookId = Wire.text(hook, "id");
        webhookUrl = API + "/webhooks/" + webhookId + "/" + Wire.text(hook, "token");
    }

    private void poll() throws IOException {
        Response response = request("GET", API + "/channels/" + channel + "/messages?limit=50&after="
                + URLEncoder.encode(lastSeen, "UTF-8"), null, true);
        if (response.status != 200) {
            throw new IOException("Discord respondeu " + response.status);
        }
        JsonArray list = response.json().getAsJsonArray();
        // A API devolve da mais nova para a mais antiga.
        for (int i = list.size() - 1; i >= 0; i--) {
            JsonObject message = list.get(i).getAsJsonObject();
            String id = Wire.text(message, "id");
            if (newer(id, lastSeen)) {
                lastSeen = id;
            }
            relay(message);
        }
    }

    private static boolean newer(String id, String than) {
        if (id.length() != than.length()) {
            return id.length() > than.length();
        }
        return id.compareTo(than) > 0;
    }

    private void relay(JsonObject message) {
        JsonElement authorElement = message.get("author");
        if (authorElement == null || !authorElement.isJsonObject()) {
            return;
        }
        JsonObject author = authorElement.getAsJsonObject();
        String type = Wire.text(message, "type");
        boolean normal = type.isEmpty() || "0".equals(type) || "19".equals(type);
        if (!normal || message.has("webhook_id") && !message.get("webhook_id").isJsonNull()
                || author.has("bot") && author.get("bot").getAsBoolean() || botId.equals(Wire.text(author, "id"))) {
            return;
        }
        String name = name(message, author);
        String text = readable(message);
        String authorId = Wire.text(author, "id");
        if (text.startsWith("!")) {
            command(authorId, name, text);
            return;
        }
        if (!text.isEmpty()) {
            hub.fromDiscord(name, authorId, text);
        }
    }

    /** {@code !vincular <código>} e os comandos de moderação da equipe vinculada. */
    private void command(String authorId, String name, String text) {
        String answer;
        try {
            Matcher link = LINK.matcher(text.trim());
            if (link.matches()) {
                String nick = hub.confirmLink(link.group(1), authorId, name);
                answer = nick == null ? "Código inválido ou vencido. Use /vincular no chat do Yin para gerar outro."
                        : "🔗 " + escape(name) + " agora está vinculado ao nick **" + escape(nick) + "**.";
            } else {
                answer = hub.commandFromDiscord(authorId, text);
            }
        } catch (IOException | RuntimeException e) {
            answer = "Não foi possível: " + e.getMessage();
        }
        if (answer != null) {
            JsonObject reply = Wire.packet("reply", "text", answer);
            outgoing.offer(reply);
        }
    }

    /**
     * Castigos e banimentos feitos no Discord, pelo registro de auditoria. Só valem para quem tem
     * nick vinculado; os feitos pelo próprio bot (vindos do Yin) ficam de fora.
     */
    private void audit() {
        try {
            Response response = request("GET", API + "/guilds/" + guild + "/audit-logs?limit=25", null, true);
            if (response.status != 200) {
                if (lastAudit.isEmpty()) {
                    System.out.println("Discord: sem acesso ao registro de auditoria (" + response.status
                            + "); punições do Discord não chegam ao Yin.");
                    lastAudit = "-";
                }
                return;
            }
            JsonObject log = response.json().getAsJsonObject();
            JsonArray entries = log.getAsJsonArray("audit_log_entries");
            if (entries == null || entries.size() == 0) {
                if (lastAudit.isEmpty()) {
                    lastAudit = "0";
                }
                return;
            }
            String newest = Wire.text(entries.get(0).getAsJsonObject(), "id");
            if (lastAudit.isEmpty() || "-".equals(lastAudit)) {
                // Primeira leitura: o passado não é reaplicado.
                lastAudit = newest;
                return;
            }
            for (int i = entries.size() - 1; i >= 0; i--) {
                JsonObject entry = entries.get(i).getAsJsonObject();
                if (newer(Wire.text(entry, "id"), lastAudit)) {
                    auditEntry(entry, log);
                }
            }
            lastAudit = newest;
        } catch (IOException | RuntimeException e) {
            System.out.println("Discord (auditoria): " + e.getMessage());
        }
    }

    private void auditEntry(JsonObject entry, JsonObject log) throws IOException {
        if (botId.equals(Wire.text(entry, "user_id"))) {
            return;
        }
        String nick = hub.nickOfDiscord(Wire.text(entry, "target_id"));
        if (nick == null) {
            return;
        }
        String type = Wire.text(entry, "action_type");
        String reason = Wire.text(entry, "reason");
        String by = executor(log, Wire.text(entry, "user_id"));
        if ("22".equals(type)) {
            hub.moderateFromDiscord("ban", nick, 0, reason, by);
        } else if ("23".equals(type)) {
            hub.moderateFromDiscord("unban", nick, 0, reason, by);
        } else if ("24".equals(type) && entry.has("changes")) {
            for (JsonElement element : entry.getAsJsonArray("changes")) {
                JsonObject change = element.getAsJsonObject();
                if (!"communication_disabled_until".equals(Wire.text(change, "key"))) {
                    continue;
                }
                String until = Wire.text(change, "new_value");
                if (until.isEmpty()) {
                    hub.moderateFromDiscord("unmute", nick, 0, reason, by);
                } else {
                    long end = parseIso(until);
                    long length = end - System.currentTimeMillis();
                    if (length > 1000) {
                        hub.moderateFromDiscord("mute", nick, length, reason, by);
                    }
                }
            }
        }
    }

    private static String executor(JsonObject log, String id) {
        JsonElement users = log.get("users");
        if (users != null && users.isJsonArray()) {
            for (JsonElement element : users.getAsJsonArray()) {
                JsonObject user = element.getAsJsonObject();
                if (id.equals(Wire.text(user, "id"))) {
                    String global = Wire.text(user, "global_name");
                    return global.isEmpty() ? Wire.text(user, "username") : global;
                }
            }
        }
        return "moderação";
    }

    private static long parseIso(String text) {
        try {
            String plain = text.replaceAll("\\.\\d+", "").replace("+00:00", "Z");
            java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
            iso.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            return iso.parse(plain).getTime();
        } catch (java.text.ParseException e) {
            return 0;
        }
    }

    private static String name(JsonObject message, JsonObject author) {
        JsonElement member = message.get("member");
        if (member != null && member.isJsonObject() && !Wire.text(member.getAsJsonObject(), "nick").isEmpty()) {
            return Wire.text(member.getAsJsonObject(), "nick");
        }
        String global = Wire.text(author, "global_name");
        return global.isEmpty() ? Wire.text(author, "username") : global;
    }

    /** Menções, emojis e anexos viram texto que o jogo consegue mostrar. */
    private static String readable(JsonObject message) {
        String text = Wire.text(message, "content");
        JsonElement mentions = message.get("mentions");
        if (mentions != null && mentions.isJsonArray()) {
            for (JsonElement element : mentions.getAsJsonArray()) {
                JsonObject user = element.getAsJsonObject();
                String global = Wire.text(user, "global_name");
                String shown = "@" + (global.isEmpty() ? Wire.text(user, "username") : global);
                text = text.replaceAll("<@!?" + Wire.text(user, "id") + ">", Matcher.quoteReplacement(shown));
            }
        }
        text = USER_MENTION.matcher(text).replaceAll("@alguém");
        text = ROLE_MENTION.matcher(text).replaceAll("@cargo");
        text = CHANNEL_MENTION.matcher(text).replaceAll("#canal");
        text = EMOJI.matcher(text).replaceAll(":$1:");
        JsonElement files = message.get("attachments");
        if (files != null && files.isJsonArray() && files.getAsJsonArray().size() > 0) {
            text = (text + " [anexo]").trim();
        }
        JsonElement stickers = message.get("sticker_items");
        if (text.isEmpty() && stickers != null && stickers.isJsonArray() && stickers.getAsJsonArray().size() > 0) {
            text = "[figurinha]";
        }
        return text.trim();
    }

    // ---------- HTTP ----------

    private static final class Response {
        final int status;
        final String body;

        Response(int status, String body) {
            this.status = status;
            this.body = body;
        }

        JsonElement json() throws IOException {
            try {
                return new JsonParser().parse(body);
            } catch (RuntimeException e) {
                throw new IOException("resposta inesperada do Discord");
            }
        }
    }

    /** Uma chamada à API; respeita o limite de pedidos (429) esperando o tempo pedido, uma vez. */
    private Response request(String method, String address, String body, boolean auth) throws IOException {
        return request(method, address, body, auth, null);
    }

    private Response request(String method, String address, String body, boolean auth, String auditReason)
            throws IOException {
        for (int attempt = 0; ; attempt++) {
            if ("PATCH".equals(method)) {
                Response patched = patch(address, body, auditReason);
                if (patched.status == 429 && attempt == 0) {
                    sleep(2000);
                    continue;
                }
                return patched;
            }
            HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod(method);
            if (auditReason != null) {
                connection.setRequestProperty("X-Audit-Log-Reason", URLEncoder.encode(auditReason, "UTF-8"));
            }
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("User-Agent", "DiscordBot (https://github.com/lvmmkkj/Yin-Client, 1)");
            if (auth) {
                connection.setRequestProperty("Authorization", "Bot " + token);
            }
            try {
                if (body != null) {
                    byte[] bytes = body.getBytes(Wire.UTF_8);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json");
                    try (OutputStream out = connection.getOutputStream()) {
                        out.write(bytes);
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

    /**
     * PATCH pelo {@code java.net.http} (Java 11+, o da hospedagem), chamado por reflexão porque o
     * código é compilado para o Java 8, cujo {@link HttpURLConnection} não aceita esse método.
     */
    private Response patch(String address, String body, String auditReason) throws IOException {
        try {
            Class<?> clientType = Class.forName("java.net.http.HttpClient");
            Class<?> requestType = Class.forName("java.net.http.HttpRequest");
            Class<?> builderType = Class.forName("java.net.http.HttpRequest$Builder");
            Class<?> publisherType = Class.forName("java.net.http.HttpRequest$BodyPublisher");
            Class<?> publishers = Class.forName("java.net.http.HttpRequest$BodyPublishers");
            Class<?> handlerType = Class.forName("java.net.http.HttpResponse$BodyHandler");
            Class<?> handlers = Class.forName("java.net.http.HttpResponse$BodyHandlers");
            Class<?> responseType = Class.forName("java.net.http.HttpResponse");
            Object builder = requestType.getMethod("newBuilder", java.net.URI.class)
                    .invoke(null, java.net.URI.create(address));
            java.lang.reflect.Method header = builderType.getMethod("header", String.class, String.class);
            header.invoke(builder, "Authorization", "Bot " + token);
            header.invoke(builder, "Content-Type", "application/json");
            header.invoke(builder, "User-Agent", "DiscordBot (https://github.com/lvmmkkj/Yin-Client, 1)");
            if (auditReason != null) {
                header.invoke(builder, "X-Audit-Log-Reason", URLEncoder.encode(auditReason, "UTF-8"));
            }
            Object publisher = publishers.getMethod("ofString", String.class).invoke(null, body);
            builderType.getMethod("method", String.class, publisherType).invoke(builder, "PATCH", publisher);
            Object request = builderType.getMethod("build").invoke(builder);
            Object client = clientType.getMethod("newHttpClient").invoke(null);
            Object handler = handlers.getMethod("ofString").invoke(null);
            Object response = clientType.getMethod("send", requestType, handlerType).invoke(client, request, handler);
            int status = (Integer) responseType.getMethod("statusCode").invoke(response);
            return new Response(status, String.valueOf(responseType.getMethod("body").invoke(response)));
        } catch (ClassNotFoundException e) {
            throw new IOException("castigar no Discord exige Java 11 ou mais novo no servidor");
        } catch (ReflectiveOperationException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new IOException("falha ao falar com o Discord: " + cause.getMessage());
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = stream.read(buffer)) > 0 && out.size() < 4 * 1024 * 1024) {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), Wire.UTF_8);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
