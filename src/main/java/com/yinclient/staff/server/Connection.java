package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yinclient.staff.common.Channel;
import com.yinclient.staff.common.LineChannel;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.WebSocket;
import com.yinclient.staff.common.Wire;
import java.io.IOException;
import java.net.Socket;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/** Um client conectado: transporte, presença na lista de usuários e entrada no chat. */
final class Connection implements ChatHub.Member {

    private final StaffServer server;
    private final SkinRequests skinRequests;
    private final StaffRequests staffRequests;
    private final Socket socket;
    /** Vazio enquanto a hospedagem não informa quem se conectou. */
    volatile String address;
    /** Fila limitada: um cliente lento é desconectado em vez de travar os outros. */
    private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<String>(256);
    private final Throttle requests = new Throttle(60, 10000);
    volatile boolean watching;
    volatile boolean watchingUsers;
    /** Nome comprovado e anunciado aos outros usuários; protegido por {@code users}. */
    private String listed;
    /** Nome comprovado de um membro autenticado, ou {@code null}. */
    volatile String name;
    volatile Role role = Role.MEMBRO;
    volatile String tag = "";
    /** Nome anunciado e número sorteado do desafio pendente; valem uma única tentativa. */
    String claimed;
    String nonce;
    /** Nick confirmado na Mojang nesta conexão, para o chat global; {@code null} sem prova. */
    volatile String verified;
    /** Id na Mojang da conta comprovada nesta conexão. */
    volatile String uuid;
    /** Conta pirata aceita no chat global (nick sem prova na Mojang). */
    volatile boolean offline;
    private volatile String chatChannel;
    volatile boolean closed;
    private volatile Thread writer;
    private Channel channel;

    Connection(StaffServer server, Socket socket, String address) {
        this.server = server;
        this.skinRequests = new SkinRequests(server, this);
        this.staffRequests = new StaffRequests(server, this);
        this.socket = socket;
        this.address = address;
    }

    void start() {
        StaffServer.daemon("equipe-leitura", this::read);
    }

    /** @return falso se a conexão não deve continuar */
    boolean open() throws IOException {
        if (server.addressHeader == null) {
            socket.setSoTimeout(StaffServer.IDLE_MILLIS);
            channel = new LineChannel(socket);
        } else {
            socket.setSoTimeout(StaffServer.HANDSHAKE_MILLIS);
            address = "";
            WebSocket.Request request = WebSocket.receive(socket);
            if (request.isStatus()) {
                request.answerJson(server.statusJson());
                return false;
            }
            if (!request.isUpgrade()) {
                request.answerPage();
                return false;
            }
            String real = server.forwarded(request.headers);
            if (!real.isEmpty() && server.connectionsFrom(real) >= server.perAddress) {
                return false;
            }
            address = real;
            channel = request.upgrade();
            socket.setSoTimeout(StaffServer.IDLE_MILLIS);
        }
        writer = new Thread(this::write, "equipe-envio");
        writer.setDaemon(true);
        writer.start();
        if (closed) {
            writer.interrupt();
        }
        return true;
    }

    void assume(Role newRole, String newTag) {
        role = newRole;
        tag = newTag;
        send(self("role"));
    }

