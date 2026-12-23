package com.yinclient.staff.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Chat global entre servidores de jogo: canais, histórico, presença, filtro e moderação. As
 * mensagens passam só por aqui, nunca pelo servidor de jogo, e só quem provou à Mojang ser dono
 * do nick pode escrever ou ler.
 */
final class ChatHub {

    /** Uma conexão vista pelo chat. */
    interface Member {
        /** Nick comprovado na Mojang, ou {@code null}. */
        String chatName();

        /** Cargo de equipe em vigor; {@link Role#MEMBRO} sem entrada de equipe. */
        Role chatRole();

        String chatTag();

        String chatChannel();

        void chatChannel(String channel);

        /** Verdadeiro para conta pirata (nick sem prova na Mojang). */
        boolean chatOffline();

        /** Resumo do endereço de quem se conectou; vazio quando a hospedagem não informa. */
        String chatAddress();

        /** Aceita a conta pirata com esse nick. */
        void chatAdmit(String name);

        void send(JsonObject packet);
    }

    static final int HISTORY = 50;
    static final int ONLINE_SHOWN = 200;
    static final int PER_MINUTE = 10;
    static final int WARNS_TO_MUTE = 3;
    static final int STRIKES_TO_MUTE = 3;
    private static final long MINUTE = 60000L;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;
    private static final long REPEAT_MILLIS = 2 * MINUTE;
    private static final long STRIKE_WINDOW = 5 * MINUTE;
    private static final long STRIKE_MUTE = 10 * MINUTE;
    private static final int LOG_KEPT = 200;

    private final Iterable<? extends Member> members;
    /** Cargo cadastrado de um nick, mesmo offline. */
    private final java.util.function.Function<String, Role> staffRoles;
    private final ChatStore store;
    private final ChatFilter filter;
    private final Throttle messages = new Throttle(PER_MINUTE, MINUTE);
    private final Throttle reports = new Throttle(5, 10 * MINUTE);
    /** Contas piratas trocam de nick à vontade: o limite também vale por endereço. */
    private final Throttle offlineMessages = new Throttle(2 * PER_MINUTE, MINUTE);
    private final Map<String, Deque<JsonObject>> history = new HashMap<String, Deque<JsonObject>>();
    /** Resumo da última mensagem de cada nick, contra repetição. */
    private final Map<String, Integer> lastHash = new HashMap<String, Integer>();
    private final Map<String, Long> lastAt = new HashMap<String, Long>();
    private final Map<String, Deque<Long>> strikes = new HashMap<String, Deque<Long>>();
    private long nextId = 1;
    /** O lado do Discord: a ponte recebe as mensagens do Global e as punições aplicadas aqui. */
    interface DiscordSide {
        void message(JsonObject packet);

        /**
         * @param action mute, ban, unmute ou unban
         * @param until  fim do silêncio; zero para banimento ou para retirar
         */
        void punished(String action, String user, long until, String reason, String by);
    }

    private static final DiscordSide NO_DISCORD = new DiscordSide() {
        @Override
        public void message(JsonObject packet) {
        }

        @Override
        public void punished(String action, String user, long until, String reason, String by) {
        }
    };
    private static final long LINK_MILLIS = 10 * 60000L;
    // O vínculo dá a quem o confirma os poderes de equipe daquele nick: o código não pode ser adivinhado.
    private final Throttle linkGuesses = new Throttle(5, LINK_MILLIS);

    private volatile DiscordSide discord = NO_DISCORD;
    /** Punição vinda do Discord: não volta para lá. */
    private boolean fromDiscordNow;
    /** Código de vínculo → {nick, validade}. */
    private final Map<String, String[]> pendingLinks = new HashMap<String, String[]>();

    ChatHub(File directory, Iterable<? extends Member> members,
            java.util.function.Function<String, Role> staffRoles) throws IOException {
        this.members = members;
        this.staffRoles = staffRoles;
        this.store = new ChatStore(directory);
        this.filter = new ChatFilter(directory);
        for (String channel : ChatText.CHANNELS) {
            history.put(channel, new ArrayDeque<JsonObject>());
        }
    }

    // ---------- Pacotes vindos de um client ----------

