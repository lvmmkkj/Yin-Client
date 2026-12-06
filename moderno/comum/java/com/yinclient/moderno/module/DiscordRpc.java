package com.yinclient.moderno.module;

import com.yinclient.discord.DiscordClient;
import com.yinclient.discord.Presence;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Mostra no Discord o que o jogador está fazendo. Os textos aceitam {modo}, {servidor}, {nick},
 * {vida}, {ping}, {fps}, {versao} e {client}.
 */
final class DiscordRpc extends YinModule {

    private final StringSetting applicationId = register(new StringSetting("ID próprio (opcional)", "", 22));
    private final StringSetting details = register(new StringSetting("Linha de cima", "{modo}", 100));
    private final StringSetting state = register(new StringSetting("Linha de baixo", "Minecraft {versao}", 100));
    private final StringSetting menu = register(new StringSetting("Texto no menu", "No menu principal", 100));
    private final BooleanSetting showServer = register(new BooleanSetting("Mostrar o servidor", false));
    private final BooleanSetting showTime = register(new BooleanSetting("Mostrar o tempo de jogo", true));
    private final StringSetting image = register(new StringSetting("Imagem (nome ou link)", "logo", 200));
    private final StringSetting imageText = register(
            new StringSetting("Texto da imagem", "Yin Client {client}", 100));
    private final StringSetting buttonText = register(new StringSetting("Texto do botão", "", 32));
    private final StringSetting buttonLink = register(new StringSetting("Link do botão (https)", "", 200));

    private final Platform platform;
    private final long startedAt = System.currentTimeMillis() / 1000;
    /** Avisos vindos da thread do Discord, mostrados quando houver um mundo. */
    private final ConcurrentLinkedQueue<String> messages = new ConcurrentLinkedQueue<>();
    private final String builtInId = builtInId();
    private DiscordClient client;
    private String warnedId;
    private int wait;

    DiscordRpc(Platform platform) {
        super("Discord RPC", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public void tick() {
        if (platform.inWorld()) {
            String message;
            while ((message = messages.poll()) != null) {
                platform.tell(platform.line(message));
            }
        }
        if (--wait > 0) {
            return;
        }
        wait = 20;
        String own = applicationId.get().trim();
        String id = own.isEmpty() ? builtInId : own;
        if (!DiscordClient.validId(id)) {
            stop();
            if (!id.equals(warnedId)) {
                warnedId = id;
                messages.add("Discord RPC: informe o ID do aplicativo nas opções do módulo "
                        + "(crie um em discord.com/developers).");
            }
            return;
        }
        if (client == null || !client.getApplicationId().equals(id)) {
            stop();
            client = new DiscordClient(id, messages::add);
        }
        client.show(presence().build());
    }

    Presence presence() {
        boolean playing = platform.inWorld();
        String server = playing ? platform.serverAddress() : null;
        boolean alone = playing && server == null;
        Map<String, String> values = new HashMap<>();
        values.put("client", platform.clientVersion());
        values.put("versao", platform.gameVersion());
        values.put("nick", platform.nickname());
        values.put("fps", String.valueOf(platform.fps()));
        values.put("modo", !playing ? "No menu" : alone ? "Um jogador" : "Multijogador");
        values.put("servidor", !playing ? "" : alone ? "mundo local" : showServer.get() ? server : "um servidor");
        values.put("vida", playing ? String.valueOf((int) Math.ceil(platform.health() / 2.0F)) : "");
        values.put("ping", !playing || platform.ping() < 0 ? "" : String.valueOf(platform.ping()));

        Presence presence = new Presence();
        if (playing) {
            presence.details(Presence.fill(details.get(), values)).state(Presence.fill(state.get(), values));
            // O endereço ganha uma linha própria quando os textos não o pedem.
            if (showServer.get() && server != null && !(details.get() + state.get()).contains("{servidor}")) {
                presence.state(server);
            }
        } else {
            presence.details(Presence.fill(menu.get(), values));
        }
        return presence.since(showTime.get() ? startedAt : 0)
                .image(image.get(), Presence.fill(imageText.get(), values))
                .button(buttonText.get(), buttonLink.get());
    }

    private void stop() {
        if (client != null) {
            client.stop();
            client = null;
        }
    }

    @Override
    protected void disable() {
        stop();
        wait = 0;
        warnedId = null;
        messages.clear();
    }

    @Override
    public void shutdown() {
        if (client != null) {
            DiscordClient last = client;
            stop();
            try {
                last.awaitStop(600);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static String builtInId() {
        Properties properties = new Properties();
        try (InputStream in = DiscordRpc.class.getResourceAsStream("/yinclient-discord.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            return "";
        }
        return properties.getProperty("aplicativo", "").trim();
    }
}
