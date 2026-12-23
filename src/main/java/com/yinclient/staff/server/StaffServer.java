package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.WebSocket;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    static final int IDLE_MILLIS = 90000;
    static final int HANDSHAKE_MILLIS = 10000;
    private static final int MIN_PASSWORD = 12;
    static final long TOKEN_MILLIS = 30L * 24 * 60 * 60 * 1000;
    private static final long RECHECK_MILLIS = 10L * 60 * 1000;
    static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    final AccountStore store;
    final IdentityCheck identity;
    private final RoleSource roles;
    /** Cosméticos exclusivos; {@code null} sem o bot do Discord. */
    volatile DiscordPerks perks;
    final SkinRegistry skins;
    private final NickCheck nicks;
    /** Nicks da YIN_EQUIPE, em minúsculas: o cargo deles só muda pela variável. */
    final java.util.Set<String> fixed = new java.util.HashSet<String>();
    /** Respostas da Mojang sobre nicks, por uma hora, para não esbarrar no limite dela. */
    private final Map<String, long[]> originals = new HashMap<String, long[]>();
    final ChatHub chat;
    final Throttle skinsByAddress = new Throttle(10, 600000);
    final Throttle skinsUnknown = new Throttle(200, 600000);
    final Throttle reportsByAddress = new Throttle(10, 600000);
    final Throttle reportsUnknown = new Throttle(100, 600000);
    final List<Connection> connections = new CopyOnWriteArrayList<Connection>();
    Throttle attemptsByAddress = new Throttle(8, 60000);
    final Throttle attemptsByAccount = new Throttle(6, 600000);
    Throttle joinsByAddress = new Throttle(12, 60000);
    /** Limites do conjunto, para quando a hospedagem não informa o endereço de cada um. */
    final Throttle attemptsUnknown = new Throttle(60, 60000);
    final Throttle joinsUnknown = new Throttle(300, 60000);
    /** Cabeçalho com o endereço de quem se conectou; {@code null} no modo de conexão direta. */
    String addressHeader;
    private volatile boolean described;
    /** Usuários anunciados, com quantas conexões cada um tem. Também serve de trava. */
    final Map<String, Integer> users = new HashMap<String, Integer>();
    /** Maior número de jogadores ao mesmo tempo; protegido por {@code users}. */
    int record;
    /** Protege contas e arquivos. Consultas à internet ficam fora dela. */
    final Object lock = new Object();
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
    Role effectiveRole(Account account) throws IOException {
        return account.promoted ? account.role : roles.roleOf(account);
    }

    /** @throws IOException se a Mojang não respondeu */
    boolean isOriginal(String name) throws IOException {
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
    static String digestAddress(String address) {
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

    static void daemon(String name, Runnable task) {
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
                Connection connection = new Connection(this, socket, address);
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
    String statusJson() {
        int online;
        synchronized (users) {
            online = openClients();
            record = Math.max(record, online);
        }
        return "{\"online\":" + online + ",\"recorde\":" + record + "}";
    }

    int openClients() {
        int count = 0;
        for (Connection connection : connections) {
            if (connection.watchingUsers && !connection.closed) {
                count++;
            }
        }
        return count;
    }

    int connectionsFrom(String address) {
        int count = 0;
        for (Connection connection : connections) {
            count += connection.address.equals(address) ? 1 : 0;
        }
        return count;
    }

    /** O último item da lista é o que o intermediário acrescentou; os anteriores vêm de quem pede. */
    String forwarded(Map<String, String> headers) {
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

    Connection online(String name) {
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

    JsonObject staffList() {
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

    void broadcastStaff() {
        JsonObject packet = staffList();
        for (Connection connection : connections) {
            if (connection.watching) {
                connection.send(packet);
            }
        }
    }

    /** Avisa só a mudança: reenviar a lista inteira a todos não escalaria. */
    void tellUsers(String type, String name) {
        JsonObject packet = Wire.packet(type, "user", name);
        for (Connection connection : connections) {
            if (connection.watchingUsers) {
                connection.send(packet);
            }
        }
    }
}
