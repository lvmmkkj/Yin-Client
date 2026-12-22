package com.yinclient.moderno.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Qual perfil entra sozinho em cada servidor. */
public final class ServerProfiles {

    private final Path file;
    private final Properties bindings = new Properties();

    public ServerProfiles(Path directory) {
        file = directory.resolve("servidores.properties");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                bindings.load(reader);
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("[Yin Client] Perfis por servidor ilegíveis: " + e.getMessage());
            }
        }
    }

    /** O perfil deste servidor, ou {@code null}. */
    public String profileFor(String address) {
        return bindings.getProperty(key(address));
    }

    /** @param profile perfil a usar no servidor, ou {@code null} para desfazer. */
    public void bind(String address, String profile) {
        if (profile == null) {
            bindings.remove(key(address));
        } else {
            bindings.setProperty(key(address), profile);
        }
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                bindings.store(writer, null);
            }
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível guardar o perfil do servidor: " + e.getMessage());
        }
    }

    /** "Host", "host" e "host:25565" são o mesmo servidor. */
    private static String key(String address) {
        return address.trim().toLowerCase(Locale.ROOT).replaceFirst(":25565$", "");
    }
}