    synchronized void handle(Member from, String type, JsonObject packet) throws IOException {
        String user = from.chatName();
        if (user == null) {
            note(from, "O chat global precisa confirmar sua conta original. Reconecte com /yc.");
            return;
        }
        if ("chat_join".equals(type)) {
            join(from, user, Wire.text(packet, "ch"));
        } else if ("chat_send".equals(type)) {
            say(from, user, Wire.text(packet, "ch"), Wire.text(packet, "text"));
        } else if ("chat_online".equals(type)) {
            online(from);
        } else if ("chat_report".equals(type)) {
            report(from, user, Wire.text(packet, "user"), Wire.text(packet, "reason"));
        } else if ("chat_logs".equals(type)) {
            logs(from);
        } else if ("chat_mod".equals(type)) {
            moderate(from.chatRole(), user, from, Wire.text(packet, "action"), Wire.text(packet, "user"),
                    Wire.text(packet, "time"), Wire.text(packet, "reason"), Wire.text(packet, "ch"));
        } else if ("chat_rolename".equals(type)) {
            renameRole(from, Wire.text(packet, "role"), Wire.text(packet, "name"));
        } else if ("chat_link".equals(type)) {
            link(from, user);
        } else if ("chat_unlink".equals(type)) {
            unlink(from, user);
        } else if ("chat_leave".equals(type)) {
            from.chatChannel(null);
        }
    }

    /** Assim que a conta é confirmada, o client já pode entrar num canal. */
    /**
     * Conta pirata: o nick não pode ser de conta original (conferido antes), da equipe ou de
     * alguém já no chat, e o endereço não pode estar banido.
     *
     * @return o motivo da recusa, ou {@code null} se entrou
     */
    synchronized String admitOffline(Member member, String user) {
        if (staffRoles.apply(user).isStaff()) {
            return "Esse nick é da equipe do Yin; escolha outro para o chat global.";
        }
        for (Member other : members) {
            if (other != member && user.equalsIgnoreCase(other.chatName())) {
                return "Já tem alguém com o nick " + user + " no chat global.";
            }
        }
        // A moderação acha a pessoa pelo apelido: outra com o mesmo nick ficaria inalcançável.
        String aliased = store.realOf(user);
        if (aliased != null && !aliased.equalsIgnoreCase(user)) {
            return "O nick " + user + " está em uso no chat; escolha outro para o chat global.";
        }
        ChatStore.Penalty ban = store.ban(user, member.chatAddress(), now());
        if (ban != null) {
            return "Você está banido do chat global: " + ban.reason;
        }
        member.chatAdmit(user);
        return null;
    }

    void ready(Member member) {
        JsonObject packet = Wire.packet("chat_ready", "user", member.chatName());
        packet.addProperty("off", member.chatOffline() ? "1" : "");
        packet.addProperty("max", Integer.toString(ChatText.MAX_VISIBLE));
        packet.add("names", roleNames());
        member.send(packet);
    }

    /** Nomes dos cargos escolhidos pelo dono; o client usa o padrão para os que faltam. */
    private JsonObject roleNames() {
        JsonObject names = new JsonObject();
        for (Map.Entry<String, String> entry : store.roleNames().entrySet()) {
            names.addProperty(entry.getKey(), entry.getValue());
        }
        return names;
    }

    /** Nome escolhido para o cargo, ou {@code null} para o padrão. */
    synchronized String roleLabel(String role) {
        return store.roleNames().get(role);
    }

    /** {@code /cargonome <cargo> <nome|padrão>}: só o dono; vale para todos na hora. */
    private void renameRole(Member from, String wanted, String raw) throws IOException {
        if (from.chatRole() != Role.DONO) {
            note(from, "Só o dono renomeia os cargos.");
            return;
        }
        Role role = Role.parse(wanted);
        String name = ChatText.plain(raw, 16).trim();
        if (!role.isStaff() || name.isEmpty()) {
            note(from, "Uso: /cargonome <suporte|moderador|gerente|dev|admin> <nome|padrão>");
            return;
        }
        boolean reset = "padrão".equalsIgnoreCase(name) || "padrao".equalsIgnoreCase(name);
        store.roleName(role, reset ? null : name);
        log(from.chatName() + " renomeou o cargo " + role.name() + (reset ? " para o padrão" : " para " + name));
        JsonObject packet = Wire.packet("chat_names");
        packet.add("names", roleNames());
        for (Member member : members) {
            if (member.chatName() != null) {
                member.send(packet);
            }
        }
        note(from, reset ? "Cargo voltou ao nome padrão." : "Cargo renomeado para " + name + ".");
    }

