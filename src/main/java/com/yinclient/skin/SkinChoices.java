package com.yinclient.skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Qual skin cada nome usa, salvo em disco. */
final class SkinChoices {

    static final class Choice {
        final String file;
        final boolean thin;

        Choice(String file, boolean thin) {
            this.file = file;
            this.thin = thin;
        }
    }

    private final File file;
    private final Map<String, Choice> choices = new LinkedHashMap<String, Choice>();

    SkinChoices(File file) {
        this.file = file;
    }

    /** Um arquivo ilegível resulta em nenhuma escolha e é preservado até a próxima alteração. */
    void load() throws IOException {
        choices.clear();
        if (!file.isFile()) {
            return;
        }
        try {
            JsonElement json = new JsonParser()
                    .parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                JsonObject value = entry.getValue().getAsJsonObject();
                String skin = value.get("arquivo").getAsString();
                if (SkinImages.isSkinName(skin)) {
                    choices.put(entry.getKey(), new Choice(skin, value.get("fino").getAsBoolean()));
                }
            }
        } catch (RuntimeException e) {
            choices.clear();
            throw new IOException("Escolhas de skin corrompidas", e);
        }
    }

    Choice get(String name) {
        return choices.get(key(name));
    }

    void set(String name, String skin, boolean thin) throws IOException {
        choices.put(key(name), new Choice(skin, thin));
        save();
    }

    void clear(String name) throws IOException {
        if (choices.remove(key(name)) != null) {
            save();
        }
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private void save() throws IOException {
        JsonObject json = new JsonObject();
        for (Map.Entry<String, Choice> entry : choices.entrySet()) {
            JsonObject value = new JsonObject();
            value.addProperty("arquivo", entry.getValue().file);
            value.addProperty("fino", entry.getValue().thin);
            json.add(entry.getKey(), value);
        }
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), json.toString().getBytes(StandardCharsets.UTF_8));
    }
}
