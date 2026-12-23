package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yinclient.staff.common.Channel;
import com.yinclient.staff.common.LineChannel;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.SkinPng;
import com.yinclient.staff.common.WebSocket;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.net.ServerSocketFactory;

/**
 * Servidor do client. Contas, cargos e verificações da equipe existem apenas aqui; o client
 * recebe quem da equipe está conectado e quais usuários aceitaram aparecer no Tab, sempre
 * depois de comprovarem quem são.
 */
public final class StaffServer {

    private static final int MAX_CONNECTIONS = 1000;
    private static final int MAX_PER_ADDRESS = 8;
    private static final int IDLE_MILLIS = 90000;
    private static final int HANDSHAKE_MILLIS = 10000;
    private static final int MIN_PASSWORD = 12;
    private static final long TOKEN_MILLIS = 30L * 24 * 60 * 60 * 1000;
    private static final long RECHECK_MILLIS = 10L * 60 * 1000;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final AccountStore store;
    private final IdentityCheck identity;
    private final RoleSource roles;
    /** Cosméticos exclusivos; {@code null} sem o bot do Discord. */
    volatile DiscordPerks perks;
    private final SkinRegistry skins;
    private final NickCheck nicks;
    /** Nicks da YIN_EQUIPE, em minúsculas: o cargo deles só muda pela variável. */
    private final java.util.Set<String> fixed = new java.util.HashSet<String>();
    /** Respostas da Mojang sobre nicks, por uma hora, para não esbarrar no limite dela. */
    private final Map<String, long[]> originals = new HashMap<String, long[]>();
    private final ChatHub chat;
    private final Throttle skinsByAddress = new Throttle(10, 600000);
    private final Throttle skinsUnknown = new Throttle(200, 600000);
    private final Throttle reportsByAddress = new Throttle(10, 600000);
    private final Throttle reportsUnknown = new Throttle(100, 600000);
    private final List<Connection> connections = new CopyOnWriteArrayList<Connection>();
    private Throttle attemptsByAddress = new Throttle(8, 60000);
    private final Throttle attemptsByAccount = new Throttle(6, 600000);
    private Throttle joinsByAddress = new Throttle(12, 60000);
    /** Limites do conjunto, para quando a hospedagem não informa o endereço de cada um. */
    private final Throttle attemptsUnknown = new Throttle(60, 60000);
    private final Throttle joinsUnknown = new Throttle(300, 60000);
    /** Cabeçalho com o endereço de quem se conectou; {@code null} no modo de conexão direta. */
    private String addressHeader;
    private volatile boolean described;
    /** Usuários anunciados, com quantas conexões cada um tem. Também serve de trava. */
    private final Map<String, Integer> users = new HashMap<String, Integer>();
    /** Maior número de jogadores ao mesmo tempo; protegido por {@code users}. */
    private int record;
    /** Protege contas e arquivos. Consultas à internet ficam fora dela. */
    private final Object lock = new Object();
    private ServerSocket server;
    /** Conexões por endereço; os testes, todos do mesmo computador, usam mais. */
    int perAddress = MAX_PER_ADDRESS;

    /** Para os testes, em que todos os clients saem do mesmo endereço. */
    void relaxLimitsForTests() {
        perAddress = 100;
        attemptsByAddress = new Throttle(1000, 60000);
        joinsByAddress = new Throttle(1000, 60000);
    }

    StaffServer(File directory, IdentityCheck identity, RoleSource roles) throws IOException {
        this(directory, identity, roles, NickCheck.NONE);
    }

    StaffServer(File directory, IdentityCheck identity, RoleSource roles, NickCheck nicks) throws IOException {
        this.skins = new SkinRegistry(directory, nicks);
        this.nicks = nicks;
        this.store = new AccountStore(directory);
        this.identity = identity;
        this.roles = roles;
        this.chat = new ChatHub(directory, connections, user -> {
            synchronized (lock) {
                Account account = store.find(user);
                return account == null ? Role.MEMBRO : account.role;
            }
        });
    }

    ChatHub chat() {
        return chat;
    }

    /**
     * Passa a atender por WebSocket, atrás do intermediário de uma hospedagem de sites. Chamar
     * antes de {@link #start}.
     *
     * @param header cabeçalho em que o intermediário informa o endereço de quem se conectou
     */
    void useWeb(String header) {
        addressHeader = header.toLowerCase(Locale.ROOT);
    }

    /** @return a porta em uso. */
    int start(ServerSocketFactory factory, InetAddress address, int port) throws IOException {
        server = factory.createServerSocket(port, 50, address);
        daemon("equipe-aceita", this::accept);
        daemon("equipe-revisao", this::recheckLoop);
        return server.getLocalPort();
    }

    void stop() throws IOException {
        server.close();
        for (Connection connection : connections) {
            connection.close();
        }
    }

    // ---------- Console: o único lugar que cria membros e define cargos ----------

