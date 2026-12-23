package com.yinclient.moderno.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.setting.Setting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Grava o estado e as opções dos módulos em um arquivo JSON, com cópia de segurança. */
public final class Config {

    private final Path file;
    private final Path backup;

    private final Path temporary;

    public Config(Path directory, String name) {
        file = directory.resolve(name + ".json");
        backup = directory.resolve(name + ".backup.json");
        temporary = directory.resolve(name + ".tmp");
    }

    /** Verdadeiro quando este perfil já foi gravado alguma vez. */
    public boolean exists() {
        return Files.isRegularFile(file) || Files.isRegularFile(backup);
    }

    /** Apaga o perfil e a cópia de segurança dele. */
    public void delete() {
        try {
            Files.deleteIfExists(file);
            Files.deleteIfExists(backup);
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível excluir o perfil: " + e.getMessage());
        }
    }

    /** Aplica o perfil salvo; sem arquivo legível, os módulos ficam no padrão. */
    public void load(List<YinModule> modules) {
        if (!read(file, modules)) {
            read(backup, modules);
        }
    }

    private static boolean read(Path source, List<YinModule> modules) {
        if (!Files.isRegularFile(source)) {
            return false;
        }
        try {
            JsonObject saved = JsonParser.parseString(
                    new String(Files.readAllBytes(source), StandardCharsets.UTF_8)).getAsJsonObject();
            for (YinModule module : modules) {
                JsonElement entry = saved.get(module.name());
                if (entry != null && entry.isJsonObject()) {
                    apply(module, entry.getAsJsonObject());
                }
            }
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Perfil ilegível em " + source.getFileName() + ": " + e.getMessage());
            return false;
        }
    }

    private static void apply(YinModule module, JsonObject entry) {
        JsonElement enabled = entry.get("ligado");
        if (enabled != null && enabled.isJsonPrimitive()) {
            module.setEnabled(enabled.getAsBoolean());
        }
        com.yinclient.module.impl.visual.cosmetics.Slot.migrateStyles(entry);
        for (Setting<?> setting : module.settings()) {
            JsonElement value = entry.get(setting.getName());
            if (value != null) {
                setting.fromJson(value);
            }
        }
    }

    public boolean save(List<YinModule> modules) {
        JsonObject root = new JsonObject();
        for (YinModule module : modules) {
            JsonObject entry = new JsonObject();
            entry.addProperty("ligado", module.isEnabled());
            for (Setting<?> setting : module.settings()) {
                entry.add(setting.getName(), setting.toJson());
            }
            root.add(module.name(), entry);
        }
        try {
            Files.createDirectories(file.getParent());
            Files.write(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(root)
                    .getBytes(StandardCharsets.UTF_8));
            if (Files.isRegularFile(file)) {
                Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível salvar o perfil: " + e.getMessage());
            return false;
        }
    }
}
