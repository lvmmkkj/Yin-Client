package com.yinclient.module.impl.utility;

import com.yinclient.YinClient;
import com.yinclient.discord.DiscordClient;
import com.yinclient.discord.Presence;
import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetworkPlayerInfo;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/** Atividade do jogo no perfil do Discord, com textos escolhidos pelo jogador. */
public class DiscordRpc extends Module {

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

    private final long startedAt = System.currentTimeMillis() / 1000;
    /** Avisos vindos da thread do Discord. */
    private final ConcurrentLinkedQueue<String> messages = new ConcurrentLinkedQueue<String>();
    private final String builtInId = builtInId();
    private DiscordClient client;
    private String warnedId;
    private int wait;

    public DiscordRpc() {
        super("Discord RPC", "Rich Presence: mostra no Discord o que você está fazendo. Textos aceitam {modo}, "
                + "{servidor}, {nick}, {vida}, {ping}, {fps}, {versao} e {client}.", Category.UTILITY);
    }

    /** Chamado todo tick, inclusive nos menus. */
    public void clientTick(Consumer<String> notice) {
        String message;
        while ((message = messages.poll()) != null) {
            notice.accept(message);
        }
        if (!isEnabled() || --wait > 0) {
            return;
        }
        wait = 20;
        String own = applicationId.get().trim();
        String id = own.isEmpty() ? builtInId : own;
        if (!DiscordClient.validId(id)) {
            stop();
            if (!id.equals(warnedId)) {
                warnedId = id;
                notice.accept("Discord RPC: informe o ID do aplicativo nas opções do módulo "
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

    private Presence presence() {
        Minecraft mc = Minecraft.getMinecraft();
        boolean playing = mc.theWorld != null && mc.thePlayer != null;
        ServerData server = playing && !mc.isSingleplayer() ? mc.getCurrentServerData() : null;
        Map<String, String> values = new HashMap<String, String>();
        values.put("client", YinClient.VERSION);
        values.put("versao", "1.8.9");
        values.put("nick", mc.getSession().getUsername());
        values.put("fps", String.valueOf(Minecraft.getDebugFPS()));
        values.put("modo", !playing ? "No menu" : mc.isSingleplayer() ? "Um jogador" : "Multijogador");
        values.put("servidor", !playing ? "" : mc.isSingleplayer() ? "mundo local"
                : showServer.get() && server != null ? server.serverIP : "um servidor");
        values.put("vida", playing ? String.valueOf((int) Math.ceil(mc.thePlayer.getHealth() / 2.0F)) : "");
        NetworkPlayerInfo info = playing && mc.getNetHandler() != null
                ? mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID()) : null;
        values.put("ping", info == null ? "" : String.valueOf(info.getResponseTime()));

        Presence presence = new Presence();
        if (playing) {
            presence.details(Presence.fill(details.get(), values)).state(Presence.fill(state.get(), values));
            // O endereço ganha uma linha própria quando os textos não o pedem.
            if (showServer.get() && server != null && !(details.get() + state.get()).contains("{servidor}")) {
                presence.state(server.serverIP);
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
    protected void onEnable() {
        wait = 0;
        warnedId = null;
    }

    @Override
    protected void onDisable() {
        stop();
    }

    @Override
    protected void onShutdown() {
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