    /** @return a senha sorteada, mostrada uma única vez; só o resumo dela é gravado. */
    String add(String name, Role role, String discordId) throws IOException {
        if (!Wire.validName(name)) {
            throw new IllegalArgumentException("Nick inválido");
        }
        if (!discordId.isEmpty() && !DiscordRoles.validId(discordId)) {
            throw new IllegalArgumentException("O ID do Discord tem de 15 a 22 dígitos");
        }
        synchronized (lock) {
            if (store.find(name) != null) {
                throw new IllegalArgumentException(name + " já faz parte da equipe");
            }
            Account account = new Account(name, role, discordId);
            String password = newPassword(account);
            store.add(account);
            store.audit("console: adicionado " + name + " como " + role);
            return password;
        }
    }

    /**
     * Deixa a equipe exatamente como a lista descreve, para hospedagens sem console. Cada membro
     * é {@code nick:cargo:senha} ou {@code nick:cargo:senha:idDoDiscord}, separados por ponto e
     * vírgula. Quem não mudou de senha continua com a mesma sessão e etiqueta.
     *
     * @return quantos membros ficaram na equipe
     * @throws IllegalArgumentException sem nada alterado, se algum item estiver errado
     */
    int syncTeam(String spec) throws IOException {
        Map<String, String[]> wanted = new LinkedHashMap<String, String[]>();
        for (String entry : spec.split(";")) {
            if (entry.trim().isEmpty()) {
                continue;
            }
            String[] parts = entry.trim().split(":", -1);
            for (int i = 0; i < parts.length; i++) {
                parts[i] = parts[i].trim();
            }
            if (parts.length < 3 || parts.length > 4 || !Wire.validName(parts[0])) {
                // O item não é repetido na mensagem: ele contém a senha.
                throw new IllegalArgumentException("YIN_EQUIPE: use nick:cargo:senha, separados por ;");
            }
            String name = parts[0];
            if (!Role.parse(parts[1]).isStaff()) {
                throw new IllegalArgumentException("YIN_EQUIPE: cargo desconhecido para " + name);
            }
            if (parts[2].length() < MIN_PASSWORD || parts[2].length() > 128) {
                throw new IllegalArgumentException("YIN_EQUIPE: a senha de " + name + " precisa ter de "
                        + MIN_PASSWORD + " a 128 caracteres");
            }
            if (parts.length == 4 && !DiscordRoles.validId(parts[3])) {
                throw new IllegalArgumentException("YIN_EQUIPE: ID do Discord inválido para " + name);
            }
            wanted.put(name.toLowerCase(Locale.ROOT), parts);
        }
        if (wanted.isEmpty()) {
            throw new IllegalArgumentException("YIN_EQUIPE está vazia");
        }
        synchronized (lock) {
            for (Account account : new ArrayList<Account>(store.all())) {
                if (!wanted.containsKey(account.name.toLowerCase(Locale.ROOT)) && !account.promoted) {
                    store.remove(account.name);
                    store.audit("variável: removido " + account.name);
                }
            }
            for (String[] parts : wanted.values()) {
                Account account = store.find(parts[0]);
                boolean created = account == null;
                if (created) {
                    account = new Account(parts[0], Role.MEMBRO, "");
                }
                account.role = Role.parse(parts[1]);
                account.promoted = false;
                account.discordId = parts.length == 4 ? parts[3] : "";
                if (created || !Secrets.verifyPassword(parts[2], account.password)) {
                    account.password = Secrets.hashPassword(parts[2]);
                    account.tokenDigest = "";
                }
                if (created) {
                    store.add(account);
                    store.audit("variável: adicionado " + account.name + " como " + account.role);
                }
            }
            store.save();
            fixed.clear();
            fixed.addAll(wanted.keySet());
        }
        return wanted.size();
    }

    String resetPassword(String name) throws IOException {
        synchronized (lock) {
            Account account = require(name);
            String password = newPassword(account);
            account.tokenDigest = "";
            store.save();
            store.audit("console: nova senha para " + account.name);
            drop(account.name, "Sua senha de equipe foi trocada.");
            return password;
        }
    }

    void setRole(String name, Role role) throws IOException {
        synchronized (lock) {
            Account account = require(name);
            account.role = role;
            store.save();
            store.audit("console: " + account.name + " agora é " + role);
            Connection online = online(account.name);
            if (online != null && roles == RoleSource.CONSOLE) {
                online.assume(role, account.tag);
            }
        }
        broadcastStaff();
    }

    void linkDiscord(String name, String discordId) throws IOException {
        if (!DiscordRoles.validId(discordId)) {
            throw new IllegalArgumentException("O ID do Discord tem de 15 a 22 dígitos");
        }
        synchronized (lock) {
            Account account = require(name);
            account.discordId = discordId;
            store.save();
            store.audit("console: Discord vinculado a " + account.name);
        }
    }

    void remove(String name) throws IOException {
        synchronized (lock) {
            Account account = require(name);
            store.remove(account.name);
            store.audit("console: removido " + account.name);
            drop(account.name, "Você não faz mais parte da equipe.");
        }
    }