    JsonObject self(String type) {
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
        return server.digestAddress(address);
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

    void error(String text) {
        send(Wire.packet("error", "text", text));
    }

    void close() {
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

    void write() {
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

    void read() {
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
            server.connections.remove(this);
            unlist();
            close();
            if (wasStaff) {
                server.broadcastStaff();
            }
        }
    }

    void handle(JsonObject packet) throws IOException {
        String type = Wire.text(packet, "t");
        if ("ping".equals(type)) {
            send(Wire.packet("pong"));
        } else if ("watch".equals(type)) {
            watching = true;
            send(server.staffList());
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
                StaffServer.RANDOM.nextBytes(bytes);
                StringBuilder text = new StringBuilder();
                for (byte b : bytes) {
                    text.append(String.format("%02x", b & 0xFF));
                }
                claimed = user;
                nonce = text.toString();
                send(Wire.packet("challenge", "nonce", nonce));
            }
        } else if ("login".equals(type) || "resume".equals(type)) {
            staffRequests.authenticate("resume".equals(type), packet);
        } else if ("tag".equals(type)) {
            staffRequests.changeTag(Wire.clean(Wire.text(packet, "text"), Wire.TAG_LENGTH));
        } else if ("logout".equals(type)) {
            staffRequests.logout();
        } else if (type.startsWith("skin_")) {
            skinRequests.handle(type, packet);
        } else if ("chat_promote".equals(type) || "chat_demote".equals(type)) {
            staffRequests.promote(Wire.text(packet, "user"), Wire.text(packet, "role"), "chat_promote".equals(type));
        } else if ("chat_nick".equals(type)) {
            staffRequests.nick(Wire.text(packet, "user"), Wire.text(packet, "nick"));
        } else if (type.startsWith("chat_")) {
            server.chat.handle(this, type, packet);
        }
    }

    boolean moderates() {
        return name != null && role.compareTo(Role.MODERADOR) >= 0;
    }


    boolean allowed(Throttle each, Throttle everyone, long now) {
        String from = address;
        return from.isEmpty() ? everyone.allow("", now) : each.allow(from, now);
    }

    void subscribeUsers() {
        synchronized (server.users) {
            JsonArray list = new JsonArray();
            for (String user : server.users.keySet()) {
                list.add(new JsonPrimitive(user));
            }
            JsonObject packet = Wire.packet("users");
            packet.add("list", list);
            send(packet);
            watchingUsers = true;
            server.record = Math.max(server.record, server.openClients());
        }
    }

    void list(String user) {
        synchronized (server.users) {
            unlist();
            if (closed) {
                return;
            }
            listed = user.toLowerCase(Locale.ROOT);
            Integer count = server.users.get(listed);
            server.users.put(listed, count == null ? 1 : count + 1);
            if (count == null) {
                server.tellUsers("user_add", listed);
            }
        }
    }

    void unlist() {
        synchronized (server.users) {
            if (listed == null) {
                return;
            }
            Integer count = server.users.get(listed);
            if (count != null && count > 1) {
                server.users.put(listed, count - 1);
            } else {
                server.users.remove(listed);
                server.tellUsers("user_remove", listed);
            }
            listed = null;
        }
    }

    /** Qualquer jogador pode aparecer no Tab, desde que prove ser dono do nick. */
    void join(JsonObject packet) {
        String user = claimed;
        String serverNonce = nonce;
        claimed = null;
        nonce = null;
        String clientNonce = Wire.text(packet, "nonce");
        if (user == null || !Wire.validNonce(clientNonce)
                || !allowed(server.joinsByAddress, server.joinsUnknown, System.currentTimeMillis())) {
            send(Wire.packet("unlisted"));
            return;
        }
        try {
            String id = server.identity.confirms(user, Wire.proofId(serverNonce, clientNonce));
            if (id != null) {
                uuid = id;
                offline = false;
                verified = user;
                // Clients antigos sempre pediam para aparecer; os novos podem querer só o chat.
                if ("1".equals(Wire.text(packet, "listed"))) {
                    list(user);
                }
                server.chat.ready(this);
                perks(user);
                staffRequests.autoStaff(user);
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
    void perks(String user) {
        DiscordPerks source = server.perks;
        String discord = server.chat.discordOf(user);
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

    void chatNote(String text) {
        send(Wire.packet("chat_note", "text", text));
    }


    /** Conta pirata pedindo o chat global: entra com o nick marcado, se ele não for de ninguém. */
    void admitOffline(String user) {
        String refusal;
        try {
            refusal = server.isOriginal(user) ? "O nick " + user + " é de uma conta original. Para usar o chat global"
                    + " com ele, entre com essa conta; com conta pirata, use um nick que não seja de ninguém." : null;
        } catch (IOException e) {
            refusal = "Não foi possível conferir seu nick na Mojang. Tente de novo em instantes.";
        }
        if (refusal == null) {
            refusal = server.chat.admitOffline(this, user);
        }
        if (refusal != null) {
            send(Wire.packet("chat_note", "text", refusal));
        } else {
            server.chat.ready(this);
        }
    }

}
