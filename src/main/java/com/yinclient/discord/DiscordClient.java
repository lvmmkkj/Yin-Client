package com.yinclient.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Closeable;
import java.io.DataInput;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Fala com o aplicativo do Discord aberto neste computador, sem senha nem token. Toda a
 * conversa acontece em uma thread própria, porque a leitura do canal pode demorar.
 */
public final class DiscordClient {

    /** Canal já aberto com o Discord. */
    public interface Channel extends Closeable {
        void write(byte[] data) throws IOException;

        DataInput input();
    }

    public interface Connector {
        /** @throws IOException quando o Discord não está aberto */
        Channel open() throws IOException;
    }

    /** Um conector por canal possível: o Discord, o PTB e o Canary abrem um cada. */
    public static List<Connector> local() {
        List<Connector> result = new ArrayList<Connector>();
        for (int i = 0; i < 10; i++) {
            final String path = "\\\\.\\pipe\\discord-ipc-" + i;
            result.add(() -> open(path));
        }
        return result;
    }

    private static Channel open(String path) throws IOException {
        final RandomAccessFile pipe = new RandomAccessFile(path, "rw");
        return new Channel() {
            @Override
            public void write(byte[] data) throws IOException {
                pipe.write(data);
            }

            @Override
            public DataInput input() {
                return pipe;
            }

            @Override
            public void close() throws IOException {
                pipe.close();
            }
        };
    }

    private static final long STEP_MILLIS = 250;

    private final String applicationId;
    private final List<Connector> connectors;
    private final Consumer<String> notice;
    private final long updateMillis;
    private final long retryMillis;
    private volatile String wanted;
    private volatile boolean running = true;
    private final Thread thread;

    public DiscordClient(String applicationId, Consumer<String> notice) {
        // O Discord aceita cerca de cinco atualizações a cada vinte segundos.
        this(applicationId, local(), notice, 4500, 15000);
    }

    public DiscordClient(String applicationId, Connector connector, Consumer<String> notice, long updateMillis,
                         long retryMillis) {
        this(applicationId, Collections.singletonList(connector), notice, updateMillis, retryMillis);
    }

    /** A mesma atividade vai para todos os conectores que responderem. */
    public DiscordClient(String applicationId, List<Connector> connectors, Consumer<String> notice,
                         long updateMillis, long retryMillis) {
        this.applicationId = applicationId;
        this.connectors = connectors;
        this.notice = notice;
        this.updateMillis = updateMillis;
        this.retryMillis = retryMillis;
        thread = new Thread(this::run, "Yin Client - Discord");
        thread.setDaemon(true);
        thread.start();
    }

    public static boolean validId(String id) {
        return id.matches("\\d{15,22}");
    }

    public String getApplicationId() {
        return applicationId;
    }

    public void show(JsonObject activity) {
        wanted = activity.toString();
    }

    /** Pede o fim da ligação; a thread limpa a atividade e fecha o canal sozinha. */
    public void stop() {
        running = false;
    }

    public void awaitStop(long millis) throws InterruptedException {
        thread.join(millis);
    }

    /** Uma ligação aberta e o que já foi enviado por ela. */
    private static final class Link {
        private Channel channel;
        private String sent;
        private long sentAt;
    }