    String describe() {
        synchronized (lock) {
            StringBuilder result = new StringBuilder();
            for (Account account : store.all()) {
                result.append(account.name).append(" - ").append(account.role)
                        .append(account.discordId.isEmpty() ? "" : " - Discord " + account.discordId)
                        .append(online(account.name) != null ? " - online" : "").append('\n');
            }
            return result.length() == 0 ? "Equipe vazia." : result.toString().trim();
        }
    }

    // ---------- Console: moderação do chat global (age como dono) ----------

    String chatModerate(String action, String target, String time, String reason, String channel) throws IOException {
        return chat.moderate(Role.DONO, "console", null, action, target, time, reason, channel);
    }

    String chatPenalties() {
        return chat.describe();
    }

    String chatLog() {
        List<String> lines = chat.recentLog();
        return lines.isEmpty() ? "Registro vazio." : String.join("\n", lines.subList(Math.max(0, lines.size() - 30), lines.size()));
    }

    /** Cargo em vigor: o dado pelo Dono no jogo, ou o da origem configurada (console ou Discord). */
    private Role effectiveRole(Account account) throws IOException {
        return account.promoted ? account.role : roles.roleOf(account);
    }

    /** @throws IOException se a Mojang não respondeu */
    private boolean isOriginal(String name) throws IOException {
        String key = name.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        synchronized (originals) {
            long[] cached = originals.get(key);
            if (cached != null && now - cached[1] < 3600000L) {
                return cached[0] == 1;
            }
            if (originals.size() > 20000) {
                originals.clear();
            }
        }
        boolean original = nicks.isOriginal(name);
        synchronized (originals) {
            originals.put(key, new long[]{original ? 1 : 0, now});
        }
        return original;
    }

    /** Resumo do endereço, para punir contas piratas sem gravar o IP. */
    private static String digestAddress(String address) {
        if (address == null || address.isEmpty()) {
            return "";
        }
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(("yin-chat|" + address).getBytes(Wire.UTF_8));
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < 12; i++) {
                result.append(String.format("%02x", hash[i] & 0xFF));
            }
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Account require(String name) {
        Account account = store.find(name);
        if (account == null) {
            throw new IllegalArgumentException("Não está na equipe: " + name);
        }
        return account;
    }

    private static String newPassword(Account account) {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            password.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        account.password = Secrets.hashPassword(password.toString());
        return password.toString();
    }

    // ---------- Rede ----------