    private void join(Member from, String user, String wanted) {
        String channel = ChatText.channel(wanted);
        if (channel == null) {
            note(from, "Canal desconhecido. Canais: " + ChatText.publicChannels());
            return;
        }
        ChatStore.Penalty ban = store.ban(user, addressOf(from), now());
        if (ban != null) {
            from.chatChannel(null);
            note(from, "Você está banido do chat global: " + ban.reason);
            return;
        }
        boolean staff = ChatText.STAFF.equals(channel);
        if (staff && !from.chatRole().isStaff()) {
            note(from, "A aba Staff é só da equipe.");
            return;
        }
        // A aba Staff não tira ninguém do Global: as duas ficam abertas.
        if (!staff) {
            from.chatChannel(channel);
        }
        JsonArray list = new JsonArray();
        for (JsonObject message : history.get(channel)) {
            list.add(forViewer(from, message));
        }
        JsonObject packet = Wire.packet("chat_history", "ch", channel);
        packet.add("list", list);
        from.send(packet);
        if (!staff) {
            online(from);
            welcome(user);
        }
    }

    private void say(Member from, String user, String wanted, String raw) throws IOException {
        long now = now();
        String channel = ChatText.STAFF.equals(ChatText.channel(wanted)) ? ChatText.STAFF : from.chatChannel();
        if (channel == null) {
            note(from, "Você não está no chat global.");
            return;
        }
        ChatStore.Penalty ban = store.ban(user, addressOf(from), now);
        if (ban != null) {
            from.chatChannel(null);
            note(from, "Você está banido do chat global: " + ban.reason);
            return;
        }
        ChatStore.Penalty mute = store.mute(user, addressOf(from), now);
        if (mute != null) {
            note(from, "Você está silenciado por mais " + ChatText.duration(mute.until - now) + ": " + mute.reason);
            return;
        }
        if (ChatText.STAFF.equals(channel) && !from.chatRole().isStaff()) {
            note(from, "Você não tem acesso à aba Staff.");
            return;
        }
        String text = ChatText.sanitize(raw);
        if (text.isEmpty() || ChatText.visible(text).trim().isEmpty()) {
            return;
        }
        if (ChatText.visible(text).length() > ChatText.MAX_VISIBLE || text.length() > ChatText.MAX_RAW) {
            note(from, "Mensagem longa demais (máximo " + ChatText.MAX_VISIBLE + " caracteres).");
            return;
        }
        String key = user.toLowerCase(Locale.ROOT);
        int hash = ChatText.visible(text).toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").hashCode();
        Long previous = lastAt.get(key);
        if (previous != null && now - previous < REPEAT_MILLIS && lastHash.get(key) == hash) {
            note(from, "Não repita a mesma mensagem.");
            return;
        }
        if (filter.offensive(text)) {
            strike(from, user, key, now);
            return;
        }
        String link = filter.blockedLink(text);
        if (link != null) {
            note(from, "Link não permitido: " + link);
            return;
        }
        if (!messages.allow(key, now)
                || from.chatOffline() && !from.chatAddress().isEmpty() && !offlineMessages.allow(from.chatAddress(), now)) {
            note(from, "Calma: no máximo " + PER_MINUTE + " mensagens por minuto.");
            return;
        }
        lastHash.put(key, hash);
        lastAt.put(key, now);
        JsonObject message = Wire.packet("chat_msg", "ch", channel);
        message.addProperty("id", Long.toString(nextId++));
        ChatStore.Alias alias = store.alias(user);
        boolean disguised = alias != null && alias.disguise && !ChatText.STAFF.equals(channel);
        message.addProperty("user", alias != null && !ChatText.STAFF.equals(channel) ? alias.alias : user);
        message.addProperty("real", alias != null ? user : "");
        Role shown = disguised ? Role.MEMBRO : from.chatRole();
        message.addProperty("role", shown.name());
        message.addProperty("tag", shown.isStaff() ? from.chatTag() : "");
        message.addProperty("off", from.chatOffline() ? "1" : "");
        message.addProperty("text", text);
        message.addProperty("at", Long.toString(now));
        Deque<JsonObject> kept = history.get(channel);
        kept.addLast(message);
        while (kept.size() > HISTORY) {
            kept.removeFirst();
        }
        deliver(channel, message);
        if (!ChatText.STAFF.equals(channel)) {
            discord.message(message);
        }
    }

    void discord(DiscordSide side) {
        discord = side == null ? NO_DISCORD : side;
    }

    private void punished(String action, String user, long until, String reason, String by) {
        if (!fromDiscordNow) {
            discord.punished(action, user, until, reason, by);
        }
    }

    // ---------- Vínculo com o Discord ----------

