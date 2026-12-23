package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Bot do Yin Client para a comunidade do Discord (um servidor só): comandos de barra, status
 * "Jogando Yin Client x.y.z" e anúncio automático de cada versão nova publicada no GitHub.
 * <p>
 * Variáveis: {@code YIN_DISCORD_BOT_TOKEN} (obrigatória), {@code YIN_DISCORD_SERVIDOR} (ID do
 * servidor; padrão o da comunidade) e {@code YIN_DISCORD_NOVIDADES_CANAL} (canal dos anúncios).
 */
final class DiscordBot implements DiscordGateway.Listener {

    static final String DEFAULT_GUILD = "1578744723126882364";
    private static final String REPO = "lvmmkkj/Yin-Client";
    private static final String RELEASES = "https://github.com/" + REPO + "/releases";
    private static final String INSTALLER = RELEASES + "/latest/download/YinLauncher-Instalador.exe";
    private static final long RELEASE_MILLIS = 10 * 60 * 1000L;
    private static final long ROTATE_MILLIS = 20 * 1000L;
    private static final int COLOR = 0x9B7BFF;
    private static final int EPHEMERAL = 64;
    /** Castigar membros: os comandos de moderação só aparecem para quem tem essa permissão. */
    private static final String MODERATE = Long.toString(1L << 40);
    private static final Pattern SECTION = Pattern.compile("(?ms)^## Qual arquivo baixar\\?.*?(?=^## |\\z)");

    private final DiscordRest rest;
    private final ChatHub hub;
    private final String guild;
    private final String newsChannel;
    private final File state;
    private final DiscordGateway gateway;
    private volatile String applicationId = "";
    private volatile JsonObject latest;
    private volatile boolean registered;

    private DiscordBot(String token, ChatHub hub, String guild, String newsChannel, File state) {
        this.rest = new DiscordRest(token);
        this.hub = hub;
        this.guild = guild;
        this.newsChannel = newsChannel;
        this.state = state;
        this.gateway = new DiscordGateway(token, this);
    }

    /** Liga o bot se houver token; senão não faz nada. */
    static DiscordBot startFromEnvironment(ChatHub hub, File data) {
        String token = env("YIN_DISCORD_BOT_TOKEN");
        if (token.isEmpty()) {
            return null;
        }
        String guild = env("YIN_DISCORD_SERVIDOR");
        String news = env("YIN_DISCORD_NOVIDADES_CANAL");
        if (!guild.isEmpty() && !DiscordRoles.validId(guild) || !news.isEmpty() && !DiscordRoles.validId(news)) {
            System.out.println("YIN_DISCORD_SERVIDOR ou YIN_DISCORD_NOVIDADES_CANAL não é um ID; bot desligado.");
            return null;
        }
        DiscordBot bot = new DiscordBot(token, hub, guild.isEmpty() ? DEFAULT_GUILD : guild, news,
                new File(data, "discord-bot.txt"));
        bot.gateway.start();
        Thread thread = new Thread(bot::backgroundLoop, "Yin - Discord novidades");
        thread.setDaemon(true);
        thread.start();
        return bot;
    }

    private static String env(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value.trim();
    }

    // ---------- Versões e status ----------

    private void backgroundLoop() {
        long nextRelease = 0;
        int step = 0;
        // shortcut: o pico do dia recomeça quando o servidor reinicia; gravar em disco se isso incomodar.
        int peak = 0;
        LocalDate day = null;
        while (true) {
            if (System.currentTimeMillis() >= nextRelease) {
                nextRelease = System.currentTimeMillis() + RELEASE_MILLIS;
                checkRelease();
            }
            LocalDate today = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
            int online = hub.onlineCount();
            peak = today.equals(day) ? Math.max(peak, online) : online;
            day = today;
            JsonObject release = latest;
            gateway.activity(presence(step++, online, peak, release == null ? null : version(release)));
            DiscordRest.sleep(ROTATE_MILLIS);
        }
    }

    /** O status da vez: os jogadores online um sim, um não, e entre eles o resto. */
    static String presence(int step, int online, int peak, String version) {
        if (step % 2 == 0) {
            return online == 0 ? "💤 Ninguém online agora" : "🟢 " + players(online) + " online";
        }
        List<String> extras = new ArrayList<String>();
        if (peak > online) {
            extras.add("📈 Pico de hoje: " + players(peak));
        }
        if (version != null) {
            extras.add("🚀 Versão " + version + " disponível");
        }
        extras.add("📥 Baixe com /download");
        extras.add("🔗 Ligue sua conta com /vincular");
        return extras.get(step / 2 % extras.size());
    }