    private static void daemon(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void accept() {
        while (!server.isClosed()) {
            try {
                Socket socket = server.accept();
                String address = socket.getInetAddress().getHostAddress();
                // Atrás de um intermediário, o endereço real só aparece no cabeçalho, lido depois.
                if (connections.size() >= MAX_CONNECTIONS
                        || addressHeader == null && connectionsFrom(address) >= perAddress) {
                    socket.close();
                    continue;
                }
                Connection connection = new Connection(socket, address);
                connections.add(connection);
                connection.start();
            } catch (IOException e) {
                if (!server.isClosed()) {
                    System.err.println("Falha ao aceitar conexão: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Clients do Yin abertos agora (cada um assina a lista de usuários ao conectar, com conta
     * original ou offline) e o maior número visto desde que o servidor ligou.
     */
    private String statusJson() {
        int online;
        synchronized (users) {
            online = openClients();
            record = Math.max(record, online);
        }
        return "{\"online\":" + online + ",\"recorde\":" + record + "}";
    }

    private int openClients() {
        int count = 0;
        for (Connection connection : connections) {
            if (connection.watchingUsers && !connection.closed) {
                count++;
            }
        }
        return count;
    }

    private int connectionsFrom(String address) {
        int count = 0;
        for (Connection connection : connections) {
            count += connection.address.equals(address) ? 1 : 0;
        }
        return count;
    }

    /** O último item da lista é o que o intermediário acrescentou; os anteriores vêm de quem pede. */
    private String forwarded(Map<String, String> headers) {
        String value = headers.get(addressHeader);
        String address = value == null ? "" : value.substring(value.lastIndexOf(',') + 1).trim();
        if (!described) {
            described = true;
            // Sem os valores: serve para conferir, no registro da hospedagem, o que ela informa.
            System.out.println("Primeira conexão. Endereço informado: " + (address.isEmpty() ? "não" : "sim")
                    + ". Cabeçalhos recebidos: " + new ArrayList<String>(headers.keySet()).subList(1, headers.size()));
        }
        return address.length() > 64 ? "" : address;
    }

    /** Quem perde o cargo no Discord perde a etiqueta sem precisar reconectar. */
    private void recheckLoop() {
        while (!server.isClosed()) {
            try {
                Thread.sleep(RECHECK_MILLIS);
                recheck();
            } catch (InterruptedException e) {
                return;
            } catch (IOException | RuntimeException e) {
                // Uma falha inesperada não pode matar a revisão: quem perdeu o cargo ficaria com ele.
                System.err.println("Falha ao revisar cargos: " + e.getMessage());
            }
        }
    }

    void recheck() throws IOException {
        for (Connection connection : connections) {
            String name = connection.name;
            Account account;
            synchronized (lock) {
                account = name == null ? null : store.find(name);
            }
            if (account != null) {
                Role role = effectiveRole(account);
                if (role.isStaff()) {
                    connection.assume(role, account.tag);
                } else {
                    drop(name, "Seu cargo de equipe não está mais ativo.");
                }
            }
        }
        broadcastStaff();
    }

    private Connection online(String name) {
        for (Connection connection : connections) {
            if (connection.name != null && connection.name.equalsIgnoreCase(name)) {
                return connection;
            }
        }
        return null;
    }

    private void drop(String name, String reason) {
        Connection connection = online(name);
        if (connection != null) {
            connection.name = null;
            connection.send(Wire.packet("expired", "text", reason));
            broadcastStaff();
        }
    }

    private JsonObject staffList() {
        JsonArray list = new JsonArray();
        for (Connection connection : connections) {
            String name = connection.name;
            if (name != null) {
                JsonObject member = new JsonObject();
                member.addProperty("user", name);
                member.addProperty("role", connection.role.name());
                member.addProperty("tag", connection.tag);
                list.add(member);
            }
        }
        JsonObject packet = Wire.packet("staff");
        packet.add("list", list);
        return packet;
    }

    private void broadcastStaff() {
        JsonObject packet = staffList();
        for (Connection connection : connections) {
            if (connection.watching) {
                connection.send(packet);
            }
        }
    }

    /** Avisa só a mudança: reenviar a lista inteira a todos não escalaria. */
    private void tellUsers(String type, String name) {
        JsonObject packet = Wire.packet(type, "user", name);
        for (Connection connection : connections) {
            if (connection.watchingUsers) {
                connection.send(packet);
            }
        }
    }

    private final class Connection implements ChatHub.Member {

        private final Socket socket;
        /** Vazio enquanto a hospedagem não informa quem se conectou. */
        private volatile String address;
        /** Fila limitada: um cliente lento é desconectado em vez de travar os outros. */
        private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<String>(256);
        private final Throttle requests = new Throttle(60, 10000);
        private volatile boolean watching;
        private volatile boolean watchingUsers;
        /** Nome comprovado e anunciado aos outros usuários; protegido por {@code users}. */
        private String listed;
        /** Nome comprovado de um membro autenticado, ou {@code null}. */
        private volatile String name;
        private volatile Role role = Role.MEMBRO;
        private volatile String tag = "";
        /** Nome anunciado e número sorteado do desafio pendente; valem uma única tentativa. */
        private String claimed;
        private String nonce;
        /** Nick confirmado na Mojang nesta conexão, para o chat global; {@code null} sem prova. */
        private volatile String verified;
        /** Id na Mojang da conta comprovada nesta conexão. */
        private volatile String uuid;
        /** Conta pirata aceita no chat global (nick sem prova na Mojang). */
        private volatile boolean offline;
        private volatile String chatChannel;
        private volatile boolean closed;
        private volatile Thread writer;
        private Channel channel;

        private Connection(Socket socket, String address) {
            this.socket = socket;
            this.address = address;
        }

        private void start() {
            daemon("equipe-leitura", this::read);
        }

        /** @return falso se a conexão não deve continuar */
        private boolean open() throws IOException {
            if (addressHeader == null) {
                socket.setSoTimeout(IDLE_MILLIS);
                channel = new LineChannel(socket);
            } else {
                socket.setSoTimeout(HANDSHAKE_MILLIS);
                address = "";
                WebSocket.Request request = WebSocket.receive(socket);
                if (request.isStatus()) {
                    request.answerJson(statusJson());
                    return false;
                }
                if (!request.isUpgrade()) {
                    request.answerPage();
                    return false;
                }
                String real = forwarded(request.headers);
                if (!real.isEmpty() && connectionsFrom(real) >= perAddress) {
                    return false;
                }
                address = real;
                channel = request.upgrade();
                socket.setSoTimeout(IDLE_MILLIS);
            }
            writer = new Thread(this::write, "equipe-envio");
            writer.setDaemon(true);
            writer.start();
            if (closed) {
                writer.interrupt();
            }
            return true;
        }

        private void assume(Role newRole, String newTag) {
            role = newRole;
            tag = newTag;
            send(self("role"));
        }

        private JsonObject self(String type) {
            JsonObject packet = Wire.packet(type, "user", name);
            packet.addProperty("role", role.name());
            packet.addProperty("tag", tag);
            return packet;
        }

        @Override
        public boolean chatOffline() {
            return offline;
        }

        @Override
        public String chatAddress() {
            return digestAddress(address);
        }

        @Override
        public void chatAdmit(String name) {
            offline = true;
            verified = name;
        }

        @Override
        public String chatName() {
            return verified;
        }

        @Override
        public Role chatRole() {
            return name != null ? role : Role.MEMBRO;
        }

        @Override
        public String chatTag() {
            return tag;
        }

        @Override
        public String chatChannel() {
            return chatChannel;
        }

        @Override
        public void chatChannel(String channel) {
            chatChannel = channel;
        }

        @Override
        public void send(JsonObject packet) {
            if (!closed && !outgoing.offer(packet.toString())) {
                close();
            }
        }

        private void error(String text) {
            send(Wire.packet("error", "text", text));
        }

        private void close() {
            closed = true;
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("Falha ao fechar conexão: " + e.getMessage());
            }
            Thread current = writer;
            if (current != null) {
                current.interrupt();
            }
        }

        private void write() {
            try {
                while (!closed) {
                    channel.write(outgoing.take());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                // A leitura percebe o socket fechado e conclui a saída.
                try {
                    socket.close();
                } catch (IOException ignored) {
                    System.err.println("Falha ao fechar conexão: " + ignored.getMessage());
                }
            }
        }

        private void read() {
            try {
                boolean accepted = open();
                String line;
                while (accepted && !closed && (line = channel.read(Wire.CLIENT_LINE)) != null) {
                    JsonObject packet = Wire.parse(line);
                    if (packet == null || !requests.allow("", System.currentTimeMillis())) {
                        break;
                    }
                    handle(packet);
                }
            } catch (IOException e) {
                // Conexão encerrada, inativa ou fora do protocolo.
            } catch (RuntimeException e) {
                System.err.println("Erro ao atender uma conexão: " + e);
            } finally {
                boolean wasStaff = name != null;
                name = null;
                connections.remove(this);
                unlist();
                close();
                if (wasStaff) {
                    broadcastStaff();
                }
            }
        }

        private void handle(JsonObject packet) throws IOException {
            String type = Wire.text(packet, "t");
            if ("ping".equals(type)) {
                send(Wire.packet("pong"));
            } else if ("watch".equals(type)) {
                watching = true;
                send(staffList());
            } else if ("users".equals(type)) {
                subscribeUsers();
            } else if ("join".equals(type)) {
                join(packet);
            } else if ("leave".equals(type)) {
                unlist();
            } else if ("hello".equals(type)) {
                String user = Wire.text(packet, "user");
                if (Wire.validName(user)) {
                    byte[] bytes = new byte[16];
                    RANDOM.nextBytes(bytes);
                    StringBuilder text = new StringBuilder();
                    for (byte b : bytes) {
                        text.append(String.format("%02x", b & 0xFF));
                    }
                    claimed = user;
                    nonce = text.toString();
                    send(Wire.packet("challenge", "nonce", nonce));
                }
            } else if ("login".equals(type) || "resume".equals(type)) {
                authenticate("resume".equals(type), packet);
            } else if ("tag".equals(type)) {
                changeTag(Wire.clean(Wire.text(packet, "text"), Wire.TAG_LENGTH));
            } else if ("logout".equals(type)) {
                logout();
            } else if (type.startsWith("skin_")) {
                skin(type, packet);
            } else if ("chat_promote".equals(type) || "chat_demote".equals(type)) {
                promote(Wire.text(packet, "user"), Wire.text(packet, "role"), "chat_promote".equals(type));
            } else if ("chat_nick".equals(type)) {
                nick(Wire.text(packet, "user"), Wire.text(packet, "nick"));
            } else if (type.startsWith("chat_")) {
                chat.handle(this, type, packet);
            }
        }

        private void skin(String type, JsonObject packet) throws IOException {
            long now = System.currentTimeMillis();
            String user = Wire.text(packet, "user");
            if ("skin_find".equals(type)) {
                find(Wire.text(packet, "names"));
            } else if ("skin_get".equals(type)) {
                String hash = Wire.text(packet, "hash");
                byte[] image = skins.read(hash);
                if (image != null) {
                    JsonObject reply = Wire.packet("skin", "hash", hash);
                    reply.addProperty("png", Base64.getEncoder().encodeToString(image));
                    send(reply);
                }
            } else if ("skin_set".equals(type)) {
                String refusal;
                if (!allowed(skinsByAddress, skinsUnknown, now)) {
                    refusal = "Muitas trocas de skin. Espere alguns minutos.";
                } else {
                    byte[] png;
                    try {
                        png = Base64.getDecoder().decode(Wire.text(packet, "png"));
                    } catch (IllegalArgumentException e) {
                        png = null;
                    }
                    refusal = skins.publish(user, Wire.text(packet, "key"), png, "1".equals(Wire.text(packet, "thin")));
                }
                send(refusal == null ? Wire.packet("skin_ok", "user", user)
                        : Wire.packet("skin_refused", "text", refusal));
            } else if ("skin_clear".equals(type)) {
                if (skins.withdraw(user, Wire.text(packet, "key"))) {
                    send(Wire.packet("skin_cleared", "user", user));
                }
            } else if ("skin_report".equals(type)) {
                report(user, now);
            } else if ("skin_remove".equals(type) || "skin_release".equals(type)) {
                moderate(user, "skin_release".equals(type), "1".equals(Wire.text(packet, "ban")));
            }
        }

        private void find(String names) {
            JsonArray list = new JsonArray();
            String[] wanted = names.split(",", Wire.NAMES_PER_QUERY + 1);
            for (int i = 0; i < Math.min(wanted.length, Wire.NAMES_PER_QUERY); i++) {
                SkinRegistry.Skin skin = skins.shared(wanted[i]);
                if (skin != null) {
                    JsonObject entry = new JsonObject();
                    entry.addProperty("user", skin.name);
                    entry.addProperty("hash", skin.hash);
                    entry.addProperty("thin", skin.thin ? "1" : "");
                    list.add(entry);
                }
            }
            JsonObject reply = Wire.packet("skins", "asked", names);
            reply.add("list", list);
            send(reply);
        }

        private void report(String user, long now) throws IOException {
            if (!allowed(reportsByAddress, reportsUnknown, now)) {
                send(Wire.packet("skin_note", "text", "Muitas denúncias. Espere alguns minutos."));
                return;
            }
            String from = address;
            int count = skins.report(user, from.isEmpty() ? "conexão " + System.identityHashCode(this) : from);
            if (count == 0) {
                send(Wire.packet("skin_note", "text", user + " não está compartilhando skin."));
                return;
            }
            send(Wire.packet("skin_note", "text", "Denúncia registrada."));
            String warning = "Skin denunciada: " + user + " (" + count + "). Use /skinremover ou /skinbanir.";
            System.out.println("Skin denunciada: " + user + " (" + count + ")");
            for (Connection connection : connections) {
                if (connection.moderates()) {
                    connection.send(Wire.packet("skin_note", "text", warning));
                }
            }
        }

        private boolean moderates() {
            return name != null && role.compareTo(Role.MODERADOR) >= 0;
        }

        private void moderate(String user, boolean release, boolean ban) throws IOException {
            String staff = name;
            if (!moderates() || !Wire.validName(user)) {
                send(Wire.packet("skin_note", "text", "Só moderadores autenticados podem fazer isso."));
                return;
            }
            boolean done = release ? skins.release(user) : skins.remove(user, ban);
            if (done) {
                synchronized (lock) {
                    store.audit(staff + (release ? " liberou o nick " : ban ? " bloqueou a skin de "
                            : " removeu a skin de ") + user);
                }
            }
            send(Wire.packet("skin_note", "text", !done ? "Não há registro de skin para " + user + "."
                    : release ? "Nick " + user + " liberado." : ban ? user + " bloqueado."
                    : "Skin de " + user + " removida."));
        }

        private boolean allowed(Throttle each, Throttle everyone, long now) {
            String from = address;
            return from.isEmpty() ? everyone.allow("", now) : each.allow(from, now);
        }

        private void subscribeUsers() {
            synchronized (users) {
                JsonArray list = new JsonArray();
                for (String user : users.keySet()) {
                    list.add(new JsonPrimitive(user));
                }
                JsonObject packet = Wire.packet("users");
                packet.add("list", list);
                send(packet);
                watchingUsers = true;
                record = Math.max(record, openClients());
            }
        }

        private void list(String user) {
            synchronized (users) {
                unlist();
                if (closed) {
                    return;
                }
                listed = user.toLowerCase(Locale.ROOT);
                Integer count = users.get(listed);
                users.put(listed, count == null ? 1 : count + 1);
                if (count == null) {
                    tellUsers("user_add", listed);
                }
            }
        }

        private void unlist() {
            synchronized (users) {
                if (listed == null) {
                    return;
                }
                Integer count = users.get(listed);
                if (count != null && count > 1) {
                    users.put(listed, count - 1);
                } else {
                    users.remove(listed);
                    tellUsers("user_remove", listed);
                }
                listed = null;
            }
        }

        /** Qualquer jogador pode aparecer no Tab, desde que prove ser dono do nick. */
        private void join(JsonObject packet) {
            String user = claimed;
            String serverNonce = nonce;
            claimed = null;
            nonce = null;
            String clientNonce = Wire.text(packet, "nonce");
            if (user == null || !Wire.validNonce(clientNonce)
                    || !allowed(joinsByAddress, joinsUnknown, System.currentTimeMillis())) {
                send(Wire.packet("unlisted"));
                return;
            }
            try {
                String id = identity.confirms(user, Wire.proofId(serverNonce, clientNonce));
                if (id != null) {
                    uuid = id;
                    offline = false;
                    verified = user;
                    // Clients antigos sempre pediam para aparecer; os novos podem querer só o chat.
                    if ("1".equals(Wire.text(packet, "listed"))) {
                        list(user);
                    }
                    chat.ready(this);
                    perks(user);
                    autoStaff(user);
                    return;
                }
            } catch (IOException e) {
                System.err.println("A Mojang não respondeu: " + e.getMessage());
            }
            if ("1".equals(Wire.text(packet, "chat"))) {
                admitOffline(user);
            }
            send(Wire.packet("unlisted"));
        }

        /** Só chega aqui quem a Mojang confirmou; o Discord é o vinculado pelo próprio dono do nick. */
        private void perks(String user) {
            DiscordPerks source = perks;
            String discord = chat.discordOf(user);
            if (source == null || discord == null) {
                return;
            }
            try {
                if (source.supporter(discord)) {
                    send(Wire.packet("perks"));
                }
            } catch (IOException e) {
                System.err.println("Falha ao consultar o apoio: " + e.getMessage());
            }
        }

        private void chatNote(String text) {
            send(Wire.packet("chat_note", "text", text));
        }

        /** O cargo é da conta, não do nick: a primeira entrada fixa o id e outra conta é recusada. */
        private boolean owns(Account account) {
            synchronized (lock) {
                try {
                    if (account.uuid == null || account.uuid.isEmpty()) {
                        account.uuid = uuid;
                        store.save();
                    }
                    if (account.uuid.equals(uuid)) {
                        return true;
                    }
                    store.audit("recusado: o nick " + account.name + " agora é de outra conta");
                } catch (IOException e) {
                    System.err.println("Falha ao gravar a equipe: " + e.getMessage());
                }
                return false;
            }
        }

        /** Conta original da equipe entra como equipe sem senha: a Mojang já provou quem é. */
        private void autoStaff(String user) {
            Account account;
            synchronized (lock) {
                account = store.find(user);
            }
            if (account == null || !owns(account)) {
                return;
            }
            Role current;
            try {
                current = effectiveRole(account);
            } catch (IOException e) {
                System.err.println("Falha ao consultar o cargo: " + e.getMessage());
                return;
            }
            if (!current.isStaff()) {
                return;
            }
            Connection previous = online(account.name);
            if (previous != null && previous != this) {
                previous.name = null;
            }
            role = current;
            tag = account.tag;
            name = account.name;
            send(self("staff_auto"));
            broadcastStaff();
        }

        /** Só o Dono promove e rebaixa, e o anúncio da promoção sai no Global. */
        private void promote(String target, String roleText, boolean up) throws IOException {
            if (name == null || role != Role.DONO) {
                chatNote("Só o Administrador pode promover ou rebaixar.");
                return;
            }
            if (!Wire.validName(target)) {
                chatNote(up ? "Uso: /promover <nick> <suporte|moderador|gerente|desenvolvedor>" : "Uso: /rebaixar <nick> [cargo]");
                return;
            }
            Role wanted = roleText.trim().isEmpty() && !up ? Role.MEMBRO : Role.parse(roleText);
            if (up && (!wanted.isStaff() || wanted == Role.DONO)) {
                chatNote("Cargos para promover: suporte, moderador, gerente, desenvolvedor.");
                return;
            }
            if (wanted == Role.DONO) {
                chatNote("O cargo de Administrador só muda pela variável YIN_EQUIPE.");
                return;
            }
            if (target.equalsIgnoreCase(name)) {
                chatNote("Você não pode mudar o próprio cargo.");
                return;
            }
            if (fixed.contains(target.toLowerCase(Locale.ROOT))) {
                chatNote(target + " está na variável YIN_EQUIPE da Discloud; mude o cargo por lá.");
                return;
            }
            if (up) {
                try {
                    if (!isOriginal(target)) {
                        chatNote(target + " não é uma conta original; conta pirata não pode ser da equipe.");
                        return;
                    }
                } catch (IOException e) {
                    chatNote("A Mojang não respondeu. Tente de novo.");
                    return;
                }
            }
            String shown = target;
            for (Connection connection : connections) {
                if (target.equalsIgnoreCase(connection.verified) && !connection.offline) {
                    shown = connection.verified;
                }
            }
            Account account;
            synchronized (lock) {
                account = store.find(target);
                Role before = account == null ? Role.MEMBRO : account.role;
                if (account != null && account.role == Role.DONO) {
                    chatNote(target + " é Dono.");
                    return;
                }
                if (up ? before.compareTo(wanted) >= 0 : before.compareTo(wanted) <= 0) {
                    chatNote(target + " já é " + before.name() + (up ? "; use /rebaixar para diminuir." : "."));
                    return;
                }
                if (wanted == Role.MEMBRO) {
                    store.remove(account.name);
                } else if (account == null) {
                    account = new Account(shown, wanted, "");
                    account.password = "";
                    account.promoted = true;
                    store.add(account);
                } else {
                    account.role = wanted;
                    account.promoted = true;
                    store.save();
                }
                store.audit(name + (up ? " promoveu " : " rebaixou ") + shown + " para " + wanted);
            }
            for (Connection connection : connections) {
                if (shown.equalsIgnoreCase(connection.verified) && !connection.offline) {
                    if (wanted.isStaff()) {
                        connection.role = wanted;
                        connection.tag = account.tag;
                        connection.name = account.name;
                        connection.send(connection.self("staff_auto"));
                    } else if (connection.name != null) {
                        connection.name = null;
                        connection.role = Role.MEMBRO;
                        connection.send(Wire.packet("expired", "text", "Você não faz mais parte da equipe do Yin."));
                    }
                }
            }
            broadcastStaff();
            if (up) {
                chat.announcePromotion(shown, wanted);
                chatNote(shown + " promovido a " + wanted.name() + ".");
            } else {
                chat.tellStaffPublic("§7" + shown + " foi rebaixado para " + (wanted.isStaff() ? wanted.name() : "membro")
                        + " por " + name + ".");
            }
        }

        private void nick(String target, String wanted) throws IOException {
            String alias = wanted.trim().isEmpty() || "off".equalsIgnoreCase(wanted.trim()) ? null : wanted.trim();
            if (alias != null) {
                if (!Wire.validName(alias) || alias.length() < 3) {
                    chatNote("Nick inválido: 3 a 16 letras, números ou _.");
                    return;
                }
                try {
                    if (isOriginal(alias)) {
                        chatNote("Esse nick é de uma conta original; escolha um que não seja de ninguém.");
                        return;
                    }
                } catch (IOException e) {
                    chatNote("A Mojang não respondeu. Tente de novo.");
                    return;
                }
            }
            chat.nick(this, target.trim().isEmpty() ? null : target.trim(), alias);
        }

        /** Conta pirata pedindo o chat global: entra com o nick marcado, se ele não for de ninguém. */
        private void admitOffline(String user) {
            String refusal;
            try {
                refusal = isOriginal(user) ? "O nick " + user + " é de uma conta original. Para usar o chat global"
                        + " com ele, entre com essa conta; com conta pirata, use um nick que não seja de ninguém." : null;
            } catch (IOException e) {
                refusal = "Não foi possível conferir seu nick na Mojang. Tente de novo em instantes.";
            }
            if (refusal == null) {
                refusal = chat.admitOffline(this, user);
            }
            if (refusal != null) {
                send(Wire.packet("chat_note", "text", refusal));
            } else {
                chat.ready(this);
            }
        }

        private void authenticate(boolean resume, JsonObject packet) throws IOException {
            long now = System.currentTimeMillis();
            String user = claimed;
            String serverNonce = nonce;
            claimed = null;
            nonce = null;
            String clientNonce = Wire.text(packet, "nonce");
            if (user == null || !Wire.validNonce(clientNonce)) {
                error("Pedido de entrada fora de ordem.");
                return;
            }
            if (!allowed(attemptsByAddress, attemptsUnknown, now)) {
                error("Muitas tentativas. Espere um minuto.");
                return;
            }
            // Primeiro a identidade: só o dono da conta do jogo chega a testar a senha.
            try {
                uuid = identity.confirms(user, Wire.proofId(serverNonce, clientNonce));
                if (uuid == null) {
                    error("Não foi possível confirmar sua conta do Minecraft.");
                    return;
                }
            } catch (IOException e) {
                error("A Mojang não respondeu. Tente de novo.");
                return;
            }
            offline = false;
            verified = user;
            if ("1".equals(Wire.text(packet, "listed"))) {
                list(user);
            }
            chat.ready(this);
            perks(user);
            Account account;
            synchronized (lock) {
                account = store.find(user);
            }
            String refusal = "Acesso de equipe recusado.";
            if (account == null || !owns(account)) {
                error(refusal);
                return;
            }
            if (resume) {
                if (account.tokenExpires < now || !Secrets.matches(Wire.text(packet, "token"), account.tokenDigest)) {
                    send(Wire.packet("expired", "text", "Sessão de equipe expirada. Use /loginstaff."));
                    return;
                }
            } else {
                if (!attemptsByAccount.allow(account.name, now)) {
                    error("Muitas tentativas nesta conta. Espere dez minutos.");
                    return;
                }
                String password = Wire.text(packet, "pass");
                if (password.length() > 128 || !Secrets.verifyPassword(password, account.password)) {
                    synchronized (lock) {
                        store.audit("senha recusada para " + account.name + " de " + address);
                    }
                    error(refusal);
                    return;
                }
            }
            Role current;
            try {
                current = effectiveRole(account);
            } catch (IOException e) {
                System.err.println("Falha ao consultar o cargo: " + e.getMessage());
                error("Não foi possível consultar seu cargo. Tente de novo.");
                return;
            }
            if (!current.isStaff()) {
                error("Sua conta vinculada não tem um cargo de equipe ativo.");
                return;
            }
            String token = Secrets.newToken();
            Connection previous = online(account.name);
            if (previous != null && previous != this) {
                previous.name = null;
                previous.send(Wire.packet("error", "text", "Sua conta de equipe entrou em outro lugar."));
            }
            synchronized (lock) {
                // A conta pode ter sido removida durante as consultas.
                if (store.find(account.name) != account) {
                    error(refusal);
                    return;
                }
                account.tokenDigest = Secrets.digest(token);
                account.tokenExpires = now + TOKEN_MILLIS;
                store.save();
                store.audit("entrada de " + account.name + " como " + current);
                role = current;
                tag = account.tag;
                name = account.name;
            }
            JsonObject ok = self("auth_ok");
            ok.addProperty("token", token);
            send(ok);
            broadcastStaff();
        }

        private void changeTag(String text) throws IOException {
            synchronized (lock) {
                Account account = name == null ? null : store.find(name);
                if (account == null) {
                    error("Só a equipe autenticada tem etiqueta personalizada.");
                    return;
                }
                account.tag = text;
                tag = text;
                store.save();
                store.audit(account.name + " mudou a etiqueta para \"" + text + "\"");
            }
            send(self("role"));
            broadcastStaff();
        }

        private void logout() throws IOException {
            synchronized (lock) {
                Account account = name == null ? null : store.find(name);
                if (account != null) {
                    account.tokenDigest = "";
                    store.save();
                }
                name = null;
            }
            broadcastStaff();
        }
    }
}