    private void link(Member from, String user) {
        if (from.chatOffline()) {
            note(from, "Só contas originais podem vincular o Discord.");
            return;
        }
        long now = now();
        pendingLinks.values().removeIf(entry -> Long.parseLong(entry[1]) < now || entry[0].equalsIgnoreCase(user));
        String code;
        do {
            code = String.format(Locale.ROOT, "%06d", new java.security.SecureRandom().nextInt(1000000));
        } while (pendingLinks.containsKey(code));
        pendingLinks.put(code, new String[]{user, Long.toString(now + LINK_MILLIS)});
        note(from, "No canal do chat no Discord, escreva §f!vincular " + code + "§7 (vale por 10 minutos).");
    }

    private void unlink(Member from, String user) throws IOException {
        if (store.discordOf(user) == null) {
            note(from, "Seu nick não está vinculado a um Discord.");
            return;
        }
        store.linkDiscord(user, null);
        log(user + " desvinculou o Discord");
        note(from, "Discord desvinculado.");
    }

    /** @return o nick vinculado, ou {@code null} se o código não vale */
    synchronized String confirmLink(String code, String discordId, String discordName) throws IOException {
        if (!linkGuesses.allow(discordId, now())) {
            return null;
        }
        String[] entry = pendingLinks.remove(code);
        if (entry == null || Long.parseLong(entry[1]) < now()) {
            return null;
        }
        store.linkDiscord(entry[0], discordId);
        log(entry[0] + " vinculou o Discord " + ChatText.plain(discordName, 32) + " (" + discordId + ")");
        tell(entry[0], "§aDiscord vinculado: " + ChatText.plain(discordName, 32) + ". Punições valem nos dois lados.");
        return entry[0];
    }

    synchronized String nickOfDiscord(String discordId) {
        return store.nickOfDiscord(discordId);
    }

    synchronized String discordOf(String user) {
        return store.discordOf(user);
    }

    /** Punição aplicada pela moderação do Discord (castigo, banimento) a quem tem nick vinculado. */
    synchronized void moderateFromDiscord(String action, String user, long length, String reason, String by)
            throws IOException {
        fromDiscordNow = true;
        try {
            moderate(Role.MODERADOR, "Discord/" + ChatText.plain(by, 32), null, action, user,
                    Math.max(1, length / 1000) + "s", reason.isEmpty() ? "pelo Discord" : reason, null);
        } finally {
            fromDiscordNow = false;
        }
    }

    /**
     * {@code !mute}, {@code !ban} e afins escritos no canal do Discord por quem tem nick vinculado da
     * equipe; valem com o cargo desse nick.
     *
     * @return a resposta, ou {@code null} se o autor não pode moderar
     */
    synchronized String commandFromDiscord(String discordId, String line) throws IOException {
        String nick = store.nickOfDiscord(discordId);
        Role role = nick == null ? Role.MEMBRO : staffRoles.apply(nick);
        if (!role.isStaff()) {
            return null;
        }
        String[] words = line.trim().split("\\s+");
        String action = words[0].substring(1).toLowerCase(Locale.ROOT);
        if (!action.matches("mute|unmute|ban|unban|warn")) {
            return null;
        }
        if (words.length < 2 || "mute".equals(action) && words.length < 3) {
            return "Uso: !" + action + " <nick>" + ("mute".equals(action) ? " <tempo>" : "") + " [motivo]";
        }
        int reasonFrom = "mute".equals(action) ? 3 : 2;
        StringBuilder reason = new StringBuilder();
        for (int i = reasonFrom; i < words.length; i++) {
            reason.append(i == reasonFrom ? "" : " ").append(words[i]);
        }
        return moderate(role, nick, null, action, words[1], "mute".equals(action) ? words[2] : "",
                reason.toString(), null);
    }

