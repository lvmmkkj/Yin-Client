package com.yinclient.staff.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chat global do Yin, igual nas duas edições: comandos {@code /yc...}, canais e o desenho das
 * mensagens com o cargo de quem é da equipe. As mensagens passam pelo servidor do client
 * ({@link StaffService}), nunca pelo servidor de jogo. Tudo roda na thread do jogo.
 */
public final class GlobalChat {

    /** O que depende de cada edição do jogo. */
    public interface View {
        /** Mostra uma linha no chat; usa {@code §} e a marca {@code §#RRGGBB}. */
        void show(String text);

        /** Alguém escreveu o nick do jogador. */
        void mentioned();

        String playerName();

        /** Símbolo do cargo que a fonte da edição sabe desenhar; vazio para nenhum. */
        String icon(Role role);
    }

    private static final String PREFIX = "§8[§dYin Chat§8] §r";
    private static final String[] COMMANDS = {"/yc", "/yccanal", "/yconline", "/ycver", "/ycstaff", "/ycsair",
            "/ycmute", "/ycunmute", "/ycban", "/ycunban", "/ycwarn", "/ycclear", "/ycreport", "/yclogs", "/ycajuda"};

    private final StaffService staff;
    private final View view;
    private boolean enabled;
    private boolean ready;
    /** Dentro de um canal (recebeu o histórico dele). */
    private boolean joined;
    /** Sessão com o servidor em que a conta foi confirmada. */
    private int readySession;
    /** Mensagens sem barra vão para o chat global. */
    private boolean routing;
    private String channel = "global";
    private String defaultChannel = "global";
    /** Canal anterior ao {@code /ycstaff on}. */
    private String beforeStaff;
    private int online;
    /** Entrou como conta pirata: o nick aparece com {@code ~} para os outros. */
    private boolean offline;

    public GlobalChat(StaffService staff, View view) {
        this.staff = staff;
        this.view = view;
        staff.onChatPackets(this::receive);
    }

    /** Aplica as opções do módulo; chamado todo tick. */
    public void configure(boolean on, String defaultName) {
        String wanted = ChatText.channel(defaultName);
        if (wanted != null && !wanted.equals(defaultChannel)) {
            defaultChannel = wanted;
            if (!ready) {
                channel = wanted;
            }
        }
        if (on != enabled) {
            enabled = on;
            ready = false;
            if (!on) {
                routing = false;
            } else {
                channel = defaultChannel;
            }
            staff.setChat(on);
        }
    }

