package com.yinclient.staff.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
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
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Equipe em {@code equipe.json} e registro de acessos em {@code equipe.log}. Um arquivo
 * ilegível interrompe a partida do servidor, para os cargos não se perderem em silêncio.
 * Os métodos não são sincronizados: o servidor os chama sob uma única trava.
 */
final class AccountStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Path log;
    private final Map<String, Account> accounts = new LinkedHashMap<String, Account>();

    AccountStore(File directory) throws IOException {
        Files.createDirectories(directory.toPath());
        file = directory.toPath().resolve("equipe.json");
        log = directory.toPath().resolve("equipe.log");
        if (Files.exists(file)) {
            try {
                List<Account> loaded = GSON.fromJson(new String(Files.readAllBytes(file), Wire.UTF_8),
                        new TypeToken<List<Account>>() {
                        }.getType());
                for (Account account : loaded) {
                    if (account.role == null) {
                        account.role = Role.MEMBRO;
                    }
                    accounts.put(key(account.name), account);
                }
            } catch (RuntimeException e) {
                throw new IOException("equipe.json ilegível; corrija ou restaure o arquivo", e);
            }
        }
    }

    Account find(String name) {
        return name == null ? null : accounts.get(key(name));
    }

    List<Account> all() {
        return new ArrayList<Account>(accounts.values());
    }

    void add(Account account) throws IOException {
        accounts.put(key(account.name), account);
        save();
    }

    void remove(String name) throws IOException {
        accounts.remove(key(name));
        save();
    }

    void save() throws IOException {
        Path temp = file.resolveSibling("equipe.json.tmp");
        Files.write(temp, GSON.toJson(all()).getBytes(Wire.UTF_8));
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void audit(String entry) throws IOException {
        String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + " " + entry + "\n";
        Files.write(log, line.getBytes(Wire.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