    /**
     * Mensagem escrita no canal do Discord da comunidade. Chega ao Global como {@code chat_discord},
     * que clients antigos ignoram. Passa pelo mesmo filtro de palavras; sem cores nem links bloqueados.
     *
     * @return falso se a mensagem foi recusada
     */
    synchronized boolean fromDiscord(String author, String discordId, String raw) {
        String linked = discordId == null ? null : store.nickOfDiscord(discordId);
        if (linked != null && (store.ban(linked, now()) != null || store.mute(linked, now()) != null)) {
            // Punido no Yin: também não fala pelo Discord.
            return false;
        }
        String name = ChatText.plain(author, 32).trim();
        String text = raw == null ? "" : raw.replaceAll("[\\p{Cntrl}\u00a7]", " ").replaceAll("\\s+", " ").trim();
        if (name.isEmpty() || text.isEmpty() || filter.offensive(text) || filter.blockedLink(text) != null) {
            return false;
        }
        if (text.length() > ChatText.MAX_RAW) {
            text = text.substring(0, ChatText.MAX_RAW);
        }
        JsonObject message = Wire.packet("chat_discord", "ch", "global");
        message.addProperty("id", Long.toString(nextId++));
        message.addProperty("user", name);
        message.addProperty("nick", linked == null ? "" : linked);
        message.addProperty("text", text);
        message.addProperty("at", Long.toString(now()));
        Deque<JsonObject> kept = history.get("global");
        kept.addLast(message);
        while (kept.size() > HISTORY) {
            kept.removeFirst();
        }
        deliver("global", message);
        return true;
    }

    /** Palavra proibida: a mensagem não sai e, na terceira em cinco minutos, silencia. */
    private void strike(Member from, String user, String key, long now) throws IOException {
        Deque<Long> times = strikes.get(key);
        if (times == null) {
            times = new ArrayDeque<Long>();
            strikes.put(key, times);
        }
        while (!times.isEmpty() && now - times.peekFirst() >= STRIKE_WINDOW) {
            times.removeFirst();
        }
        times.addLast(now);
        if (times.size() >= STRIKES_TO_MUTE) {
            times.clear();
            store.mute(user, addressOf(from), "linguagem ofensiva (automático)", "sistema", Role.DONO,
                    now + STRIKE_MUTE, now);
            log("sistema silenciou " + user + " por " + ChatText.duration(STRIKE_MUTE) + ": linguagem ofensiva");
            note(from, "Você foi silenciado por " + ChatText.duration(STRIKE_MUTE) + " por linguagem ofensiva.");
            tellStaff("§e" + user + " foi silenciado automaticamente (linguagem ofensiva).");
        } else {
            note(from, "Mensagem bloqueada pelo filtro (" + times.size() + "/" + STRIKES_TO_MUTE + ").");
        }
    }

    private void online(Member from) {
        String channel = from.chatChannel();
        if (channel == null) {
            return;
        }
        Set<String> names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (Member member : members) {
            if (channel.equals(member.chatChannel()) && member.chatName() != null) {
                ChatStore.Alias alias = store.alias(member.chatName());
                String shown = (member.chatOffline() ? "~" : "") + (alias == null ? member.chatName() : alias.alias);
                names.add(alias != null && from.chatRole().isStaff() ? shown + " (" + member.chatName() + ")" : shown);
            }
        }
        JsonArray list = new JsonArray();
        for (String name : names) {
            if (list.size() >= ONLINE_SHOWN) {
                break;
            }
            list.add(new JsonPrimitive(name));
        }
        JsonObject packet = Wire.packet("chat_online", "ch", channel);
        packet.addProperty("total", Integer.toString(names.size()));
        packet.add("list", list);
        from.send(packet);
    }

    private void report(Member from, String user, String target, String reason) throws IOException {
        if (!Wire.validName(target)) {
            note(from, "Uso: /ycreport <nick> <motivo>");
            return;
        }
        if (!reports.allow(user.toLowerCase(Locale.ROOT), now())) {
            note(from, "Muitas denúncias. Espere alguns minutos.");
            return;
        }
        String why = ChatText.plain(reason, 100);
        String evidence = lastMessageOf(target);
        log(user + " denunciou " + target + ": " + why + (evidence.isEmpty() ? "" : " | última mensagem: " + evidence));
        note(from, "Denúncia registrada. Obrigado!");
        tellStaff("§6Denúncia: §f" + target + " §7por " + user + ": §f" + why
                + (evidence.isEmpty() ? "" : " §8| §7\"" + evidence + "\""));
    }

    private void logs(Member from) {
        if (!atLeast(from.chatRole(), Role.MODERADOR)) {
            note(from, "Só moderadores autenticados veem o registro.");
            return;
        }
        JsonArray list = new JsonArray();
        List<String> recent = store.recentLog();
        for (int i = Math.max(0, recent.size() - 30); i < recent.size(); i++) {
            list.add(new JsonPrimitive(recent.get(i)));
        }
        JsonObject packet = Wire.packet("chat_logs");
        packet.add("list", list);
        from.send(packet);
    }

    // ---------- Moderação: pelo chat (equipe autenticada) ou pelo console ----------

