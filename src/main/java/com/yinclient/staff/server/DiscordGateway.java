package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.yinclient.staff.common.WebSocket;

import java.io.IOException;
import java.net.Socket;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Conexão do bot ao gateway do Discord: mantém o bot online, define o status ("Jogando ...") e
 * recebe os comandos de barra. Sem retomada de sessão: ao cair, identifica-se de novo.
 */
final class DiscordGateway {

    interface Listener {
        void ready(String applicationId);

        void interaction(JsonObject interaction);
    }

    private static final String HOST = "gateway.discord.gg";
    private static final int READ_LIMIT = 16 * 1024 * 1024;
    /** Só o intent GUILDS: os comandos de barra chegam sem intents privilegiados. */
    private static final int INTENTS = 1;

    private final String token;
    private final Listener listener;
    private volatile boolean running = true;
    private volatile WebSocket socket;
    private volatile Socket raw;
    private volatile JsonElement sequence = JsonNull.INSTANCE;
    private volatile boolean acked = true;
    private volatile String activity = "Yin Client";

    DiscordGateway(String token, Listener listener) {
        this.token = token;
        this.listener = listener;
    }

    void start() {
        Thread thread = new Thread(this::loop, "Yin - Discord gateway");
        thread.setDaemon(true);
        thread.start();
    }

    /** Troca o "Jogando ..." do bot; vale também nas próximas conexões. */
    void activity(String text) {
        if (text.equals(activity)) {
            return;
        }
        activity = text;
        WebSocket current = socket;
        if (current != null) {
            try {
                JsonObject packet = new JsonObject();
                packet.addProperty("op", 3);
                packet.add("d", presence());
                current.write(packet.toString());
            } catch (IOException e) {
                close();
            }
        }
    }

    private JsonObject presence() {
        JsonObject game = new JsonObject();
        // Status personalizado (tipo 4): aparece o texto puro, sem "Jogando" na frente.
        game.addProperty("name", "Custom Status");
        game.addProperty("state", activity);
        game.addProperty("type", 4);
        JsonArray activities = new JsonArray();
        activities.add(game);
        JsonObject presence = new JsonObject();
        presence.add("since", JsonNull.INSTANCE);
        presence.add("activities", activities);
        presence.addProperty("status", "online");
        presence.addProperty("afk", false);
        return presence;
    }

    private void loop() {
        long wait = 5000;
        while (running) {
            long started = System.currentTimeMillis();
            try {
                session();
            } catch (Exception e) {
                System.out.println("Discord (gateway): " + e.getMessage());
            }
            close();
            // Conexão que durou: volta logo; quedas seguidas esperam cada vez mais (até 5 min).
            wait = System.currentTimeMillis() - started > 60000 ? 5000 : Math.min(wait * 2, 300000);
            DiscordRest.sleep(wait);
        }
    }

    private void session() throws IOException {
        SSLSocket opened = (SSLSocket) SSLSocketFactory.getDefault().createSocket(HOST, 443);
        // Sem isto o Java aceita o certificado válido de qualquer site, e o token do bot iria junto.
        SSLParameters parameters = opened.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        opened.setSSLParameters(parameters);
        // O batimento é a cada 41 s: um silêncio bem maior é conexão morta.
        opened.setSoTimeout(90000);
        raw = opened;
        WebSocket ws = WebSocket.connect(opened, HOST, "/?v=10&encoding=json");
        JsonObject hello = parse(ws.read(READ_LIMIT));
        if (hello == null || hello.get("op").getAsInt() != 10) {
            throw new IOException("gateway sem saudação");
        }
        long interval = hello.getAsJsonObject("d").get("heartbeat_interval").getAsLong();
        sequence = JsonNull.INSTANCE;
        acked = true;
        socket = ws;
        Thread beat = new Thread(() -> heartbeat(ws, interval), "Yin - Discord batimento");
        beat.setDaemon(true);
        beat.start();
        ws.write(identify().toString());
        while (running) {
            String text = ws.read(READ_LIMIT);
            if (text == null) {
                throw new IOException("o Discord fechou a conexão (token inválido ou reconexão pedida)");
            }
            JsonObject packet = parse(text);
            if (packet == null) {
                continue;
            }
            int op = packet.get("op").getAsInt();
            if (op == 0) {
                if (packet.has("s") && !packet.get("s").isJsonNull()) {
                    sequence = packet.get("s");
                }
                dispatch(packet.get("t").getAsString(), packet.get("d"));
            } else if (op == 1) {
                ws.write(beatPacket());
            } else if (op == 11) {
                acked = true;
            } else if (op == 7 || op == 9) {
                return;
            }
        }
    }

    private void dispatch(String type, JsonElement data) {
        try {
            if ("READY".equals(type)) {
                String app = data.getAsJsonObject().getAsJsonObject("application").get("id").getAsString();
                System.out.println("Bot do Discord online (gateway).");
                listener.ready(app);
            } else if ("INTERACTION_CREATE".equals(type)) {
                listener.interaction(data.getAsJsonObject());
            }
        } catch (RuntimeException e) {
            System.out.println("Discord (evento " + type + "): " + e);
        }
    }

    private JsonObject identify() {
        JsonObject properties = new JsonObject();
        properties.addProperty("os", "linux");
        properties.addProperty("browser", "yinclient");
        properties.addProperty("device", "yinclient");
        JsonObject data = new JsonObject();
        data.addProperty("token", token);
        data.addProperty("intents", INTENTS);
        data.add("properties", properties);
        data.add("presence", presence());
        JsonObject packet = new JsonObject();
        packet.addProperty("op", 2);
        packet.add("d", data);
        return packet;
    }

    private String beatPacket() {
        JsonObject packet = new JsonObject();
        packet.addProperty("op", 1);
        JsonElement seq = sequence;
        packet.add("d", seq.isJsonNull() ? JsonNull.INSTANCE : new JsonPrimitive(seq.getAsLong()));
        return packet.toString();
    }

    private void heartbeat(WebSocket ws, long interval) {
        DiscordRest.sleep((long) (interval * Math.random()));
        while (running && socket == ws) {
            if (!acked) {
                // Conexão zumbi: sem resposta ao último batimento.
                close();
                return;
            }
            acked = false;
            try {
                ws.write(beatPacket());
            } catch (IOException e) {
                close();
                return;
            }
            DiscordRest.sleep(interval);
        }
    }

    private void close() {
        socket = null;
        Socket current = raw;
        raw = null;
        if (current != null) {
            try {
                current.close();
            } catch (IOException ignored) {
                // Já fechada.
            }
        }
    }

    private static JsonObject parse(String text) {
        if (text == null) {
            return null;
        }
        try {
            JsonElement element = new JsonParser().parse(text);
            return element.isJsonObject() && element.getAsJsonObject().has("op") ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
