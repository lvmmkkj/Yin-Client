package com.yinclient.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.Map;

/** Monta o que aparece no perfil do Discord, respeitando os limites de cada campo. */
public final class Presence {

    private static final int TEXT = 128;
    private static final int BUTTON = 32;
    private static final int LINK = 256;

    private final JsonObject activity = new JsonObject();
    private final JsonObject assets = new JsonObject();

    /** Troca cada {@code {chave}} pelo valor; chaves desconhecidas ficam como foram escritas. */
    public static String fill(String template, Map<String, String> values) {
        StringBuilder result = new StringBuilder();
        int i = 0;
        while (i < template.length()) {
            char c = template.charAt(i);
            int end = c == '{' ? template.indexOf('}', i) : -1;
            String value = end < 0 ? null : values.get(template.substring(i + 1, end));
            if (value == null) {
                result.append(c);
                i++;
            } else {
                result.append(value);
                i = end + 1;
            }
        }
        return result.toString().trim();
    }

    public Presence details(String text) {
        put(activity, "details", text);
        return this;
    }

    public Presence state(String text) {
        put(activity, "state", text);
        return this;
    }

    /** @param start momento em que a contagem começou, em segundos; 0 não mostra o tempo. */
    public Presence since(long start) {
        if (start > 0) {
            JsonObject times = new JsonObject();
            times.addProperty("start", start);
            activity.add("timestamps", times);
        }
        return this;
    }

    /** @param image nome de uma imagem enviada ao aplicativo do Discord, ou um link https. */
    public Presence image(String image, String hover) {
        String key = image.trim();
        if (!key.isEmpty() && key.length() <= LINK) {
            assets.addProperty("large_image", key);
            put(assets, "large_text", hover);
            activity.add("assets", assets);
        }
        return this;
    }

    public Presence button(String label, String link) {
        String name = label.trim();
        String url = link.trim();
        if (!name.isEmpty() && url.startsWith("https://") && url.length() > 8 && url.length() <= LINK
                && url.indexOf(' ') < 0) {
            JsonObject button = new JsonObject();
            button.addProperty("label", name.length() > BUTTON ? name.substring(0, BUTTON) : name);
            button.addProperty("url", url);
            JsonArray buttons = new JsonArray();
            buttons.add(button);
            activity.add("buttons", buttons);
        }
        return this;
    }

    public JsonObject build() {
        return activity;
    }

    private static void put(JsonObject target, String key, String text) {
        String value = text == null ? "" : text.trim();
        // O Discord recusa a atividade inteira se um texto tiver menos de dois caracteres.
        if (value.length() >= 2) {
            target.addProperty(key, value.length() > TEXT ? value.substring(0, TEXT) : value);
        }
    }
}