    /**
     * @param actor  cargo de quem age; o console age como dono
     * @param reply  quem recebe a resposta; {@code null} para o console, que recebe o texto devolvido
     * @return a resposta dada
     */
    synchronized String moderate(Role actor, String by, Member reply, String action, String target, String time,
                                 String reason, String channel) throws IOException {
        long now = now();
        String why = ChatText.plain(reason, 100);
        String answer;
        if (Wire.validName(target)) {
            String real = store.realOf(target);
            if (real != null) {
                target = real;
            }
        }
        Role needed = "clear".equals(action) ? Role.DESENVOLVEDOR
                : "warn".equals(action) ? Role.AJUDANTE : Role.MODERADOR;
        if (!atLeast(actor, needed)) {
            answer = "Seu cargo não permite isso (precisa de " + needed.name() + " ou acima, autenticado).";
        } else if ("clear".equals(action)) {
            answer = clear(by, channel);
        } else if (!Wire.validName(target)) {
            answer = "Nick inválido.";
        } else if (("mute".equals(action) || "ban".equals(action) || "warn".equals(action))
                && outranks(target, actor)) {
            answer = target + " tem cargo igual ou maior que o seu.";
        } else if ("mute".equals(action)) {
            long length = ChatText.parseDuration(time);
            if (length <= 0) {
                answer = "Duração inválida. Exemplos: 30s, 10m, 2h, 1d.";
            } else {
                store.mute(target, addressOf(target), why.isEmpty() ? "sem motivo" : why, by, actor,
                        now + length, now);
                log(by + " silenciou " + target + " por " + ChatText.duration(length) + ": " + why);
                tell(target, "§cVocê foi silenciado no chat global por " + ChatText.duration(length)
                        + (why.isEmpty() ? "." : ": " + why));
                answer = target + " silenciado por " + ChatText.duration(length) + ".";
                punished("mute", target, now + length, why, by);
            }
        } else if ("ban".equals(action)) {
            store.ban(target, addressOf(target), why.isEmpty() ? "sem motivo" : why, by, actor, now);
            log(by + " baniu " + target + ": " + why);
            for (Member member : members) {
                if (target.equalsIgnoreCase(member.chatName())) {
                    member.chatChannel(null);
                    note(member, "Você foi banido do chat global" + (why.isEmpty() ? "." : ": " + why));
                }
            }
            answer = target + " banido do chat global.";
            punished("ban", target, 0, why, by);
        } else if ("unmute".equals(action) || "unban".equals(action)) {
            boolean ban = "unban".equals(action);
            ChatStore.Penalty penalty = ban ? store.ban(target, now) : store.mute(target, now);
            if (penalty == null) {
                answer = target + (ban ? " não está banido." : " não está silenciado.");
            } else if (Role.parse(penalty.byRole).compareTo(actor) > 0 && actor != Role.DONO) {
                answer = "Quem aplicou tem cargo maior; só ele ou o dono podem desfazer.";
            } else {
                store.lift(target, ban);
                log(by + (ban ? " desbaniu " : " liberou a voz de ") + target);
                tell(target, ban ? "§aSeu banimento do chat global foi retirado."
                        : "§aVocê pode voltar a falar no chat global.");
                answer = target + (ban ? " desbanido." : " pode falar de novo.");
                punished(ban ? "unban" : "unmute", target, 0, "", by);
            }
        } else if ("warn".equals(action)) {
            int count = store.warn(target, now, DAY);
            log(by + " avisou " + target + " (" + count + "/" + WARNS_TO_MUTE + "): " + why);
            tell(target, "§eAviso da equipe (" + count + "/" + WARNS_TO_MUTE + ")" + (why.isEmpty() ? "" : ": " + why));
            if (count >= WARNS_TO_MUTE) {
                store.clearWarns(target);
                store.mute(target, addressOf(target), WARNS_TO_MUTE + " avisos", "sistema", Role.DONO, now + HOUR, now);
                log("sistema silenciou " + target + " por 1h: " + WARNS_TO_MUTE + " avisos");
                tell(target, "§cVocê recebeu " + WARNS_TO_MUTE + " avisos e foi silenciado por 1h.");
                answer = target + " recebeu o " + count + "º aviso e foi silenciado por 1h.";
                punished("mute", target, now + HOUR, WARNS_TO_MUTE + " avisos", "sistema");
            } else {
                answer = "Aviso " + count + "/" + WARNS_TO_MUTE + " para " + target + ".";
            }
        } else {
            answer = "Ação desconhecida.";
        }
        if (reply != null) {
            note(reply, answer);
        }
        return answer;
    }