    private void run() {
        Link[] links = new Link[connectors.size()];
        long retryAt = 0;
        boolean warned = false;
        boolean announced = false;
        try {
            while (running) {
                long now = System.currentTimeMillis();
                String next = wanted;
                try {
                    if (next != null && now >= retryAt) {
                        retryAt = now + retryMillis;
                        // Procura também aplicativos abertos depois do primeiro.
                        connectMissing(links);
                        if (count(links) > 0) {
                            warned = false;
                            if (!announced) {
                                announced = true;
                                notice.accept("Discord conectado.");
                            }
                        } else if (!warned) {
                            warned = true;
                            notice.accept("Sem o Discord aberto neste computador; tentando de novo.");
                        }
                    }
                    for (int i = 0; i < links.length; i++) {
                        Link link = links[i];
                        if (link == null || next == null || next.equals(link.sent)
                                || now - link.sentAt < updateMillis) {
                            continue;
                        }
                        try {
                            send(link.channel, new JsonParser().parse(next));
                            link.sent = next;
                            link.sentAt = now;
                        } catch (Refused e) {
                            throw e;
                        } catch (IOException e) {
                            close(link.channel);
                            links[i] = null;
                            if (count(links) == 0) {
                                announced = false;
                                if (!warned) {
                                    warned = true;
                                    notice.accept("Sem o Discord aberto neste computador; tentando de novo.");
                                }
                            }
                        }
                    }
                } catch (Refused e) {
                    notice.accept("O Discord recusou: " + e.getMessage());
                    // Um ID errado não se corrige sozinho.
                    return;
                } catch (RuntimeException e) {
                    closeAll(links);
                    announced = false;
                }
                Thread.sleep(STEP_MILLIS);
            }
            for (Link link : links) {
                if (link != null && link.sent != null) {
                    try {
                        send(link.channel, null);
                    } catch (IOException e) {
                        // O Discord fechou antes da despedida; a atividade some junto.
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            closeAll(links);
        }
    }

    private void connectMissing(Link[] links) throws Refused {
        Refused refused = null;
        for (int i = 0; i < links.length; i++) {
            if (links[i] != null) {
                continue;
            }
            try {
                Link link = new Link();
                link.channel = connect(connectors.get(i));
                links[i] = link;
            } catch (Refused e) {
                refused = e;
            } catch (IOException e) {
                // Não há aplicativo neste canal.
            }
        }
        if (refused != null && count(links) == 0) {
            throw refused;
        }
    }

    private static int count(Link[] links) {
        int total = 0;
        for (Link link : links) {
            total += link == null ? 0 : 1;
        }
        return total;
    }

    private static void closeAll(Link[] links) {
        for (int i = 0; i < links.length; i++) {
            if (links[i] != null) {
                close(links[i].channel);
                links[i] = null;
            }
        }
    }

    private Channel connect(Connector connector) throws IOException {
        Channel channel = connector.open();
        boolean ready = false;
        try {
            JsonObject hello = new JsonObject();
            hello.addProperty("v", 1);
            hello.addProperty("client_id", applicationId);
            channel.write(DiscordFrames.encode(DiscordFrames.HANDSHAKE, hello.toString()));
            expect(DiscordFrames.read(channel.input()));
            ready = true;
            return channel;
        } finally {
            if (!ready) {
                close(channel);
            }
        }
    }

    private void send(Channel channel, JsonElement activity) throws IOException {
        JsonObject arguments = new JsonObject();
        arguments.addProperty("pid", processId());
        if (activity != null) {
            arguments.add("activity", activity);
        }
        JsonObject command = new JsonObject();
        command.addProperty("cmd", "SET_ACTIVITY");
        command.add("args", arguments);
        command.addProperty("nonce", UUID.randomUUID().toString());
        channel.write(DiscordFrames.encode(DiscordFrames.FRAME, command.toString()));
        expect(DiscordFrames.read(channel.input()));
    }

    private static final class Refused extends IOException {
        private Refused(String message) {
            super(message);
        }
    }

    private static void expect(DiscordFrames.Frame frame) throws IOException {
        JsonElement parsed;
        try {
            parsed = new JsonParser().parse(frame.json);
        } catch (RuntimeException e) {
            throw new IOException("Resposta ilegível do Discord", e);
        }
        JsonObject reply = parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
        boolean error = reply.has("evt") && !reply.get("evt").isJsonNull()
                && "ERROR".equals(reply.get("evt").getAsString());
        if (frame.code == DiscordFrames.CLOSE || error) {
            JsonObject data = reply.has("data") && reply.get("data").isJsonObject()
                    ? reply.getAsJsonObject("data") : reply;
            String message = data.has("message") ? data.get("message").getAsString() : "pedido inválido";
            throw new Refused(message.length() > 120 ? message.substring(0, 120) : message);
        }
    }

    private static Channel close(Channel channel) {
        if (channel != null) {
            try {
                channel.close();
            } catch (IOException e) {
                // Nada a fazer: o canal já se foi.
            }
        }
        return null;
    }

    private static int processId() {
        String name = ManagementFactory.getRuntimeMXBean().getName();
        try {
            return Integer.parseInt(name.substring(0, Math.max(0, name.indexOf('@'))));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
