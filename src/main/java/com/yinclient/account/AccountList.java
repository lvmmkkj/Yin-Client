package com.yinclient.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** Nomes de contas offline salvos em disco. Nenhuma senha ou token é guardado. */
public class AccountList {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private final File file;
    private final List<String> names = new ArrayList<String>();

    public AccountList(File file) {
        this.file = file;
    }

    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /** Identificador que os servidores offline atribuem a um nome. */
    public static UUID offlineId(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public List<String> getNames() {
        return Collections.unmodifiableList(names);
    }

    /** Um arquivo ilegível resulta em lista vazia e é preservado até a próxima alteração. */
    public void load() throws IOException {
        names.clear();
        if (!file.isFile()) {
            return;
        }
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        try {
            JsonElement json = new JsonParser().parse(text);
            if (!json.isJsonArray()) {
                throw new IOException("Lista de contas em formato inesperado");
            }
            for (JsonElement entry : json.getAsJsonArray()) {
                if (entry.isJsonPrimitive() && isValidName(entry.getAsString()) && !contains(entry.getAsString())) {
                    names.add(entry.getAsString());
                }
            }
        } catch (JsonParseException e) {
            throw new IOException("Lista de contas corrompida", e);
        }
    }

    public boolean contains(String name) {
        for (String existing : names) {
            if (existing.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public void add(String name) throws IOException {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("Use de 3 a 16 letras, números ou _.");
        }
        if (contains(name)) {
            throw new IllegalArgumentException("Essa conta já está na lista.");
        }
        names.add(name);
        save();
    }

    public void remove(String name) throws IOException {
        if (names.remove(name)) {
            save();
        }
    }

    private void save() throws IOException {
        JsonArray json = new JsonArray();
        for (String name : names) {
            json.add(new JsonPrimitive(name));
        }
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), json.toString().getBytes(StandardCharsets.UTF_8));
    }
}