    private String clear(String by, String wanted) throws IOException {
        String channel = ChatText.channel(wanted);
        if (channel == null) {
            return "Canal desconhecido. Canais: " + ChatText.publicChannels() + ", staff";
        }
        history.get(channel).clear();
        log(by + " limpou #" + channel);
        JsonObject packet = Wire.packet("chat_clear", "ch", channel);
        packet.addProperty("by", by);
        deliver(channel, packet);
        return "#" + channel + " limpo.";
    }

    /** Membro da equipe com cargo igual ou maior não pode ser punido (exceto pelo dono). */
    private boolean outranks(String target, Role actor) {
        if (actor == Role.DONO) {
            return false;
        }
        Role role = Role.MEMBRO;
        for (Member member : members) {
            if (target.equalsIgnoreCase(member.chatName()) && member.chatRole().compareTo(role) > 0) {
                role = member.chatRole();
            }
        }
        Role stored = staffRoles.apply(target);
        if (stored.compareTo(role) > 0) {
            role = stored;
        }
        return role.isStaff() && role.compareTo(actor) >= 0;
    }

    // ---------- Envio ----------

    private void deliver(String channel, JsonObject packet) {
        boolean staff = ChatText.STAFF.equals(channel);
        for (Member member : members) {
            if (member.chatName() == null) {
                continue;
            }
            if (staff ? member.chatRole().isStaff() : channel.equals(member.chatChannel())) {
                member.send(forViewer(member, packet));
            }
        }
    }

    /** Só a equipe vê o nick verdadeiro de quem está com outro nome. */
    private static JsonObject forViewer(Member viewer, JsonObject message) {
        if (viewer.chatRole().isStaff() || Wire.text(message, "real").isEmpty()) {
            return message;
        }
        JsonObject copy = new JsonObject();
        for (Map.Entry<String, com.google.gson.JsonElement> entry : message.entrySet()) {
            if (!"real".equals(entry.getKey())) {
                copy.add(entry.getKey(), entry.getValue());
            }
        }
        return copy;
    }

    // ---------- Nick e anúncios ----------

    /**
     * Troca o nick mostrado. O servidor já conferiu que {@code alias} não é de conta original.
     *
     * @param target {@code null} para o próprio membro (disfarce, sem cargo)
     * @param alias  {@code null} para voltar ao nick verdadeiro
     */
    synchronized void nick(Member from, String target, String alias) throws IOException {
        String by = from.chatName();
        Role actor = from.chatRole();
        boolean self = target == null || target.equalsIgnoreCase(by);
        if (!actor.isStaff() || !self && !atLeast(actor, Role.MODERADOR)) {
            note(from, self ? "Só a equipe pode usar /nick." : "Trocar o nick de outra pessoa é para moderador ou acima.");
            return;
        }
        String who = self ? by : target;
        String real = store.realOf(who);
        if (real != null && !self) {
            who = real;
        }
        if (!self && outranks(who, actor)) {
            note(from, who + " tem cargo igual ou maior que o seu.");
            return;
        }
        if (alias != null) {
            for (Member member : members) {
                if (alias.equalsIgnoreCase(member.chatName()) && !alias.equalsIgnoreCase(who)) {
                    note(from, "Esse nick é de alguém no chat.");
                    return;
                }
            }
            String owner = store.realOf(alias);
            if (staffRoles.apply(alias).isStaff() && !alias.equalsIgnoreCase(who)
                    || owner != null && !owner.equalsIgnoreCase(who)) {
                note(from, "Esse nick já está em uso.");
                return;
            }
        }
        store.alias(who, alias, by, self);
        log(by + (alias == null ? " devolveu o nick de " + who : " mudou o nick de " + who + " para " + alias)
                + (self ? " (disfarce)" : ""));
        if (self) {
            note(from, alias == null ? "Você voltou a aparecer como " + who + "."
                    : "Disfarçado como §f" + alias + "§7 no Global, sem cargo. §f/nick off§7 desfaz.");
        } else {
            note(from, alias == null ? who + " voltou ao nick verdadeiro." : who + " agora aparece como " + alias + ".");
            tell(who, alias == null ? "§aSeu nick no chat do Yin voltou ao normal."
                    : "§eA equipe mudou seu nick no chat do Yin para §f" + alias + "§e.");
        }
    }

