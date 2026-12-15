package com.yinclient.staff.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Role;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Punições do chat global em {@code chat.json} e registro de moderação em {@code chat.log}. Um
 * arquivo ilegível interrompe a partida, para punições não sumirem em silêncio. Chamado sob a
 * trava do {@link ChatHub}.
 */
final class ChatStore {

    static final class Penalty {
        String user;
        String reason;
        String by;
        String byRole;
        long at;
        /** Fim do silêncio; {@link Long#MAX_VALUE} para banimento. */
        long until;
        /** Resumo do endereço de uma conta pirata punida, para trocar de nick não adiantar. */
        String address = "";

        String describe(long now) {
            return user + (until == Long.MAX_VALUE ? " banido" : " silenciado por mais " + ChatText.duration(until - now))
                    + " por " + by + ": " + reason;
        }
    }

    /** Nick mostrado no chat no lugar do verdadeiro. */
    static final class Alias {
        String user;
        String alias;
        String by;
        /** Disfarce do próprio membro da equipe: o cargo também some. */
        boolean disguise;
    }

    private static final class State {
        Map<String, Alias> nicks = new HashMap<String, Alias>();
        Map<String, Penalty> mutes = new HashMap<String, Penalty>();
        Map<String, Penalty> bans = new HashMap<String, Penalty>();
        Map<String, List<Long>> warns = new HashMap<String, List<Long>>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Path log;
    private State state = new State();
    private final Deque<String> recent = new ArrayDeque<String>();

    ChatStore(File directory) throws IOException {
        Files.createDirectories(directory.toPath());
        file = directory.toPath().resolve("chat.json");
        log = directory.toPath().resolve("chat.log");
        if (Files.exists(file)) {
            try {
                State loaded = GSON.fromJson(new String(Files.readAllBytes(file), Wire.UTF_8), State.class);
                if (loaded != null) {
                    state = loaded;
                    if (state.mutes == null) {
                        state.mutes = new HashMap<String, Penalty>();
                    }
                    if (state.bans == null) {
                        state.bans = new HashMap<String, Penalty>();
                    }
                    if (state.nicks == null) {
                        state.nicks = new HashMap<String, Alias>();
                    }
                    if (state.warns == null) {
                        state.warns = new HashMap<String, List<Long>>();
                    }
                }
            } catch (RuntimeException e) {
                throw new IOException("chat.json ilegível; corrija ou restaure o arquivo", e);
            }
        }
    }

    Penalty mute(String user, long now) {
        return active(state.mutes, user, now);
    }

    Penalty ban(String user, long now) {
        return active(state.bans, user, now);
    }

    /** Pelo nick ou, para contas piratas, também pelo endereço. */
    Penalty mute(String user, String address, long now) {
        Penalty penalty = mute(user, now);
        return penalty != null ? penalty : byAddress(state.mutes, address, now);
    }

    Penalty ban(String user, String address, long now) {
        Penalty penalty = ban(user, now);
        return penalty != null ? penalty : byAddress(state.bans, address, now);
    }

    void mute(String user, String address, String reason, String by, Role byRole, long until, long now)
            throws IOException {
        state.mutes.put(key(user), penalty(user, address, reason, by, byRole, until, now));
        save();
    }

    void ban(String user, String address, String reason, String by, Role byRole, long now) throws IOException {
        state.bans.put(key(user), penalty(user, address, reason, by, byRole, Long.MAX_VALUE, now));
        save();
    }

    private static Penalty byAddress(Map<String, Penalty> map, String address, long now) {
        if (address == null || address.isEmpty()) {
            return null;
        }
        for (Penalty penalty : map.values()) {
            if (address.equals(penalty.address) && penalty.until > now) {
                return penalty;
            }
        }
        return null;
    }

    void lift(String user, boolean ban) throws IOException {
        (ban ? state.bans : state.mutes).remove(key(user));
        save();
    }

    /** @return quantos avisos o nick tem na janela, contando este */
    int warn(String user, long now, long window) throws IOException {
        List<Long> times = state.warns.get(key(user));
        if (times == null) {
            times = new ArrayList<Long>();
            state.warns.put(key(user), times);
        }
        for (Iterator<Long> i = times.iterator(); i.hasNext(); ) {
            if (now - i.next() >= window) {
                i.remove();
            }
        }
        times.add(now);
        save();
        return times.size();
    }

    void clearWarns(String user) throws IOException {
        state.warns.remove(key(user));
        save();
    }

    Alias alias(String user) {
        return user == null ? null : state.nicks.get(key(user));
    }

    /** O nick verdadeiro de quem aparece com esse apelido, ou {@code null}. */
    String realOf(String alias) {
        for (Map.Entry<String, Alias> entry : state.nicks.entrySet()) {
            if (entry.getValue().alias.equalsIgnoreCase(alias)) {
                return entry.getValue().user == null ? entry.getKey() : entry.getValue().user;
            }
        }
        return null;
    }

    void alias(String user, String alias, String by, boolean disguise) throws IOException {
        if (alias == null) {
            state.nicks.remove(key(user));
        } else {
            Alias entry = new Alias();
            entry.user = user;
            entry.alias = alias;
            entry.by = by;
            entry.disguise = disguise;
            state.nicks.put(key(user), entry);
        }
        save();
    }

    List<Penalty> active(long now) {
        List<Penalty> result = new ArrayList<Penalty>();
        for (Penalty penalty : state.bans.values()) {
            result.add(penalty);
        }
        for (Penalty penalty : state.mutes.values()) {
            if (penalty.until > now) {
                result.add(penalty);
            }
        }
        return result;
    }

    void log(String entry, int kept) throws IOException {
        String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + " " + entry;
        recent.addLast(line);
        while (recent.size() > kept) {
            recent.removeFirst();
        }
        Files.write(log, (line + "\n").getBytes(Wire.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        System.out.println("Chat: " + entry);
    }

    List<String> recentLog() {
        return new ArrayList<String>(recent);
    }

    private static Penalty active(Map<String, Penalty> map, String user, long now) {
        Penalty penalty = map.get(key(user));
        return penalty != null && penalty.until > now ? penalty : null;
    }

    private static Penalty penalty(String user, String address, String reason, String by, Role byRole, long until,
                                   long now) {
        Penalty penalty = new Penalty();
        penalty.user = user;
        penalty.address = address == null ? "" : address;
        penalty.reason = reason;
        penalty.by = by;
        penalty.byRole = byRole.name();
        penalty.at = now;
        penalty.until = until;
        return penalty;
    }

    private void save() throws IOException {
        Path temp = file.resolveSibling("chat.json.tmp");
        Files.write(temp, GSON.toJson(state).getBytes(Wire.UTF_8));
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