    private static String players(int count) {
        return count + (count == 1 ? " jogador" : " jogadores");
    }

    private void checkRelease() {
        try {
            DiscordRest.Response response = DiscordRest.open("GET",
                    "https://api.github.com/repos/" + REPO + "/releases/latest", null);
            if (!response.ok()) {
                return;
            }
            JsonObject release = response.json().getAsJsonObject();
            latest = release;
            String tag = Wire.text(release, "tag_name");
            String known = state.exists() ? new String(Files.readAllBytes(state.toPath()), Wire.UTF_8).trim() : "";
            if (tag.isEmpty() || tag.equals(known)) {
                return;
            }
            // Primeira vez: só guarda a versão atual, sem anunciar o passado.
            if (!known.isEmpty() && !newsChannel.isEmpty()) {
                announce(release);
            }
            Files.write(state.toPath(), tag.getBytes(Wire.UTF_8));
        } catch (IOException | RuntimeException e) {
            System.out.println("Discord (novidades): " + e.getMessage());
        }
    }

    private void announce(JsonObject release) throws IOException {
        JsonObject embed = embed("🚀 " + Wire.text(release, "name"), notes(release));
        embed.addProperty("url", Wire.text(release, "html_url"));
        field(embed, "Baixar", "[YinLauncher-Instalador.exe](" + INSTALLER + ") · [todos os arquivos]("
                + Wire.text(release, "html_url") + ")", false);
        JsonObject body = new JsonObject();
        body.addProperty("content", "Nova versão do **Yin Client** disponível!");
        body.add("embeds", list(embed));
        DiscordRest.Response sent = rest.discord("POST", "/channels/" + newsChannel + "/messages", body.toString());
        System.out.println(sent.ok() ? "Discord: versão " + version(release) + " anunciada."
                : "Discord: anúncio recusado (" + sent.status + "); o bot precisa enviar mensagens no canal.");
    }

    /** Notas da versão, sem a tabela de arquivos (o Discord não mostra tabelas). */
    private static String notes(JsonObject release) {
        String body = SECTION.matcher(Wire.text(release, "body")).replaceAll("").trim();
        if (body.isEmpty()) {
            return "Confira as novidades no GitHub.";
        }
        return body.length() > 3500 ? body.substring(0, 3500) + "…" : body;
    }

    private static String version(JsonObject release) {
        String tag = Wire.text(release, "tag_name");
        return tag.startsWith("v") ? tag.substring(1) : tag;
    }

    // ---------- Comandos de barra ----------

    @Override
    public void ready(String applicationId) {
        this.applicationId = applicationId;
        if (!registered) {
            try {
                DiscordRest.Response response = rest.discord("PUT",
                        "/applications/" + applicationId + "/guilds/" + guild + "/commands", commands().toString());
                registered = response.ok();
                System.out.println(registered ? "Discord: comandos de barra registrados."
                        : "Discord: comandos recusados (" + response.status + "): convide o bot com o escopo "
                        + "applications.commands.");
            } catch (IOException e) {
                System.out.println("Discord (comandos): " + e.getMessage());
            }
        }
    }

    private static JsonArray commands() {
        JsonArray all = new JsonArray();
        all.add(command("status", "Estado do Yin Client e jogadores online", null));
        all.add(command("versao", "Versão mais recente do Yin Client", null));
        all.add(command("download", "Onde baixar o Yin Client", null));
        all.add(command("ajuda", "Comandos do bot do Yin", null));
        JsonObject link = command("vincular", "Vincula sua conta do Discord ao seu nick do Yin", null);
        option(link, 3, "codigo", "Código de 6 dígitos que o /vincular do jogo mostrou", true);
        all.add(link);
        JsonObject profile = command("perfil", "Nick do Yin vinculado a um membro", null);
        option(profile, 6, "membro", "Membro do Discord (padrão: você)", false);
        all.add(profile);
        JsonObject mute = command("mute", "Silencia um nick no chat do Yin", MODERATE);
        option(mute, 3, "nick", "Nick no Yin", true);
        option(mute, 3, "tempo", "Duração, ex.: 10m, 2h, 1d", true);
        option(mute, 3, "motivo", "Motivo", false);
        all.add(mute);
        JsonObject ban = command("ban", "Bane um nick do chat do Yin", MODERATE);
        option(ban, 3, "nick", "Nick no Yin", true);
        option(ban, 3, "motivo", "Motivo", false);
        all.add(ban);
        JsonObject warn = command("warn", "Avisa um nick no chat do Yin", MODERATE);
        option(warn, 3, "nick", "Nick no Yin", true);
        option(warn, 3, "motivo", "Motivo", false);
        all.add(warn);
        JsonObject unmute = command("unmute", "Tira o silêncio de um nick", MODERATE);
        option(unmute, 3, "nick", "Nick no Yin", true);
        all.add(unmute);
        JsonObject unban = command("unban", "Desbane um nick do chat do Yin", MODERATE);
        option(unban, 3, "nick", "Nick no Yin", true);
        all.add(unban);
        all.add(command("punicoes", "Punições em vigor no chat do Yin", MODERATE));
        return all;
    }

