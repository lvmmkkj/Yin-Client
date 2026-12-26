package com.yinclient.module.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.setting.ColorSetting;

/**
 * Perfis gravados antes do HUD leve: o que ainda está no padrão antigo é esquecido, para valer o
 * novo. O que o jogador mudou continua como ele deixou.
 */
public final class OldLooks {

    private OldLooks() {
    }

    public static void forget(String module, JsonObject settings) {
        if (!settings.has("X (%)")) {
            return;
        }
        JsonElement background = settings.get("Cor do fundo");
        if (background != null && background.equals(new ColorSetting("Cor do fundo", 0x90000000).toJson())) {
            settings.remove("Cor do fundo");
        }
        if (is(settings, "Cantos arredondados", 3)) {
            settings.remove("Cantos arredondados");
        }
        if (is(settings, "Escala", 1)) {
            settings.remove("Escala");
        }
        if ("CPS Counter".equals(module)) {
            move(settings, 1, 23);
            move(settings, 1, 24);
        } else if ("Keystrokes".equals(module)) {
            move(settings, 1, 44);
        } else if ("World Info".equals(module)) {
            move(settings, 23, 36);
        } else if ("ToggleSneak / Sprint".equals(module)) {
            move(settings, 24, 54);
            // O padrão das versões novas, onde se chamava Toggle Sprint.
            move(settings, 1, 99);
        }
        // Padrões que as versões novas tinham diferentes da 1.8.9.
        if ("ArmorStatus".equals(module)) {
            move(settings, 80, 99);
        }
        if ("Bossbar".equals(module)) {
            move(settings, 50, 3);
        }
        if ("FPS Display".equals(module)) {
            move(settings, 99, 1);
        }
        if ("Health Tags".equals(module)) {
            move(settings, 50, 36);
        }
        if ("Mouse Strokes".equals(module)) {
            move(settings, 50, 60);
        }
        if ("Ping Display".equals(module)) {
            move(settings, 99, 10);
        }
        if ("PotionStatus".equals(module)) {
            move(settings, 99, 30);
        }
        if ("Server Address".equals(module)) {
            move(settings, 99, 99);
        }
        if ("Session Timer".equals(module)) {
            move(settings, 99, 90);
        }
    }

    /** Cores padrão antigas: {opção, valor}. */
    private static final Object[][] OLD_COLORS = {{"Cor do fundo", 0x66000000}, {"Cor da borda", 0x80FFFFFF},
            {"Cor ao pressionar", 0xB07C6CFF}, {"Cor do contorno", 0xFF7C6CFF}, {"Cor do preenchimento", 0x337C6CFF},
            {"Cor do ponteiro", 0xFF8B9CFF}, {"Cor da barra", 0xFF5CE0C0}, {"Cor da barra", 0xFFB45CE0},
            {"Cor do feixe", 0xFF55FFFF}, {"Cor da aba ativa", 0xFF8E44AD}, {"Cor e transparência", 0x80101218},
            {"Cor", 0xFFCC3333}};

    /** Perfis gravados antes do visual azul: só o que ainda está na cor padrão antiga passa à nova. */
    public static void recolor(JsonObject settings) {
        for (Object[] old : OLD_COLORS) {
            String name = (String) old[0];
            JsonElement saved = settings.get(name);
            if (saved != null && saved.equals(new ColorSetting(name, (Integer) old[1]).toJson())) {
                settings.remove(name);
            }
        }
        JsonElement accent = settings.get("Cor de destaque");
        if (accent != null && accent.isJsonPrimitive()
                && ("Yin Mono".equals(accent.getAsString()) || "Índigo".equals(accent.getAsString()))) {
            settings.remove("Cor de destaque");
        }
    }

    private static void move(JsonObject settings, double x, double y) {
        if (is(settings, "X (%)", x) && is(settings, "Y (%)", y)) {
            settings.remove("X (%)");
            settings.remove("Y (%)");
        }
    }

    private static boolean is(JsonObject settings, String name, double value) {
        JsonElement saved = settings.get(name);
        return saved != null && saved.isJsonPrimitive() && saved.getAsJsonPrimitive().isNumber()
                && Math.abs(saved.getAsDouble() - value) < 0.001;
    }
}
