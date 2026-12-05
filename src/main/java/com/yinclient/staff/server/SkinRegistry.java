package com.yinclient.staff.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.yinclient.staff.common.SkinPng;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * As skins compartilhadas. Em conta offline não há quem confirme a identidade: o primeiro a
 * registrar um nick fica com ele, preso a uma chave que só o computador dele conhece. Nicks de
 * contas originais não podem ser registrados.
 */
final class SkinRegistry {

    static final class Skin {
        String name;
        String key;
        /** Vazio quando o dono deixou de compartilhar; o nick continua dele. */
        String hash = "";
        boolean thin;
        /** Resumos de quem denunciou a skin atual. */
        Set<String> reports = new HashSet<String>();
    }

    private static final class Data {
        Map<String, Skin> skins = new LinkedHashMap<String, Skin>();
        Set<String> banned = new HashSet<String>();
        Set<String> bannedKeys = new HashSet<String>();
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static final Pattern KEY = Pattern.compile("[0-9a-f]{64}");
    private static final int MAX_SKINS = 20000;

    private final Path file;
    private final Path images;
    private final NickCheck nicks;
    private Data data = new Data();

    SkinRegistry(File directory, NickCheck nicks) throws IOException {
        this.nicks = nicks;
        file = directory.toPath().resolve("skins.json");
        images = directory.toPath().resolve("skins");
        Files.createDirectories(images);
        if (Files.exists(file)) {
            try {
                data = GSON.fromJson(new String(Files.readAllBytes(file), Wire.UTF_8), Data.class);
                data.skins.size();
            } catch (RuntimeException e) {
                throw new IOException("skins.json ilegível; corrija ou apague o arquivo", e);
            }
        }
    }

    /** @return {@code null} se a skin ficou publicada, ou o motivo da recusa */
    String publish(String name, String key, byte[] png, boolean thin) throws IOException {
        if (!Wire.validName(name) || key == null || !KEY.matcher(key).matches()) {
            return "Pedido de skin inválido.";
        }
        byte[] clean = SkinPng.normalize(png);
        if (clean == null) {
            return "A skin precisa ser um PNG de 64x64 ou 64x32.";
        }
        String owner = Secrets.digest(key);
        boolean known;
        synchronized (this) {
            String refusal = refusal(name, owner);
            if (refusal != null) {
                return refusal;
            }
            known = data.skins.containsKey(id(name));
        }
        if (!known) {
            // A consulta fica fora da trava: a internet pode demorar.
            try {
                if (nicks.isOriginal(name)) {
                    return "Este nick é de uma conta original e não pode ser registrado.";
                }
            } catch (IOException e) {
                System.err.println("A Mojang não respondeu: " + e.getMessage());
                return "Não foi possível conferir o nick agora. Tente mais tarde.";
            }
        }
        synchronized (this) {
            String refusal = refusal(name, owner);
            if (refusal != null) {
                return refusal;
            }
            Skin skin = data.skins.get(id(name));
            if (skin == null) {
                if (data.skins.size() >= MAX_SKINS) {
                    return "O servidor não aceita mais registros de skin.";
                }
                skin = new Skin();
                skin.key = owner;
                data.skins.put(id(name), skin);
            }
            skin.name = name;
            String hash = SkinPng.hash(clean);
            String before = skin.hash;
            if (!hash.equals(before)) {
                Files.write(image(hash), clean);
                skin.hash = hash;
                skin.reports.clear();
                discard(before);
            }
            skin.thin = thin;
            save();
        }
        return null;
    }

    private String refusal(String name, String owner) {
        if (data.banned.contains(id(name)) || data.bannedKeys.contains(owner)) {
            return "O compartilhamento de skin foi bloqueado para você por mau uso.";
        }
        Skin skin = data.skins.get(id(name));
        return skin != null && !skin.key.equals(owner) ? "Este nick já foi registrado em outro computador." : null;
    }

    /** O dono para de compartilhar, mas continua com o nick. */
    synchronized boolean withdraw(String name, String key) throws IOException {
        Skin skin = find(name);
        if (skin == null || key == null || !Secrets.matches(key, skin.key)) {
            return false;
        }
        String before = skin.hash;
        skin.hash = "";
        discard(before);
        save();
        return true;
    }

    /** @return a skin publicada desse nick, ou {@code null} */
    synchronized Skin shared(String name) {
        Skin skin = find(name);
        return skin == null || skin.hash.isEmpty() ? null : skin;
    }

    /** @return a imagem, ou {@code null} se nenhuma skin publicada a usa */
    synchronized byte[] read(String hash) throws IOException {
        if (!SkinPng.validHash(hash) || !used(hash)) {
            return null;
        }
        Path path = image(hash);
        return Files.exists(path) ? Files.readAllBytes(path) : null;
    }

    /** @return quantas pessoas diferentes já denunciaram a skin atual; 0 se não há skin */
    synchronized int report(String name, String reporter) throws IOException {
        Skin skin = shared(name);
        if (skin == null) {
            return 0;
        }
        if (skin.reports.size() < 1000 && skin.reports.add(Secrets.digest(reporter))) {
            save();
        }
        return skin.reports.size();
    }

    /** Remoção pela equipe. Com bloqueio, o nick e o computador não publicam mais. */
    synchronized boolean remove(String name, boolean ban) throws IOException {
        Skin skin = find(name);
        if (skin == null && !ban) {
            return false;
        }
        if (skin != null) {
            String before = skin.hash;
            skin.hash = "";
            if (ban) {
                data.bannedKeys.add(skin.key);
            }
            discard(before);
        }
        if (ban) {
            data.banned.add(id(name));
        }
        save();
        return true;
    }

    /** Solta o nick e desfaz o bloqueio, para o dono de verdade registrar de novo. */
    synchronized boolean release(String name) throws IOException {
        Skin skin = data.skins.remove(id(name));
        boolean banned = data.banned.remove(id(name));
        if (skin != null) {
            data.bannedKeys.remove(skin.key);
            discard(skin.hash);
        }
        if (skin == null && !banned) {
            return false;
        }
        save();
        return true;
    }

    private Skin find(String name) {
        return Wire.validName(name) ? data.skins.get(id(name)) : null;
    }

    private boolean used(String hash) {
        for (Skin skin : data.skins.values()) {
            if (skin.hash.equals(hash)) {
                return true;
            }
        }
        return false;
    }

    private void discard(String hash) throws IOException {
        if (!hash.isEmpty() && !used(hash)) {
            Files.deleteIfExists(image(hash));
        }
    }

    private Path image(String hash) {
        return images.resolve(hash + ".png");
    }

    private void save() throws IOException {
        Path temp = file.resolveSibling("skins.json.tmp");
        Files.write(temp, GSON.toJson(data).getBytes(Wire.UTF_8));
        try {
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String id(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