    private static JsonObject command(String name, String description, String permission) {
        JsonObject command = new JsonObject();
        command.addProperty("name", name);
        command.addProperty("description", description);
        command.addProperty("type", 1);
        if (permission != null) {
            command.addProperty("default_member_permissions", permission);
        }
        command.add("options", new JsonArray());
        return command;
    }

    private static void option(JsonObject command, int type, String name, String description, boolean required) {
        JsonObject option = new JsonObject();
        option.addProperty("type", type);
        option.addProperty("name", name);
        option.addProperty("description", description);
        option.addProperty("required", required);
        command.getAsJsonArray("options").add(option);
    }

    @Override
    public void interaction(JsonObject interaction) {
        if (!"2".equals(Wire.text(interaction, "type"))) {
            return;
        }
        // Atende fora da thread do gateway, que não pode parar de ler.
        Thread thread = new Thread(() -> answer(interaction), "Yin - Discord comando");
        thread.setDaemon(true);
        thread.start();
    }

    private void answer(JsonObject interaction) {
        JsonObject reply;
        try {
            reply = guild.equals(Wire.text(interaction, "guild_id")) ? handle(interaction)
                    : text("O bot do Yin funciona só no servidor da comunidade.", true);
        } catch (IOException | RuntimeException e) {
            reply = text("Não foi possível: " + e.getMessage(), true);
        }
        JsonObject body = new JsonObject();
        body.addProperty("type", 4);
        body.add("data", reply);
        try {
            DiscordRest.open("POST", DiscordRest.API + "/interactions/" + Wire.text(interaction, "id") + "/"
                    + Wire.text(interaction, "token") + "/callback", body.toString());
        } catch (IOException e) {
            System.out.println("Discord (resposta): " + e.getMessage());
        }
    }

    private JsonObject handle(JsonObject interaction) throws IOException {
        JsonObject data = interaction.getAsJsonObject("data");
        String name = Wire.text(data, "name");
        JsonObject user = interaction.getAsJsonObject("member").getAsJsonObject("user");
        String userId = Wire.text(user, "id");
        switch (name) {
            case "status":
                return status();
            case "versao":
                return versionReply();
            case "download":
                return download();
            case "ajuda":
                return help();
            case "vincular": {
                String shown = Wire.text(user, "global_name").isEmpty() ? Wire.text(user, "username")
                        : Wire.text(user, "global_name");
                String nick = hub.confirmLink(arg(data, "codigo").trim(), userId, shown);
                return nick == null ? text("Código inválido ou vencido. Use `/vincular` no chat do Yin para gerar outro.", true)
                        : text("🔗 Conta vinculada ao nick **" + escape(nick) + "**. Punições valem nos dois lados.", true);
            }
            case "perfil": {
                String target = arg(data, "membro").isEmpty() ? userId : arg(data, "membro");
                String nick = hub.nickOfDiscord(target);
                if (nick == null) {
                    return text("<@" + target + "> não vinculou um nick. No jogo, use `/vincular` no chat do Yin e "
                            + "depois `/vincular` aqui com o código.", true);
                }
                JsonObject embed = embed("Perfil no Yin", "<@" + target + "> · **" + escape(nick) + "**");
                embed.add("thumbnail", url("https://mc-heads.net/avatar/" + nick + "/128"));
                field(embed, "Chat do Yin", escape(hub.standing(nick)), false);
                return embeds(embed, true);
            }
            case "mute":
                return moderate(userId, "!mute " + arg(data, "nick") + " " + arg(data, "tempo") + " " + arg(data, "motivo"));
            case "ban":
            case "warn":
                return moderate(userId, "!" + name + " " + arg(data, "nick") + " " + arg(data, "motivo"));
            case "unmute":
            case "unban":
                return moderate(userId, "!" + name + " " + arg(data, "nick"));
            case "punicoes":
                if (!staff(userId)) {
                    return text(NOT_STAFF, true);
                }
                return text("```\n" + cut(hub.describe(), 1800) + "\n```", true);
            default:
                return text("Comando desconhecido.", true);
        }
    }

