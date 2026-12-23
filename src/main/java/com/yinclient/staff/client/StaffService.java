package com.yinclient.staff.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.module.impl.visual.cosmetics.CosmeticAccess;
import com.yinclient.staff.common.Channel;
import com.yinclient.staff.common.LineChannel;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.WebSocket;
import com.yinclient.staff.common.Wire;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Ligação do jogo com o servidor de equipe: recebe quem da equipe está online e, para quem
 * é da equipe, faz a entrada. A rede roda em segundo plano e o estado só muda em
 * {@link #tick}, na thread do jogo.
 *
 * <p>A senha nunca é gravada nem registrada. Em disco fica só a sessão, presa ao servidor e
 * ao nick que a criaram. Servidores fora deste computador sempre usam TLS.
 */
public final class StaffService implements SkinShare.Server {

    /** Parte que depende do jogo, separada para o resto poder ser testado sozinho. */
    public interface Game {
        String playerName();

        /** Avisa a Mojang de que este jogador está se identificando com o identificador dado. */
        void prove(String proofId) throws Exception;
    }

    public static final class Member {
        public final String name;
        public final Role role;
        public final String tag;

        private Member(String name, Role role, String tag) {
            this.name = name;
            this.role = role;
            this.tag = tag;
        }

        /** Etiqueta pronta para desenhar. */
        public String label() {
            return role.tag(tag);
        }
    }

    static Member listed(String name, Role role, String tag) {
        return new Member(name, role, tag);
    }

    private static final Logger LOGGER = LogManager.getLogger("YinClient");
    private static final int CONNECT_MILLIS = 8000;
    private static final int READ_MILLIS = 75000;
    private static final int PING_SECONDS = 25;
    private static final int RETRY_TICKS = 20 * 60;

    private final File sessionFile;
    private final Game game;
    private final Consumer<String> notice;
    private final String defaultAddress;
    private final ConcurrentLinkedQueue<Runnable> inbox = new ConcurrentLinkedQueue<Runnable>();
    private Map<String, Member> members = Collections.emptyMap();
    /** Usuários do client que aceitaram aparecer, em minúsculas. */
    private final Set<String> users = new HashSet<String>();
    /** Verdadeiro para este jogador aparecer para os outros. */
    private boolean listed;
    /** Verdadeiro com o chat global ligado: exige provar a conta mesmo sem aparecer. */
    private boolean chat;
    private Consumer<JsonObject> chatPackets = packet -> {
    };

    private volatile Link link;
    /** A ligação que já respondeu, e quantas foram até agora. */
    private Link answered;
    private int sessions;
    private Consumer<JsonObject> skinPackets = packet -> {
    };
    private String address = "";
    private String account = "";
    private String token = "";
    private Member self;
    /** Conta e cargo já avisados no chat nesta sessão do jogo. */
    private String announced = "";
    private int retryIn;

    /**
     * @param defaultAddress servidor oficial embutido no client; vazio para nenhum
     * @param notice         avisos para o jogador
     */
    public StaffService(File directory, String defaultAddress, Game game, Consumer<String> notice) {
        this(directory, defaultAddress, game, notice, false);
    }

    /** @param listed verdadeiro para anunciar este jogador aos outros usuários do client */
    public StaffService(File directory, String defaultAddress, Game game, Consumer<String> notice,
                        boolean listed) {
        this.listed = listed;
        this.sessionFile = new File(directory, "equipe.json");
        this.defaultAddress = defaultAddress.trim();
        this.game = game;
        this.notice = notice;
        load();
        connect(null);
    }

    /** Quem recebe os pacotes de skin; chamado na thread do jogo. */
    public void onSkinPackets(Consumer<JsonObject> listener) {
        skinPackets = listener;
    }

    /** Quem recebe os pacotes do chat global; chamado na thread do jogo. */
    public void onChatPackets(Consumer<JsonObject> listener) {
        chatPackets = listener;
    }

    /** Liga ou desliga o chat global; ligar exige uma nova comprovação de identidade. */
    public void setChat(boolean value) {
        if (chat == value) {
            return;
        }
        chat = value;
        if (value) {
            connect(null);
        } else {
            send(Wire.packet("chat_leave"));
        }
    }

    public boolean isChatOn() {
        return chat;
    }

    /** Membros da equipe online agora. */
    public java.util.Collection<Member> onlineStaff() {
        return members.values();
    }

    @Override
    public int session() {
        return link != null && link == answered ? sessions : 0;
    }

    /** Verdadeiro quando a senha vai para o servidor que veio no client. */
    public boolean isOfficialServer() {
        return !defaultAddress.isEmpty() && getAddress().equals(defaultAddress);
    }

    public String getAddress() {
        return address.isEmpty() ? defaultAddress : address;
    }

    /** O próprio jogador, quando autenticado como equipe; senão {@code null}. */
    public Member getSelf() {
        return self;
    }

    /** Membro da equipe online com esse nick, ou {@code null}. */
    public Member find(String name) {
        return members.get(name.toLowerCase(Locale.ROOT));
    }

    /** Verdadeiro se o servidor confirmou que esse nick é de um usuário do client. */
    public boolean isUser(String name) {
        return users.contains(name.toLowerCase(Locale.ROOT));
    }

    public void setListed(boolean value) {
        if (listed == value) {
            return;
        }
        listed = value;
        if (value) {
            // Aparecer exige uma nova comprovação de identidade.
            connect(null);
        } else {
            send(Wire.packet("leave"));
        }
    }

    /** Chamado quando o jogador troca de conta dentro do jogo. */
    public void accountChanged() {
        connect(null);
    }

    /** @param server o endereço, ou {@code oficial} para voltar ao que veio no client */
    public void useServer(String server) {
        boolean official = "oficial".equalsIgnoreCase(server.trim());
        if (!official) {
            HostPort.parse(server);
        }
        address = official ? "" : server.trim();
        token = "";
        save();
        connect(null);
        notice.accept(official ? "Voltou ao servidor oficial." : "Servidor de equipe: " + address);
    }

    public void login(String password) {
        if (getAddress().isEmpty()) {
            notice.accept("Nenhum servidor de equipe configurado. Use /servidorstaff <endereço>.");
        } else if (password.isEmpty()) {
            notice.accept("Informe a senha de equipe.");
        } else {
            token = "";
            announced = "";
            account = game.playerName();
            connect(password);
            notice.accept("Verificando acesso de equipe...");
        }
    }

    public void logout() {
        send(Wire.packet("logout"));
        announced = "";
        token = "";
        self = null;
        save();
        notice.accept("Você saiu da equipe neste computador.");
    }

    public void setTag(String text) {
        if (self == null) {
            notice.accept("Etiquetas personalizadas são só da equipe. Use /loginstaff.");
        } else {
            send(Wire.packet("tag", "text", Wire.clean(text, Wire.TAG_LENGTH)));
        }
    }

    public void tick() {
        Runnable task;
        while ((task = inbox.poll()) != null) {
            task.run();
        }
        if (retryIn > 0 && --retryIn == 0) {
            connect(null);
        }
    }

    public void shutdown() {
        drop();
    }

    @Override
    public void send(JsonObject packet) {
        Link current = link;
        if (current != null) {
            current.outgoing.add(packet.toString());
        }
    }

    private void connect(String password) {
        drop();
        String server = getAddress();
        if (server.isEmpty()) {
            return;
        }
        String player = game.playerName();
        boolean resume = password == null && !token.isEmpty() && account.equalsIgnoreCase(player);
        Link next = new Link(server, player, password, resume ? token : null, listed, chat);
        next.outgoing.add(Wire.packet("watch").toString());
        next.outgoing.add(Wire.packet("users").toString());
        if (password != null || resume || listed || chat) {
            next.outgoing.add(Wire.packet("hello", "user", player).toString());
        }
        link = next;
        next.start();
    }

    private void drop() {
        Link current = link;
        link = null;
        retryIn = 0;
        self = null;
        CosmeticAccess.supporter(false);
        members = Collections.emptyMap();
        users.clear();
        if (current != null) {
            current.close();
        }
    }

    private void receive(Link source, JsonObject packet) {
        if (source != link) {
            return;
        }
        String type = Wire.text(packet, "t");
        String text = Wire.clean(Wire.text(packet, "text"), 200);
        if (source != answered) {
            answered = source;
            sessions++;
        }
        if ("perks".equals(type)) {
            CosmeticAccess.supporter(true);
        } else if (type.startsWith("skin")) {
            skinPackets.accept(packet);
        } else if (type.startsWith("chat_")) {
            chatPackets.accept(packet);
        } else if ("staff".equals(type)) {
            members(packet);
        } else if ("users".equals(type)) {
            users(packet);
        } else if ("user_add".equals(type) || "user_remove".equals(type)) {
            String name = Wire.text(packet, "user");
            if (Wire.validName(name)) {
                if ("user_add".equals(type)) {
                    users.add(name.toLowerCase(Locale.ROOT));
                } else {
                    users.remove(name.toLowerCase(Locale.ROOT));
                }
            }
        } else if ("unlisted".equals(type)) {
            LOGGER.info("O servidor do client não confirmou a conta; o ícone não aparece para os outros.");
            chatPackets.accept(packet);
        } else if ("auth_ok".equals(type)) {
            self = member(packet);
            account = Wire.text(packet, "user");
            token = Wire.text(packet, "token");
            save();
            announceStaff("Equipe ativada: ");
        } else if ("staff_auto".equals(type)) {
            self = member(packet);
            announceStaff("Equipe ativada pela conta original: ");
        } else if ("role".equals(type)) {
            self = member(packet);
            if (self != null) {
                notice.accept("Sua etiqueta agora é " + self.label());
            }
        } else if ("expired".equals(type)) {
            announced = "";
            token = "";
            self = null;
            save();
            notice.accept(text);
        } else if ("error".equals(type)) {
            self = null;
            notice.accept(text);
        }
    }

    /** Reconectar (troca de servidor, queda) não repete o aviso: só quando a conta ou o cargo muda. */
    private void announceStaff(String text) {
        String key = self == null ? announced : self.name.toLowerCase(Locale.ROOT) + ":" + self.role;
        if (!key.equals(announced)) {
            announced = key;
            notice.accept(text + self.label());
        }
    }

    private static Member member(JsonObject packet) {
        String name = Wire.text(packet, "user");
        Role role = Role.parse(Wire.text(packet, "role"));
        return Wire.validName(name) && role.isStaff()
                ? new Member(name, role, Wire.clean(Wire.text(packet, "tag"), Wire.TAG_LENGTH)) : null;
    }

    private void members(JsonObject packet) {
        Map<String, Member> next = new HashMap<String, Member>();
        JsonElement array = packet.get("list");
        if (array != null && array.isJsonArray()) {
            for (JsonElement element : (JsonArray) array) {
                if (element.isJsonObject()) {
                    Member member = member(element.getAsJsonObject());
                    if (member != null) {
                        next.put(member.name.toLowerCase(Locale.ROOT), member);
                    }
                }
            }
        }
        members = next;
    }

    private void users(JsonObject packet) {
        users.clear();
        JsonElement array = packet.get("list");
        if (array != null && array.isJsonArray()) {
            for (JsonElement element : (JsonArray) array) {
                if (element.isJsonPrimitive() && Wire.validName(element.getAsString())) {
                    users.add(element.getAsString().toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    private void lost(Link source, String problem) {
        if (source != link) {
            return;
        }
        boolean tried = source.password != null;
        drop();
        if (tried) {
            notice.accept(problem);
        }
        retryIn = RETRY_TICKS;
    }

    private void load() {
        if (!sessionFile.exists()) {
            return;
        }
        try {
            JsonObject saved = Wire.parse(new String(Files.readAllBytes(sessionFile.toPath()), Wire.UTF_8));
            if (saved != null) {
                address = Wire.text(saved, "servidor");
                account = Wire.text(saved, "nick");
                // A sessão só vale para o servidor que a criou.
                token = Wire.text(saved, "sessaoDe").equals(getAddress()) ? Wire.text(saved, "sessao") : "";
            }
        } catch (IOException e) {
            LOGGER.warn("Sessão de equipe ilegível", e);
        }
    }

    private void save() {
        JsonObject saved = new JsonObject();
        saved.addProperty("servidor", address);
        saved.addProperty("nick", account);
        saved.addProperty("sessao", token);
        saved.addProperty("sessaoDe", getAddress());
        try {
            Files.createDirectories(sessionFile.getAbsoluteFile().getParentFile().toPath());
            Files.write(sessionFile.toPath(), saved.toString().getBytes(Wire.UTF_8));
        } catch (IOException e) {
            LOGGER.error("Falha ao gravar a sessão de equipe", e);
        }
    }

    /** Uma conexão, com uma thread de leitura e outra de escrita. */
    private final class Link {

        private final String target;
        private final String player;
        private final String password;
        private final String session;
        private final boolean announce;
        private final boolean chatting;
        private final BlockingQueue<String> outgoing = new LinkedBlockingQueue<String>();
        private volatile Socket socket;
        private volatile boolean closed;

        private Link(String target, String player, String password, String session, boolean announce,
                     boolean chatting) {
            this.chatting = chatting;
            this.target = target;
            this.player = player;
            this.password = password;
            this.session = session;
            this.announce = announce;
        }

        private void start() {
            Thread reader = new Thread(this::run, "Yin Client - equipe");
            reader.setDaemon(true);
            reader.start();
        }

        private void close() {
            closed = true;
            Socket current = socket;
            if (current != null) {
                try {
                    current.close();
                } catch (IOException e) {
                    LOGGER.debug("Conexão de equipe já encerrada", e);
                }
            }
        }

        private void run() {
            String problem = "O servidor de equipe encerrou a conexão.";
            Thread writer = null;
            try {
                HostPort server = HostPort.parse(target);
                Socket opened = open(server);
                if (closed) {
                    return;
                }
                Channel channel = server.web ? WebSocket.connect(opened,
                        server.port == 443 ? server.host : server.host + ":" + server.port)
                        : new LineChannel(opened);
                writer = new Thread(() -> write(channel), "Yin Client - equipe envio");
                writer.setDaemon(true);
                writer.start();
                String line;
                while ((line = channel.read(Wire.SERVER_LINE)) != null) {
                    final JsonObject packet = Wire.parse(line);
                    if (packet == null) {
                        continue;
                    }
                    if ("challenge".equals(Wire.text(packet, "t"))) {
                        answer(Wire.text(packet, "nonce"));
                    } else {
                        inbox.add(() -> receive(this, packet));
                    }
                }
            } catch (IllegalArgumentException e) {
                problem = e.getMessage();
            } catch (IOException e) {
                problem = "Sem conexão com o servidor de equipe (" + e.getClass().getSimpleName() + ").";
            } finally {
                if (writer != null) {
                    writer.interrupt();
                }
                Socket current = socket;
                if (current != null) {
                    try {
                        current.close();
                    } catch (IOException e) {
                        LOGGER.debug("Conexão de equipe já encerrada", e);
                    }
                }
                final String message = problem;
                inbox.add(() -> lost(this, message));
            }
        }

        private void answer(String serverNonce) {
            if (!Wire.validNonce(serverNonce) || password == null && session == null && !announce && !chatting) {
                return;
            }
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            StringBuilder clientNonce = new StringBuilder();
            for (byte b : bytes) {
                clientNonce.append(String.format("%02x", b & 0xFF));
            }
            try {
                game.prove(Wire.proofId(serverNonce, clientNonce.toString()));
            } catch (Exception e) {
                // Sem conta original a Mojang recusa; o servidor decide se aceita mesmo assim.
                LOGGER.warn("Não foi possível confirmar a conta na Mojang: " + e.getClass().getSimpleName());
            }
            JsonObject reply = password != null ? Wire.packet("login", "pass", password)
                    : session != null ? Wire.packet("resume", "token", session) : Wire.packet("join");
            if (chatting) {
                // Sem prova da Mojang, o servidor ainda aceita o nick no chat global, marcado como pirata.
                reply.addProperty("chat", "1");
            }
            if (announce) {
                reply.addProperty("listed", "1");
            }
            reply.addProperty("user", player);
            reply.addProperty("nonce", clientNonce.toString());
            outgoing.add(reply.toString());
        }

        /** Guarda o {@link #socket} já na criação, para {@link #close} poder interromper. */
        private Socket open(HostPort server) throws IOException {
            InetAddress resolved = InetAddress.getByName(server.host);
            Socket plain = new Socket();
            socket = plain;
            plain.connect(new InetSocketAddress(resolved, server.port), CONNECT_MILLIS);
            plain.setSoTimeout(READ_MILLIS);
            if (resolved.isLoopbackAddress()) {
                return plain;
            }
            SSLSocket secured = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                    .createSocket(plain, server.host, server.port, true);
            SSLParameters parameters = secured.getSSLParameters();
            // Confere se o certificado pertence mesmo ao endereço configurado.
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            secured.setSSLParameters(parameters);
            socket = secured;
            secured.startHandshake();
            return secured;
        }

        private void write(Channel channel) {
            try {
                while (!closed) {
                    String line = outgoing.poll(PING_SECONDS, TimeUnit.SECONDS);
                    channel.write(line == null ? Wire.packet("ping").toString() : line);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                close();
            }
        }
    }
}
