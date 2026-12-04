package com.yinclient.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Closeable;
import java.io.DataInput;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.management.ManagementFactory;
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

    public static final Connector LOCAL = () -> {
        IOException last = new IOException("Discord fechado");
        for (int i = 0; i < 10; i++) {
            try {
                final RandomAccessFile pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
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
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    };

    private static final long STEP_MILLIS = 250;

    private final String applicationId;
    private final Connector connector;
    private final Consumer<String> notice;
    private final long updateMillis;
    private final long retryMillis;
    private volatile String wanted;
    private volatile boolean running = true;
    private final Thread thread;

    public DiscordClient(String applicationId, Consumer<String> notice) {
        // O Discord aceita cerca de cinco atualizações a cada vinte segundos.
        this(applicationId, LOCAL, notice, 4500, 15000);
    }

    public DiscordClient(String applicationId, Connector connector, Consumer<String> notice, long updateMillis,
                         long retryMillis) {
        this.applicationId = applicationId;
        this.connector = connector;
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

    private void run() {
        Channel channel = null;
        String sent = null;
        long sentAt = 0;
        long retryAt = 0;
        boolean warned = false;
        try {
            while (running) {
                long now = System.currentTimeMillis();
                String next = wanted;
                try {
                    if (channel == null && next != null && now >= retryAt) {
                        retryAt = now + retryMillis;
                        channel = connect();
                        sent = null;
                        sentAt = 0;
                        warned = false;
                        notice.accept("Discord conectado.");
                    }
                    if (channel != null && next != null && !next.equals(sent) && now - sentAt >= updateMillis) {
                        send(channel, new JsonParser().parse(next));
                        sent = next;
                        sentAt = now;
                    }
                } catch (Refused e) {
                    channel = close(channel);
                    notice.accept("O Discord recusou: " + e.getMessage());
                    // Um ID errado não se corrige sozinho.
                    return;
                } catch (IOException e) {
                    channel = close(channel);
                    if (!warned) {
                        warned = true;
                        notice.accept("Sem o Discord aberto neste computador; tentando de novo.");
                    }
                } catch (RuntimeException e) {
                    channel = close(channel);
                }
                Thread.sleep(STEP_MILLIS);
            }
            if (channel != null && sent != null) {
                send(channel, null);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            // O Discord fechou antes da despedida; a atividade some junto.
        } finally {
            close(channel);
        }
    }

    private Channel connect() throws IOException {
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