    private static final String NOT_STAFF = "Só a equipe do Yin com nick vinculado pode usar isso.";

    private boolean staff(String userId) {
        return hub.isStaffDiscord(userId);
    }

    private JsonObject moderate(String userId, String line) throws IOException {
        String answer = hub.commandFromDiscord(userId, line.trim());
        return answer == null ? text(NOT_STAFF, true) : text(answer.replaceAll("\u00a7.", ""), false);
    }

    private JsonObject status() {
        JsonObject release = latest;
        int online = hub.onlineCount();
        JsonObject embed = embed("Yin Client", "🟢 Servidor do client online.");
        field(embed, "Jogadores no chat", Integer.toString(online), true);
        field(embed, "Versão atual", release == null ? "—" : "[" + version(release) + "](" + Wire.text(release, "html_url") + ")", true);
        return embeds(embed, false);
    }

    private JsonObject versionReply() {
        JsonObject release = latest;
        if (release == null) {
            return text("Versões em " + RELEASES, false);
        }
        JsonObject embed = embed(Wire.text(release, "name"), notes(release));
        embed.addProperty("url", Wire.text(release, "html_url"));
        return embeds(embed, false);
    }

    private static JsonObject download() {
        JsonObject embed = embed("Baixar o Yin Client", "**Recomendado:** [YinLauncher-Instalador.exe](" + INSTALLER
                + ") — instala o Yin Launcher, que baixa o jogo, o Java e o client sozinho (1.8.9 até 26.4).\n\n"
                + "Outros arquivos: [página de versões](" + RELEASES + "/latest)");
        return embeds(embed, false);
    }

    private static JsonObject help() {
        return embeds(embed("Comandos do Yin", "`/status` · `/versao` · `/download` · `/perfil`\n"
                + "`/vincular <código>` — no jogo, use `/vincular` no chat do Yin para receber o código.\n\n"
                + "**Equipe:** `/mute` · `/unmute` · `/ban` · `/unban` · `/warn` · `/punicoes`"), true);
    }

    // ---------- Montagem das respostas ----------

    private static String arg(JsonObject data, String name) {
        JsonElement options = data.get("options");
        if (options != null && options.isJsonArray()) {
            for (JsonElement element : options.getAsJsonArray()) {
                JsonObject option = element.getAsJsonObject();
                if (name.equals(Wire.text(option, "name"))) {
                    return Wire.text(option, "value");
                }
            }
        }
        return "";
    }

    private static JsonObject text(String content, boolean ephemeral) {
        JsonObject data = new JsonObject();
        data.addProperty("content", cut(content, 1900));
        return finish(data, ephemeral);
    }

    private static JsonObject embeds(JsonObject embed, boolean ephemeral) {
        JsonObject data = new JsonObject();
        data.add("embeds", list(embed));
        return finish(data, ephemeral);
    }

    private static JsonObject finish(JsonObject data, boolean ephemeral) {
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new JsonArray());
        data.add("allowed_mentions", mentions);
        if (ephemeral) {
            data.addProperty("flags", EPHEMERAL);
        }
        return data;
    }

    private static JsonObject embed(String title, String description) {
        JsonObject embed = new JsonObject();
        embed.addProperty("title", cut(title, 250));
        embed.addProperty("description", cut(description, 4000));
        embed.addProperty("color", COLOR);
        return embed;
    }

    private static void field(JsonObject embed, String name, String value, boolean inline) {
        if (!embed.has("fields")) {
            embed.add("fields", new JsonArray());
        }
        JsonObject field = new JsonObject();
        field.addProperty("name", name);
        field.addProperty("value", cut(value, 1000));
        field.addProperty("inline", inline);
        embed.getAsJsonArray("fields").add(field);
    }

    private static JsonObject url(String address) {
        JsonObject object = new JsonObject();
        object.addProperty("url", address);
        return object;
    }

    private static JsonArray list(JsonObject item) {
        JsonArray array = new JsonArray();
        array.add(item);
        return array;
    }

    private static String escape(String text) {
        return text.replaceAll("([*_`~|>\\\\])", "\\\\$1");
    }

    private static String cut(String text, int max) {
        return text.length() > max ? text.substring(0, max) : text;
    }
}
