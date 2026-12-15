package com.yinclient.staff.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chat do Yin, igual nas duas edições: as abas Global e Staff, separadas do chat do servidor de
 * jogo. As mensagens passam pelo servidor do client ({@link StaffService}); a tela de cada edição
 * só desenha {@link #lines} e manda o que foi digitado em {@link #submit}. Tudo roda na thread do jogo.
 */
public final class GlobalChat {

    /** O que depende de cada edição do jogo. */
    public interface View {
        /** Alguém escreveu o nick do jogador. */
        void mentioned();

        String playerName();

        /** Símbolo do cargo que a fonte da edição sabe desenhar; vazio para nenhum. */
        String icon(Role role);
    }

    public static final String GLOBAL = "global";
    public static final String STAFF = ChatText.STAFF;

    /** Uma linha de uma aba. {@code user} é o nick verdadeiro de quem falou, para os botões. */
    public static final class Line {
        public final String text;
        public final String user;

        Line(String text, String user) {
            this.text = text;
            this.user = user;
        }
    }

    /** Botão de moderação. Com {@code fill}, o comando vai para a caixa de texto em vez de rodar. */
    public static final class Action {
        public final String label;
        public final String command;
        public final boolean fill;

        Action(String label, String command, boolean fill) {
            this.label = label;
            this.command = command;
            this.fill = fill;
        }
    }

    private static final int MAX_LINES = 200;

    private final StaffService staff;
    private final View view;
    private final List<Line> global = new ArrayList<Line>();
    private final List<Line> staffLines = new ArrayList<Line>();
    private boolean enabled;
    private boolean ready;
    private boolean joined;
    private boolean staffJoined;
    private int readySession;
    private int online;
    private int unreadGlobal;
    private int unreadStaff;
    /** Aba aberta agora, ou {@code null} com as abas fechadas. */
    private String viewing;
    private boolean offline;

    public GlobalChat(StaffService staff, View view) {
        this.staff = staff;
        this.view = view;
        staff.onChatPackets(this::receive);
    }

    /** Aplica as opções do módulo; chamado todo tick. */
    public void configure(boolean on) {
        if (on != enabled) {
            enabled = on;
            ready = false;
            joined = false;
            staffJoined = false;
            staff.setChat(on);
        }
    }

    /** Chamado todo tick, depois do {@link StaffService#tick}: percebe a conexão perdida. */
    public void tick() {
        if (ready && staff.session() != readySession) {
            ready = false;
            joined = false;
            staffJoined = false;
        }
        if (staffJoined && !isStaff()) {
            staffJoined = false;
        }
        if (ready && STAFF.equals(viewing) && isStaff() && !staffJoined) {
            staffJoined = true;
            staff.send(Wire.packet("chat_join", "ch", STAFF));
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isStaff() {
        return role().isStaff();
    }

    public Role role() {
        StaffService.Member self = staff.getSelf();
        return self == null ? Role.MEMBRO : self.role;
    }

    /** Texto curto para o HUD. */
    public String status() {
        if (!enabled) {
            return "desligado";
        }
        if (!ready) {
            return "conectando...";
        }
        String text = online + " online";
        if (unreadGlobal > 0) {
            text += " · " + unreadGlobal + " nova" + (unreadGlobal == 1 ? "" : "s");
        }
        if (unreadStaff > 0) {
            text += " · staff " + unreadStaff;
        }
        return text;
    }

    public List<Line> lines(String tab) {
        return Collections.unmodifiableList(STAFF.equals(tab) ? staffLines : global);
    }

    public int unread(String tab) {
        return STAFF.equals(tab) ? unreadStaff : unreadGlobal;
    }

    /** A tela avisa qual aba está aberta ({@code null} ao fechar), para zerar as não lidas. */
    public void viewing(String tab) {
        viewing = tab;
        if (GLOBAL.equals(tab)) {
            unreadGlobal = 0;
        } else if (STAFF.equals(tab)) {
            unreadStaff = 0;
        }
    }

    /** Botões para quem falou, conforme o cargo de quem vê. */
    public List<Action> actions(String target) {
        List<Action> list = new ArrayList<Action>();
        String me = view.playerName();
        if (target == null || target.equalsIgnoreCase(me)) {
            return list;
        }
        Role role = role();
        if (role.compareTo(Role.AJUDANTE) >= 0) {
            list.add(new Action("Avisar", "/warn " + target, false));
        }
        if (role.compareTo(Role.MODERADOR) >= 0) {
            list.add(new Action("Silenciar 10m", "/mute " + target + " 10m", false));
            list.add(new Action("Silenciar 1h", "/mute " + target + " 1h", false));
            list.add(new Action("Liberar voz", "/unmute " + target, false));
            list.add(new Action("Banir", "/ban " + target + " ", true));
            list.add(new Action("Mudar nick", "/nick " + target + " ", true));
        }
        if (role == Role.DONO) {
            list.add(new Action("Promover", "/promover " + target + " ", true));
        }
        list.add(new Action("Denunciar", "/report " + target + " ", true));
        return list;
    }

    // ---------- O que foi digitado numa aba ----------

    public void submit(String tab, String message) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            return;
        }
        if (!enabled) {
            note(tab, "Ligue o módulo Global Chat para usar o chat do Yin.");
            return;
        }
        if (!text.startsWith("/")) {
            send(tab, text);
            return;
        }
        String[] words = text.split("\\s+");
        String command = words[0].substring(1).toLowerCase(Locale.ROOT);
        String first = words.length > 1 ? words[1] : "";
        if (command.equals("ajuda") || command.equals("help") || command.equals("?")) {
            help(tab);
        } else if (!ready) {
            note(tab, "Ainda conectando ao chat do Yin...");
        } else if (command.equals("online")) {
            staff.send(Wire.packet("chat_online"));
        } else if (command.equals("ver")) {
            preview(tab, join(words, 1));
        } else if (command.equals("report") || command.equals("denunciar")) {
            if (words.length < 3) {
                note(tab, "Uso: /report <nick> <motivo>");
            } else {
                JsonObject packet = Wire.packet("chat_report", "user", first);
                packet.addProperty("reason", join(words, 2));
                staff.send(packet);
            }
        } else if (command.equals("logs")) {
            staff.send(Wire.packet("chat_logs"));
        } else if (command.equals("nick")) {
            JsonObject packet = Wire.packet("chat_nick", "user", words.length > 2 ? first : "");
            packet.addProperty("nick", words.length > 2 ? words[2] : first);
            staff.send(packet);
        } else if (command.equals("promover") || command.equals("rebaixar")) {
            JsonObject packet = Wire.packet(command.equals("promover") ? "chat_promote" : "chat_demote", "user", first);
            packet.addProperty("role", words.length > 2 ? words[2] : "");
            staff.send(packet);
        } else {
            String action = action(command);
            if (action == null) {
                note(tab, "Comando desconhecido. §f/ajuda§7 mostra os comandos.");
            } else {
                moderate(tab, action, words);
            }
        }
    }

    private static String action(String command) {
        if (command.equals("mute") || command.equals("silenciar")) {
            return "mute";
        } else if (command.equals("unmute") || command.equals("dessilenciar")) {
            return "unmute";
        } else if (command.equals("ban") || command.equals("banir")) {
            return "ban";
        } else if (command.equals("unban") || command.equals("desbanir")) {
            return "unban";
        } else if (command.equals("warn") || command.equals("avisar")) {
            return "warn";
        } else if (command.equals("clear") || command.equals("limpar")) {
            return "clear";
        }
        return null;
    }

    private void moderate(String tab, String action, String[] words) {
        JsonObject packet = Wire.packet("chat_mod", "action", action);
        if ("clear".equals(action)) {
            packet.addProperty("ch", words.length > 1 ? words[1] : tab);
        } else if (words.length < 2 || "mute".equals(action) && words.length < 3) {
            note(tab, "Uso: " + usage(action));
            return;
        } else {
            packet.addProperty("user", words[1]);
            int reasonFrom = 2;
            if ("mute".equals(action)) {
                packet.addProperty("time", words[2]);
                reasonFrom = 3;
            }
            packet.addProperty("reason", join(words, reasonFrom));
        }
        staff.send(packet);
    }

    private static String usage(String action) {
        if ("mute".equals(action)) {
            return "/mute <nick> <tempo: 30s, 10m, 2h, 1d> [motivo]";
        }
        return "/" + action + " <nick>" + (action.startsWith("un") ? "" : " [motivo]");
    }

    private void send(String tab, String text) {
        if (!ready || !joined) {
            note(tab, "Ainda conectando ao chat do Yin...");
            return;
        }
        if (STAFF.equals(tab) && !isStaff()) {
            note(tab, "A aba Staff é só da equipe.");
            return;
        }
        String clean = ChatText.sanitize(text);
        if (ChatText.visible(clean).length() > ChatText.MAX_VISIBLE) {
            note(tab, "Mensagem longa demais (máximo " + ChatText.MAX_VISIBLE + " caracteres, sem contar as cores).");
            return;
        }
        if (!clean.isEmpty()) {
            JsonObject packet = Wire.packet("chat_send", "text", clean);
            packet.addProperty("ch", STAFF.equals(tab) ? STAFF : GLOBAL);
            staff.send(packet);
        }
    }

    private void preview(String tab, String text) {
        if (text.isEmpty()) {
            note(tab, "Uso: /ver <texto com &a, &l ou #FF5733>");
            return;
        }
        StaffService.Member self = staff.getSelf();
        String clean = ChatText.sanitize(text);
        add(tab, new Line("§8(prévia, " + ChatText.visible(clean).length() + "/" + ChatText.MAX_VISIBLE + ") §r"
                + format(view.playerName(), "", role(), self == null ? "" : self.tag, clean, offline), null), false);
    }

    // ---------- Pacotes do servidor ----------

    private void receive(JsonObject packet) {
        String type = Wire.text(packet, "t");
        String tab = STAFF.equals(Wire.text(packet, "ch")) ? STAFF : GLOBAL;
        if ("chat_ready".equals(type)) {
            boolean first = !ready;
            ready = true;
            staffJoined = false;
            offline = "1".equals(Wire.text(packet, "off"));
            readySession = staff.session();
            staff.send(Wire.packet("chat_join", "ch", GLOBAL));
            if (first && offline) {
                note(GLOBAL, "Conta pirata: seu nick aparece como §8~§7" + view.playerName() + " para os outros.");
            }
        } else if ("chat_history".equals(type)) {
            List<Line> target = STAFF.equals(tab) ? staffLines : global;
            target.clear();
            if (GLOBAL.equals(tab)) {
                joined = true;
            }
            for (JsonElement element : array(packet)) {
                if (element.isJsonObject()) {
                    JsonObject old = element.getAsJsonObject();
                    if ("chat_announce".equals(Wire.text(old, "t"))) {
                        announce(old, false);
                    } else {
                        message(old, false);
                    }
                }
            }
        } else if ("chat_msg".equals(type)) {
            message(packet, true);
        } else if ("chat_announce".equals(type)) {
            announce(packet, true);
        } else if ("chat_online".equals(type)) {
            online(packet);
        } else if ("chat_note".equals(type)) {
            // Avisos vêm do próprio servidor do client e podem ter cores.
            String note = Wire.text(packet, "text").replaceAll("\\p{Cntrl}", "");
            note(packet.has("ch") ? tab : current(), note.length() > 300 ? note.substring(0, 300) : note);
        } else if ("chat_clear".equals(type)) {
            List<Line> target = STAFF.equals(tab) ? staffLines : global;
            target.clear();
            note(tab, "O chat foi limpo por " + Wire.clean(Wire.text(packet, "by"), 16) + ".");
        } else if ("chat_logs".equals(type)) {
            note(current(), "Últimas ações de moderação:");
            for (JsonElement element : array(packet)) {
                add(current(), new Line("§8- §7" + Wire.clean(element.getAsString(), 300), null), false);
            }
        }
    }

    private String current() {
        return viewing == null ? GLOBAL : viewing;
    }

    private void message(JsonObject packet, boolean live) {
        String user = Wire.text(packet, "user");
        if (!Wire.validName(user)) {
            return;
        }
        String tab = STAFF.equals(Wire.text(packet, "ch")) ? STAFF : GLOBAL;
        String real = Wire.text(packet, "real");
        Role role = Role.parse(Wire.text(packet, "role"));
        String text = ChatText.sanitize(Wire.text(packet, "text"));
        add(tab, new Line(format(user, Wire.validName(real) ? real : "", role,
                Wire.clean(Wire.text(packet, "tag"), Wire.TAG_LENGTH), text, "1".equals(Wire.text(packet, "off"))),
                Wire.validName(real) ? real : user), live);
        String me = view.playerName();
        if (live && me != null && !me.equalsIgnoreCase(user) && !me.equalsIgnoreCase(real) && mentions(text, me)) {
            view.mentioned();
        }
    }

    /** Promoção: três linhas no Global, como o anúncio de VIP dos servidores, sem título na tela. */
    private void announce(JsonObject packet, boolean live) {
        String user = Wire.text(packet, "user");
        Role role = Role.parse(Wire.text(packet, "role"));
        if (!Wire.validName(user) || !role.isStaff()) {
            return;
        }
        String icon = view.icon(role);
        add(GLOBAL, new Line("§6§m                    §r §e§l✦ PROMOÇÃO ✦ §6§m                    ", null), live);
        add(GLOBAL, new Line("  §f§l" + user + " §7agora é " + (icon.isEmpty() ? "" : "§" + role.color() + icon + " ")
                + role.tag("") + " §7da equipe do Yin!", user), false);
        add(GLOBAL, new Line("  §7Parabéns, §" + role.color() + user + "§7! §e✦", null), false);
        if (live) {
            view.mentioned();
        }
    }

    private void online(JsonObject packet) {
        List<String> names = new ArrayList<String>();
        for (JsonElement element : array(packet)) {
            String name = element.isJsonPrimitive() ? element.getAsString() : "";
            names.add(name.startsWith("~") ? "§8~§f" + name.substring(1) : name);
        }
        try {
            online = Integer.parseInt(Wire.text(packet, "total"));
        } catch (NumberFormatException e) {
            online = names.size();
        }
        StringBuilder line = new StringBuilder("§7Online (" + online + "): §f");
        for (int i = 0; i < names.size(); i++) {
            line.append(i == 0 ? "" : "§7, §f").append(Wire.clean(names.get(i), 40));
        }
        if (online > names.size()) {
            line.append("§7 e mais ").append(online - names.size());
        }
        if (joined) {
            add(current(), new Line(line.toString(), null), false);
        }
    }

    private void note(String tab, String text) {
        add(tab, new Line("§d✦ §7" + text, null), false);
    }

    private void add(String tab, Line line, boolean live) {
        List<Line> target = STAFF.equals(tab) ? staffLines : global;
        target.add(line);
        while (target.size() > MAX_LINES) {
            target.remove(0);
        }
        if (live && !tab.equals(viewing)) {
            if (STAFF.equals(tab)) {
                unreadStaff++;
            } else {
                unreadGlobal++;
            }
        }
    }

    // ---------- Desenho ----------

    /**
     * {@code <ícone> [CARGO] nick: mensagem}, com o cargo na cor dele. Conta pirata aparece como
     * {@code ~nick}; quem está com outro nick mostra o verdadeiro entre parênteses para a equipe.
     */
    String format(String user, String real, Role role, String tag, String text, boolean pirate) {
        StringBuilder line = new StringBuilder();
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
        if (!real.isEmpty() && !real.equalsIgnoreCase(user)) {
            line.append(" §8(").append(real).append(')');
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

    private void help(String tab) {
        note(tab, "§d§lChat do Yin§r §7- clique numa mensagem para ver as ações");
        help(tab, "/online", "quem está no Global");
        help(tab, "/ver <texto>", "prévia das cores (&a, &l, #FF5733)");
        help(tab, "/report <nick> <motivo>", "denuncia à equipe");
        Role role = role();
        if (!role.isStaff()) {
            return;
        }
        help(tab, "/warn <nick> [motivo]", "aviso; 3 avisos silenciam por 1h");
        help(tab, "/nick <novo>", "disfarce no Global, sem cargo (/nick off desfaz)");
        if (role.compareTo(Role.MODERADOR) >= 0) {
            help(tab, "/nick <jogador> <novo|off>", "troca o nick de alguém");
            help(tab, "/mute <nick> <tempo> [motivo]", "silencia (30s, 10m, 2h, 1d)");
            help(tab, "/unmute <nick>", "devolve a voz");
            help(tab, "/ban <nick> [motivo]", "bane do chat do Yin");
            help(tab, "/unban <nick>", "retira o banimento");
            help(tab, "/logs", "últimas ações de moderação");
        }
        if (role.compareTo(Role.DESENVOLVEDOR) >= 0) {
            help(tab, "/clear [global|staff]", "apaga o histórico");
        }
        if (role == Role.DONO) {
            help(tab, "/promover <nick> <cargo>", "ajudante, moderador ou desenvolvedor");
            help(tab, "/rebaixar <nick> [cargo]", "sem cargo tira da equipe");
        }
    }

    private void help(String tab, String command, String text) {
        add(tab, new Line("  §e" + command + " §7- " + text, null), false);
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
