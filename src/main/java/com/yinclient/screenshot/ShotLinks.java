package com.yinclient.screenshot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/** Links já gerados, por nome de arquivo, para não enviar a mesma captura duas vezes. */
public final class ShotLinks {

    private static final Charset UTF_8 = Charset.forName("UTF-8");

    private final File file;
    private final Map<String, String> links = new LinkedHashMap<String, String>();

    public ShotLinks(File file) {
        this.file = file;
        if (!file.isFile()) {
            return;
        }
        try {
            String text = new String(Files.readAllBytes(file.toPath()), UTF_8);
            for (Map.Entry<String, JsonElement> entry
                    : new JsonParser().parse(text).getAsJsonObject().entrySet()) {
                String link = entry.getValue().getAsString();
                // Um arquivo editado à mão não pode fazer o client abrir outro tipo de endereço.
                if (link.startsWith("https://")) {
                    links.put(entry.getKey(), link);
                }
            }
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Lista de links ilegível", e);
        }
    }

    public synchronized String get(String name) {
        return links.get(name);
    }

    public synchronized void put(String name, String link) {
        links.put(name, link);
        JsonObject data = new JsonObject();
        for (Map.Entry<String, String> entry : links.entrySet()) {
            data.addProperty(entry.getKey(), entry.getValue());
        }
        try {
            Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
            Files.write(file.toPath(), data.toString().getBytes(UTF_8));
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Não foi possível guardar o link", e);
        }
    }
}
