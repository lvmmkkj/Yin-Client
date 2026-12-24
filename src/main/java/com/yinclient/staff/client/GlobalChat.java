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

    /** Os caracteres que viram o ícone do cargo na tela; na área privada, longe dos dos servidores. */
    public static final char FIRST_ICON = '\uF8E1';

    /** O caractere do ícone de um cargo; membro leva o de quem usa o client. */
    public static String iconOf(Role role) {
        switch (role) {
            case AJUDANTE:
                return String.valueOf(FIRST_ICON);
            case MODERADOR:
                return String.valueOf((char) (FIRST_ICON + 1));
            case DESENVOLVEDOR:
                return String.valueOf((char) (FIRST_ICON + 2));
            case DONO:
                return String.valueOf((char) (FIRST_ICON + 3));
            case GERENTE:
                return String.valueOf((char) (FIRST_ICON + 4));
            default:
                return String.valueOf((char) (FIRST_ICON + 5));
        }
    }

    /** Ninguém escreve um ícone de cargo na própria mensagem. */
    private static String withoutIcons(String text) {
        return text.replaceAll("[\\uF8E1-\\uF8E6]", "");
    }

    public final ChatWindows windows = new ChatWindows(this);

    public static final String GLOBAL = "global";
    public static final String STAFF = ChatText.STAFF;

    /** Uma linha de uma aba. {@code user} é o nick verdadeiro de quem falou, para os botões. */
    public static final class Line {
        public final String text;
        public final String user;
        /** Quando chegou, em milissegundos; zero para avisos do próprio client. */
        public final long at;
        /** Escrita no canal do Discord da comunidade. */
        public final boolean discord;

        Line(String text, String user) {
            this(text, user, 0, false);
        }

        Line(String text, String user, long at, boolean discord) {
            this.text = text;
            this.user = user;
            this.at = at;
            this.discord = discord;
        }
    }

    /**
     * Item do menu de uma mensagem. Com {@code fill}, o comando vai para a caixa de texto em vez de
     * rodar; com {@code copy}, {@code command} é o texto a copiar.
     */
    public static final class Action {
        public final String label;
        public final String command;
        public final boolean fill;
        public final boolean copy;
        /** Punições aparecem em vermelho. */
        public final boolean danger;

        Action(String label, String command, boolean fill) {
            this(label, command, fill, false, false);
        }

        Action(String label, String command, boolean fill, boolean copy, boolean danger) {
            this.label = label;
            this.command = command;
            this.fill = fill;
            this.copy = copy;
            this.danger = danger;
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
    private boolean showDiscord = true;
    /** Nomes dos cargos vindos do servidor; os que faltam usam o padrão. */
    private final java.util.Map<Role, String> roleNames = new java.util.EnumMap<Role, String>(Role.class);
    private boolean showTime;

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

    /** Opções de exibição do módulo; chamado todo tick. */
    public void style(boolean discordMessages, boolean time) {
        showDiscord = discordMessages;
        showTime = time;
    }

    /**
     * As linhas como cada tela deve desenhar: com o horário, se pedido, e sem as do Discord, se
     * escondidas.
     */
    public List<Line> shown(String tab) {
        List<Line> result = new ArrayList<Line>();
        java.text.SimpleDateFormat clock = showTime ? new java.text.SimpleDateFormat("HH:mm") : null;
        for (Line line : lines(tab)) {
            if (line.discord && !showDiscord) {
                continue;
            }
            result.add(clock == null || line.at <= 0 ? line
                    : new Line("§8" + clock.format(new java.util.Date(line.at)) + " §r" + line.text, line.user,
                    line.at, line.discord));
        }
        return result;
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

    /**
     * Menu de uma mensagem, conforme o cargo de quem vê. Toda linha pode ser copiada; as ações sobre
     * o autor só aparecem para mensagens de outra pessoa.
     */
    public List<Action> actions(Line line) {
        List<Action> list = new ArrayList<Action>();
        if (line == null) {
            return list;
        }
        String target = line.user;
        String me = view.playerName();
        if (target != null && !target.equalsIgnoreCase(me)) {
            list.add(new Action("Mencionar", "@" + target + " ", true));
            Role role = role();
            if (role.compareTo(Role.AJUDANTE) >= 0) {
                list.add(new Action("Avisar", "/warn " + target, false, false, true));
            }
            if (role.compareTo(Role.MODERADOR) >= 0) {
                list.add(new Action("Silenciar 10 min", "/mute " + target + " 10m", false, false, true));
                list.add(new Action("Silenciar 1 h", "/mute " + target + " 1h", false, false, true));
                list.add(new Action("Liberar voz", "/unmute " + target, false));
                list.add(new Action("Banir...", "/ban " + target + " ", true, false, true));
                list.add(new Action("Desbanir", "/unban " + target, false));
                list.add(new Action("Mudar nick...", "/nick " + target + " ", true));
            }
            if (role == Role.DONO) {
                list.add(new Action("Promover...", "/promover " + target + " ", true));
            }
            list.add(new Action("Denunciar...", "/report " + target + " ", true));
        }
        String plain = line.text.replaceAll("§#[0-9a-fA-F]{6}", "").replaceAll("§.", "");
        list.add(new Action("Copiar mensagem", plain, false, true, false));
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
        } else if (command.equals("cargonome")) {
            JsonObject packet = Wire.packet("chat_rolename", "role", first);
            packet.addProperty("name", join(words, 2));
            staff.send(packet);
        } else if (command.equals("vincular") || command.equals("link")) {
            staff.send(Wire.packet("chat_link"));
        } else if (command.equals("desvincular") || command.equals("unlink")) {
            staff.send(Wire.packet("chat_unlink"));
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
            names(packet);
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
                    } else if ("chat_discord".equals(Wire.text(old, "t"))) {
                        discord(old, false);
                    } else {
                        message(old, false);
                    }
                }
            }
        } else if ("chat_msg".equals(type)) {
            message(packet, true);
        } else if ("chat_announce".equals(type)) {
            announce(packet, true);
        } else if ("chat_discord".equals(type)) {
            discord(packet, true);
        } else if ("chat_names".equals(type)) {
            names(packet);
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
                Wire.validName(real) ? real : user, time(packet), false), live);
        String me = view.playerName();
        if (live && me != null && !me.equalsIgnoreCase(user) && !me.equalsIgnoreCase(real)
                && (mentions(text, me) || ChatWindows.hasWord(text, windows.words()))) {
            view.mentioned();
        }
    }

    /** Mensagem do canal do Discord da comunidade, trazida pelo servidor do client. */
    private void discord(JsonObject packet, boolean live) {
        String user = Wire.clean(Wire.text(packet, "user"), 32);
        String nick = Wire.text(packet, "nick");
        String text = Wire.clean(Wire.text(packet, "text"), ChatText.MAX_RAW);
        if (user.isEmpty() || text.isEmpty()) {
            return;
        }
        String shown = Wire.validName(nick) && !nick.equalsIgnoreCase(user) ? user + " §8(" + nick + ")" : user;
        add(GLOBAL, new Line("§9Discord §b" + shown + " §8» §f" + ChatText.toLegacy(markWords(text, "&f")), null, time(packet), true), live && showDiscord);
        String me = view.playerName();
        if (live && showDiscord && me != null && (mentions(text, me) || ChatWindows.hasWord(text, windows.words()))) {
            view.mentioned();
        }
    }

    private static long time(JsonObject packet) {
        try {
            return Long.parseLong(Wire.text(packet, "at"));
        } catch (NumberFormatException e) {
            return System.currentTimeMillis();
        }
    }

    /** Promoção: três linhas no Global, como o anúncio de VIP dos servidores, sem título na tela. */
    private void announce(JsonObject packet, boolean live) {
        String user = Wire.text(packet, "user");
        if ("welcome".equals(Wire.text(packet, "kind"))) {
            if (!Wire.validName(user.startsWith("~") ? user.substring(1) : user)) {
                return;
            }
            boolean me = user.equalsIgnoreCase(view.playerName());
            add(GLOBAL, new Line(me ? "§a✦ §fBem-vindo ao Yin Global! §7Seja gentil e divirta-se. §f/ajuda§7 mostra os comandos."
                    : "§a✦ §f" + user + " §7chegou ao Yin Global pela primeira vez." + (isStaff() ? " §aDê as boas-vindas!" : ""),
                    me ? null : user, time(packet), false), live);
            if (live && !me && isStaff()) {
                view.mentioned();
            }
            return;
        }
        Role role = Role.parse(Wire.text(packet, "role"));
        if (!Wire.validName(user) || !role.isStaff()) {
            return;
        }
        add(GLOBAL, new Line("§6§m                    §r §e§l✦ PROMOÇÃO ✦ §6§m                    ", null), live);
        add(GLOBAL, new Line("  §f§l" + user + " §7agora é " + badge(role) + " §7da equipe do Yin!", user), false);
        add(GLOBAL, new Line("  §7Parabéns, §" + role.color() + user + "§7! §e✦", null), false);
        if (live) {
            view.mentioned();
        }
    }

    private void online(JsonObject packet) {
        List<String> names = new ArrayList<String>();
        for (JsonElement element : array(packet)) {
            String name = element.isJsonPrimitive() ? element.getAsString() : "";
            String clean = Wire.clean(name, 40);
            names.add(clean.startsWith("~") ? "§8~§f" + clean.substring(1) : clean);
        }
        try {
            online = Integer.parseInt(Wire.text(packet, "total"));
        } catch (NumberFormatException e) {
            online = names.size();
        }
        StringBuilder line = new StringBuilder("§7Online (" + online + "): §f");
        for (int i = 0; i < names.size(); i++) {
            line.append(i == 0 ? "" : "§7, §f").append(names.get(i));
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
            line.append(badge(role)).append(' ');
            String custom = role.custom(tag);
            if (!custom.isEmpty()) {
                line.append(withoutIcons(custom)).append("§r ");
            }
            line.append('§').append(role.color()).append("§l").append(user).append("§r");
        } else {
            line.append(view.icon(role)).append(' ').append(pirate ? "§8~§7" : "§7").append(user);
        }
        if (!real.isEmpty() && !real.equalsIgnoreCase(user)) {
            line.append(" §8(").append(real).append(')');
        }
        line.append(" §8» §r§f").append(highlight(withoutIcons(text)));
        return line.toString();
    }

    /** Selo do cargo: ícone e nome por extenso na cor do cargo, sem colchetes. */
    String badge(Role role) {
        String icon = view.icon(role);
        return (icon.isEmpty() ? "" : "§" + role.color() + icon + " ") + "§" + role.color() + roleName(role);
    }

    private void names(JsonObject packet) {
        JsonElement element = packet.get("names");
        if (element == null || !element.isJsonObject()) {
            return;
        }
        roleNames.clear();
        for (java.util.Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            Role role = Role.parse(entry.getKey());
            String name = entry.getValue().isJsonPrimitive() ? ChatText.plain(entry.getValue().getAsString(), 16) : "";
            if (role.isStaff() && !name.isEmpty()) {
                roleNames.put(role, name);
            }
        }
    }

    /** Nome do cargo como o dono escolheu, ou o padrão. */
    public String roleName(Role role) {
        String chosen = roleNames.get(role);
        return chosen != null ? chosen : defaultRoleName(role);
    }

    public static String defaultRoleName(Role role) {
        switch (role) {
            case AJUDANTE:
                return "Suporte";
            case MODERADOR:
                return "Moderador";
            case GERENTE:
                return "Gerente";
            case DESENVOLVEDOR:
                return "Desenvolvedor";
            case DONO:
                return "Administrador";
            default:
                return "";
        }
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
        return ChatText.toLegacy(markWords(result, "&r"));
    }

    private String markWords(String text, String after) {
        String result = text;
        for (String word : windows.words().split(",")) {
            if (!word.trim().isEmpty()) {
                result = Pattern.compile(Pattern.quote(word.trim()), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                        .matcher(result).replaceAll("&6&l$0" + after);
            }
        }
        return result;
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

    static boolean mentions(String text, String name) {
        return Pattern.compile("(?i)(?<![A-Za-z0-9_])@?" + Pattern.quote(name) + "(?![A-Za-z0-9_])")
                .matcher(ChatText.visible(text)).find();
    }

    private void help(String tab) {
        note(tab, "§d§lChat do Yin§r §7- clique numa mensagem para ver as ações");
        help(tab, "/online", "quem está no Global");
        help(tab, "/ver <texto>", "prévia das cores (&a, &l, #FF5733)");
        help(tab, "/report <nick> <motivo>", "denuncia à equipe");
        help(tab, "/vincular", "liga seu nick ao Discord da comunidade");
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
            help(tab, "/promover <nick> <cargo>", "suporte, moderador, gerente ou desenvolvedor");
            help(tab, "/rebaixar <nick> [cargo]", "sem cargo tira da equipe");
            help(tab, "/cargonome <cargo> <nome|padrão>", "muda o nome de um cargo para todos");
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