    /** Primeira vez no Global: uma linha para todos e um aviso para a equipe receber a pessoa. */
    private void welcome(String user) {
        try {
            if (!store.firstVisit(user)) {
                return;
            }
        } catch (IOException e) {
            return;
        }
        JsonObject packet = Wire.packet("chat_announce", "kind", "welcome");
        packet.addProperty("user", user);
        packet.addProperty("ch", "global");
        // Fora do histórico: o aviso só interessa a quem está online agora.
        deliver("global", packet);
    }

    /** Anúncio bonito no Global, como os de VIP dos servidores, só que sem título na tela. */
    synchronized void announcePromotion(String user, Role role) {
        JsonObject packet = Wire.packet("chat_announce", "kind", "promote");
        packet.addProperty("user", user);
        packet.addProperty("role", role.name());
        packet.addProperty("ch", "global");
        Deque<JsonObject> kept = history.get("global");
        kept.addLast(packet);
        while (kept.size() > HISTORY) {
            kept.removeFirst();
        }
        deliver("global", packet);
    }

    synchronized void tellStaffPublic(String text) {
        tellStaff(text);
    }

    private void tell(String user, String text) {
        for (Member member : members) {
            if (user.equalsIgnoreCase(member.chatName())) {
                note(member, text);
            }
        }
    }

    private void tellStaff(String text) {
        for (Member member : members) {
            if (member.chatName() != null && member.chatRole().isStaff()) {
                JsonObject packet = Wire.packet("chat_note", "text", text);
                packet.addProperty("ch", ChatText.STAFF);
                member.send(packet);
            }
        }
    }

    private static void note(Member member, String text) {
        member.send(Wire.packet("chat_note", "text", text));
    }

    private String lastMessageOf(String user) {
        JsonObject found = null;
        for (Deque<JsonObject> kept : history.values()) {
            for (Iterator<JsonObject> i = kept.descendingIterator(); i.hasNext(); ) {
                JsonObject message = i.next();
                // Avisos, como o de promoção, citam o nick mas não são mensagem.
                if (Wire.text(message, "id").isEmpty()) {
                    continue;
                }
                if (user.equalsIgnoreCase(Wire.text(message, "user"))) {
                    if (found == null || Long.parseLong(Wire.text(message, "id")) > Long.parseLong(Wire.text(found, "id"))) {
                        found = message;
                    }
                    break;
                }
            }
        }
        return found == null ? "" : ChatText.visible(Wire.text(found, "text"));
    }

    /** Endereço de quem usa conta pirata; vazio para conta original (o nick já basta). */
    private static String addressOf(Member member) {
        return member.chatOffline() ? member.chatAddress() : "";
    }

    private String addressOf(String user) {
        for (Member member : members) {
            if (user.equalsIgnoreCase(member.chatName()) && member.chatOffline()) {
                return member.chatAddress();
            }
        }
        return "";
    }

    private void log(String entry) throws IOException {
        store.log(entry, LOG_KEPT);
    }

    synchronized List<String> recentLog() {
        return new ArrayList<String>(store.recentLog());
    }

    /** Conta do Discord vinculada a um nick da equipe. */
    synchronized boolean isStaffDiscord(String discordId) {
        String nick = store.nickOfDiscord(discordId);
        return nick != null && staffRoles.apply(nick).isStaff();
    }

    /** Jogadores no chat do Yin agora (todas as abas), para o bot do Discord. */
    synchronized int onlineCount() {
        Set<String> names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        for (Member member : members) {
            if (member.chatName() != null) {
                names.add(member.chatName());
            }
        }
        return names.size();
    }

    /** Situação de um nick no chat (silêncio/banimento em vigor), para o bot do Discord. */
    synchronized String standing(String user) {
        long now = now();
        ChatStore.Penalty ban = store.ban(user, now);
        ChatStore.Penalty mute = store.mute(user, now);
        return ban != null ? ban.describe(now) : mute != null ? mute.describe(now) : "Sem punições em vigor.";
    }

    /** Nicks com punição em vigor, para o console. */
    synchronized String describe() {
        long now = now();
        Set<String> lines = new LinkedHashSet<String>();
        for (ChatStore.Penalty penalty : store.active(now)) {
            lines.add(penalty.describe(now));
        }
        return lines.isEmpty() ? "Nenhuma punição em vigor." : String.join("\n", lines);
    }

    static boolean atLeast(Role role, Role needed) {
        return role.isStaff() && role.compareTo(needed) >= 0;
    }

    long now() {
        return System.currentTimeMillis();
    }
}