    /** Chamado todo tick, depois do {@link StaffService#tick}: percebe a conexão perdida. */
    public void tick() {
        if (ready && staff.session() != readySession) {
            ready = false;
            joined = false;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Texto curto para o HUD: canal e quantos estão nele. */
    public String status() {
        if (!enabled) {
            return "desligado";
        }
        if (!ready) {
            return "conectando...";
        }
        if (!joined) {
            return "fora dos canais";
        }
        return "#" + ChatText.label(channel) + " · " + online + " online" + (routing ? " · ativo" : "");
    }

    /** Verdadeiro para qualquer comando do chat global; não vão ao histórico nem ao servidor de jogo. */
    public static boolean isCommand(String message) {
        return command(message) != null;
    }

    private static String command(String message) {
        if (message == null) {
            return null;
        }
        String text = message.trim();
        int space = text.indexOf(' ');
        String first = (space < 0 ? text : text.substring(0, space)).toLowerCase(Locale.ROOT);
        for (String command : COMMANDS) {
            if (command.equals(first)) {
                return command;
            }
        }
        return null;
    }

    /**
     * Trata o que o jogador digitou.
     *
     * @return verdadeiro se a mensagem era do chat global e não deve ir ao servidor de jogo
     */
    public boolean handle(String message) {
        String command = command(message);
        if (command == null) {
            if (routing && enabled && message != null && !message.trim().startsWith("/")) {
                send(message.trim());
                return true;
            }
            return false;
        }
        String argument = message.trim().substring(command.length()).trim();
        String[] words = argument.isEmpty() ? new String[0] : argument.split("\\s+");
        if (command.equals("/ycajuda")) {
            help();
            return true;
        }
        if (!enabled) {
            if (command.equals("/yc")) {
                say("O chat global está desligado. Ligue o módulo §fGlobal Chat§7 no menu.");
            } else {
                say("Ligue o módulo §fGlobal Chat§7 no menu para usar o chat global.");
            }
            return true;
        }
        if (command.equals("/yc")) {
            if (argument.isEmpty()) {
                routing = !routing;
                say(routing ? "Suas mensagens agora vão para §d#" + ChatText.label(channel)
                        + "§7. Digite §f/yc§7 de novo para voltar ao chat do servidor."
                        : "Suas mensagens voltaram para o chat do servidor.");
            } else {
                send(argument);
            }
        } else if (command.equals("/yccanal")) {
            if (words.length == 0) {
                say("Canal atual: §d#" + ChatText.label(channel) + "§7. Canais: " + ChatText.publicChannels());
            } else {
                join(words[0]);
            }
        } else if (command.equals("/yconline")) {
            staff.send(Wire.packet("chat_online"));
        } else if (command.equals("/ycver")) {
            preview(argument);
        } else if (command.equals("/ycstaff")) {
            staffChat(words.length == 0 ? "" : words[0]);
        } else if (command.equals("/ycsair")) {
            routing = false;
            staff.send(Wire.packet("chat_leave"));
            joined = false;
            say("Você saiu do chat global. Use §f/yccanal global§7 para voltar.");
        } else if (command.equals("/yclogs")) {
            staff.send(Wire.packet("chat_logs"));
        } else if (command.equals("/ycreport")) {
            if (words.length < 1) {
                say("Uso: /ycreport <nick> <motivo>");
            } else {
                JsonObject packet = Wire.packet("chat_report", "user", words[0]);
                packet.addProperty("reason", join(words, 1));
                staff.send(packet);
            }
        } else {
            moderate(command.substring(3), words);
        }
        return true;
    }

    private void moderate(String action, String[] words) {
        boolean clear = action.equals("clear");
        boolean mute = action.equals("mute");
        if (words.length < (mute ? 2 : 1)) {
            say("Uso: " + usage(action));
            return;
        }
        JsonObject packet = Wire.packet("chat_mod", "action", action);
        packet.addProperty("user", clear ? "" : words[0]);
        packet.addProperty("ch", clear ? words[0] : "");
        packet.addProperty("time", mute ? words[1] : "");
        packet.addProperty("reason", join(words, mute ? 2 : 1));
        staff.send(packet);
    }

    private static String usage(String action) {
        if (action.equals("mute")) {
            return "/ycmute <nick> <tempo: 30s, 10m, 2h, 1d> [motivo]";
        }
        if (action.equals("clear")) {
            return "/ycclear <canal>";
        }
        return "/yc" + action + " <nick>" + (action.startsWith("un") ? "" : " [motivo]");
    }

    private void staffChat(String option) {
        boolean on = option.equalsIgnoreCase("on") || option.isEmpty() && !ChatText.STAFF.equals(channel);
        if (on) {
            if (!ChatText.STAFF.equals(channel)) {
                beforeStaff = channel;
            }
            join(ChatText.STAFF);
        } else {
            join(beforeStaff == null ? defaultChannel : beforeStaff);
        }
    }

    private void join(String name) {
        String wanted = ChatText.channel(name);
        if (wanted == null) {
            say("Canal desconhecido. Canais: " + ChatText.publicChannels());
            return;
        }
        channel = wanted;
        if (ready) {
            staff.send(Wire.packet("chat_join", "ch", wanted));
        } else {
            say("Conectando ao chat global...");
        }
    }

    private void send(String text) {
        if (!ready) {
            say("Ainda conectando ao chat global...");
            return;
        }
        if (!joined) {
            say("Você não está em nenhum canal. Use §f/yccanal global§7.");
            return;
        }
        String clean = ChatText.sanitize(text);
        if (ChatText.visible(clean).length() > ChatText.MAX_VISIBLE) {
            say("Mensagem longa demais (máximo " + ChatText.MAX_VISIBLE + " caracteres, sem contar as cores).");
            return;
        }
        if (!clean.isEmpty()) {
            staff.send(Wire.packet("chat_send", "text", clean));
        }
    }

    private void preview(String text) {
        if (text.isEmpty()) {
            say("Uso: /ycver <texto com &a, &l ou #FF5733>");
            return;
        }
        StaffService.Member self = staff.getSelf();
        Role role = self == null ? Role.MEMBRO : self.role;
        String clean = ChatText.sanitize(text);
        int length = ChatText.visible(clean).length();
        view.show("§8(prévia, " + length + "/" + ChatText.MAX_VISIBLE + ") §r"
                + format(channel, view.playerName(), role, self == null ? "" : self.tag, clean, offline));
    }

    // ---------- Pacotes do servidor ----------

    private void receive(JsonObject packet) {
        String type = Wire.text(packet, "t");
        if ("chat_ready".equals(type)) {
            boolean first = !ready;
            ready = true;
            offline = "1".equals(Wire.text(packet, "off"));
            readySession = staff.session();
            staff.send(Wire.packet("chat_join", "ch", channel));
            if (first) {
                say("Conectado. §f/yc <mensagem>§7 fala no canal, §f/ycajuda§7 mostra os comandos.");
                if (offline) {
                    say("Conta pirata: seu nick aparece como §8~§7" + view.playerName() + " para os outros.");
                }
            }
        } else if ("chat_history".equals(type)) {
            String from = ChatText.channel(Wire.text(packet, "ch"));
            if (from != null) {
                channel = from;
                joined = true;
                JsonArray list = array(packet);
                view.show("§8§m          §r §d#" + ChatText.label(from) + " §8§m          ");
                for (JsonElement element : list) {
                    if (element.isJsonObject()) {
                        message(element.getAsJsonObject(), false);
                    }
                }
            }
        } else if ("chat_msg".equals(type)) {
            message(packet, true);
        } else if ("chat_online".equals(type)) {
            online(packet);
        } else if ("chat_note".equals(type)) {
            // Avisos vêm do próprio servidor do client e podem ter cores.
            String note = Wire.text(packet, "text").replaceAll("\\p{Cntrl}", "");
            say(note.length() > 300 ? note.substring(0, 300) : note);
        } else if ("chat_clear".equals(type)) {
            view.show(PREFIX + "§7#" + ChatText.label(Wire.text(packet, "ch")) + " foi limpo por "
                    + Wire.clean(Wire.text(packet, "by"), 16) + ".");
        } else if ("chat_logs".equals(type)) {
            view.show(PREFIX + "§7Últimas ações de moderação:");
            for (JsonElement element : array(packet)) {
                view.show("§8- §7" + Wire.clean(element.getAsString(), 300));
            }
        }
    }

    private void message(JsonObject packet, boolean live) {
        String from = ChatText.channel(Wire.text(packet, "ch"));
        String user = Wire.text(packet, "user");
        if (from == null || !Wire.validName(user)) {
            return;
        }
        Role role = Role.parse(Wire.text(packet, "role"));
        String text = ChatText.sanitize(Wire.text(packet, "text"));
        view.show(format(from, user, role, Wire.clean(Wire.text(packet, "tag"), Wire.TAG_LENGTH), text,
                "1".equals(Wire.text(packet, "off"))));
        String me = view.playerName();
        if (live && me != null && !me.equalsIgnoreCase(user) && mentions(text, me)) {
            view.mentioned();
        }
    }

    private void online(JsonObject packet) {
        List<String> names = new ArrayList<String>();
        for (JsonElement element : array(packet)) {
            String name = element.isJsonPrimitive() ? element.getAsString() : "";
            boolean pirate = name.startsWith("~");
            if (Wire.validName(pirate ? name.substring(1) : name)) {
                names.add(pirate ? "§8~§f" + name.substring(1) : name);
            }
        }
        try {
            online = Integer.parseInt(Wire.text(packet, "total"));
        } catch (NumberFormatException e) {
            online = names.size();
        }
        StringBuilder line = new StringBuilder(PREFIX + "§7Online em §d#"
                + ChatText.label(Wire.text(packet, "ch")) + " §7(" + online + "): §f");
        for (int i = 0; i < names.size(); i++) {
            line.append(i == 0 ? "" : "§7, §f").append(names.get(i));
        }
        if (online > names.size()) {
            line.append("§7 e mais ").append(online - names.size());
        }
        view.show(line.toString());
    }

    // ---------- Desenho ----------

    /**
     * {@code [#canal] <ícone> [CARGO] nick: mensagem}, com o cargo na cor dele e os nicks da
     * equipe citados na mensagem destacados do mesmo jeito. Conta pirata aparece como {@code ~nick}.
     */
    String format(String from, String user, Role role, String tag, String text, boolean pirate) {
        StringBuilder line = new StringBuilder();
        char channelColor = ChatText.STAFF.equals(from) ? 'c' : 'd';
        line.append("§8[§").append(channelColor).append('#').append(ChatText.label(from)).append("§8] ");
        if (role.isStaff()) {
            String icon = view.icon(role);
            if (!icon.isEmpty()) {
                line.append('§').append(role.color()).append(icon).append(' ');
            }
            line.append(role.tag(tag)).append(' ');
            line.append('§').append(role.color()).append("§l").append(user);
        } else {
            line.append(pirate ? "§8~§7" : "§7").append(user);
        }
        line.append("§8: §r§f").append(highlight(text));
        return line.toString();
    }

    /** Nicks de membros da equipe online e o do próprio jogador, destacados na mensagem. */
    private String highlight(String text) {
        String result = text;
        for (StaffService.Member member : staff.onlineStaff()) {
            result = mark(result, member.name, "&" + member.role.color() + "&l");
        }
        String me = view.playerName();
        if (me != null && Wire.validName(me) && staff.find(me) == null) {
            result = mark(result, me, "&e&l");
        }
        return ChatText.toLegacy(result);
    }

    private static String mark(String text, String name, String style) {
        Matcher matcher = Pattern.compile("(?i)(?<![A-Za-z0-9_])@?(" + Pattern.quote(name) + ")(?![A-Za-z0-9_])")
                .matcher(text);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(style + "@" + matcher.group(1) + "&r"));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static boolean mentions(String text, String name) {
        return Pattern.compile("(?i)(?<![A-Za-z0-9_])@?" + Pattern.quote(name) + "(?![A-Za-z0-9_])")
                .matcher(ChatText.visible(text)).find();
    }

    private void help() {
        view.show("§d§lYin Chat§r §7- chat global entre servidores");
        view.show(line("/yc <mensagem>", "fala no canal atual"));
        view.show(line("/yc", "liga ou desliga o modo em que todo o chat vai para o global"));
        view.show(line("/yccanal <canal>", ChatText.publicChannels()));
        view.show(line("/yconline", "quem está no canal"));
        view.show(line("/ycver <texto>", "prévia das cores (&a, &l, #FF5733)"));
        view.show(line("/ycreport <nick> <motivo>", "denuncia à equipe"));
        view.show(line("/ycsair", "sai do chat global"));
        StaffService.Member self = staff.getSelf();
        Role role = self == null ? Role.MEMBRO : self.role;
        if (!role.isStaff()) {
            return;
        }
        view.show("§7Equipe " + role.tag("") + "§7:");
        view.show(line("/ycwarn <nick> [motivo]", "aviso; 3 avisos silenciam por 1h"));
        if (role.compareTo(Role.MODERADOR) >= 0) {
            view.show(line("/ycmute <nick> <tempo> [motivo]", "silencia (30s, 10m, 2h, 1d)"));
            view.show(line("/ycunmute <nick>", "devolve a voz"));
            view.show(line("/ycban <nick> [motivo]", "bane do chat global"));
            view.show(line("/ycunban <nick>", "retira o banimento"));
            view.show(line("/ycstaff on|off", "fala no canal privado da equipe"));
            view.show(line("/yclogs", "últimas ações de moderação"));
        }
        if (role.compareTo(Role.DESENVOLVEDOR) >= 0) {
            view.show(line("/ycclear <canal>", "apaga o histórico do canal"));
        }
    }

    private static String line(String command, String text) {
        return "§e" + command + " §7- " + text;
    }

    private void say(String text) {
        view.show(PREFIX + "§7" + text);
    }

    private static JsonArray array(JsonObject packet) {
        JsonElement list = packet.get("list");
        return list != null && list.isJsonArray() ? list.getAsJsonArray() : new JsonArray();
    }

    private static String join(String[] words, int from) {
        StringBuilder result = new StringBuilder();
        for (int i = from; i < words.length; i++) {
            result.append(i == from ? "" : " ").append(words[i]);
        }
        return result.toString();
    }
}
