package com.yinclient.profile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.yinclient.module.Module;
import com.yinclient.module.ModuleManager;
import com.yinclient.setting.Setting;

import java.util.HashMap;
import java.util.Map;

/** Conteúdo de um perfil e sua conversão de/para o estado dos módulos. */
public final class Profile {

    private static final int FORMAT_VERSION = 3;
    /** Nome atual para o nome em português usado na versão 0.4. */
    private static final Map<String, String> OLD_NAMES = new HashMap<String, String>();
    /** Nomes ainda mais antigos que não coincidem com os atuais. */
    private static final Map<String, String> OLDER_NAMES = new HashMap<String, String>();

    static {
        OLD_NAMES.put("FPS Boost", "Otimizador de FPS");
        OLD_NAMES.put("Particle Limiter", "Limitador de Partículas");
        OLD_NAMES.put("Render Distance Limiter", "Limite de Distância de Renderização");
        OLD_NAMES.put("ArmorStatus", "Status da Armadura");
        OLD_NAMES.put("Block Overlay", "Contorno de Bloco");
        OLD_NAMES.put("Bossbar", "Barra de Chefe");
        OLD_NAMES.put("Combo Counter", "Contador de Combo");
        OLD_NAMES.put("Cooldowns", "Tempos de Recarga");
        OLD_NAMES.put("CPS Counter", "Contador de CPS");
        OLD_NAMES.put("Crosshair", "Mira Customizada");
        OLD_NAMES.put("Hurt Cam", "Câmera de Dano");
        OLD_NAMES.put("Keystrokes", "Teclas na Tela");
        OLD_NAMES.put("Mouse Strokes", "Movimento do Mouse");
        OLD_NAMES.put("Ping Display", "Indicador de Ping");
        OLD_NAMES.put("PotionStatus", "Status das Poções");
        OLD_NAMES.put("Reach Display", "Indicador de Alcance");
        OLD_NAMES.put("Scoreboard", "Placar");
        OLD_NAMES.put("ToggleSneak / Sprint", "Correr e Agachar Automático");
        OLD_NAMES.put("AutoText", "AutoTexto");
        OLD_NAMES.put("Biome Display", "Exibir Bioma");
        OLD_NAMES.put("Coordinates", "Coordenadas");
        OLD_NAMES.put("Direction HUD", "Direção (HUD)");
        OLD_NAMES.put("Nick Hider", "Ocultar Nick");
        OLD_NAMES.put("Server Address", "Endereço do Servidor");
        OLD_NAMES.put("Session Timer", "Cronômetro de Sessão");
        OLD_NAMES.put("World Info", "Informações do Mundo");
        OLD_NAMES.put("Clear Glass", "Vidro Limpo");
        OLD_NAMES.put("Clear Water", "Água Limpa");
        OLD_NAMES.put("Freelook", "Visão Livre");
        OLD_NAMES.put("Fullbright", "Brilho Máximo");
        OLD_NAMES.put("Minimal View Bobbing", "Balanço Mínimo de Câmera");
        OLD_NAMES.put("Health Tags", "Exibir Vida");
        OLD_NAMES.put("Time Changer", "Alterar Tempo");
        OLD_NAMES.put("Weather Changer", "Alterar Clima");
        OLD_NAMES.put("Nick Display", "Exibir Nick");
        OLD_NAMES.put("Chat Background", "Fundo do Chat");
        OLD_NAMES.put("Cosmetics", "Cosméticos");
        OLDER_NAMES.put("Health Tags", "Nametags");
    }

    private final JsonObject data;

    private Profile(JsonObject data) {
        this.data = data;
    }

    /** Perfil limpo: todos os módulos desativados e com os valores padrão. */
    public static Profile empty() {
        JsonObject data = new JsonObject();
        data.addProperty("version", FORMAT_VERSION);
        data.add("modules", new JsonObject());
        return new Profile(data);
    }

    /** @throws IllegalArgumentException se o JSON não tiver o formato de um perfil. */
    public static Profile fromJson(JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            throw new IllegalArgumentException("Perfil não é um objeto JSON");
        }
        JsonElement modules = json.getAsJsonObject().get("modules");
        if (modules == null || !modules.isJsonObject()) {
            throw new IllegalArgumentException("Perfil sem a seção \"modules\"");
        }
        return new Profile(json.getAsJsonObject());
    }

    public static Profile capture(ModuleManager manager) {
        Profile profile = empty();
        JsonObject modules = profile.data.getAsJsonObject("modules");
        for (Module module : manager.getModules()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", module.isEnabled());
            entry.add("keybind", module.getKeybind().toJson());
            JsonObject settings = new JsonObject();
            for (Setting<?> setting : module.getSettings()) {
                settings.add(setting.getName(), setting.toJson());
            }
            entry.add("settings", settings);
            modules.add(module.getName(), entry);
        }
        return profile;
    }

    /** Aplica o perfil. O que não estiver gravado volta ao valor padrão. */
    public void apply(ModuleManager manager) {
        JsonObject modules = data.getAsJsonObject("modules");
        for (Module module : manager.getModules()) {
            JsonElement saved = modules.get(module.getName());
            if (saved == null && OLD_NAMES.containsKey(module.getName())) {
                saved = modules.get(OLD_NAMES.get(module.getName()));
            }
            if (saved == null && OLDER_NAMES.containsKey(module.getName())) {
                saved = modules.get(OLDER_NAMES.get(module.getName()));
            }
            if (saved == null && module.getLegacyName() != null) {
                saved = modules.get(module.getLegacyName());
            }
            JsonObject entry = object(saved);
            JsonObject settings = object(entry.get("settings"));

            com.yinclient.module.impl.visual.cosmetics.Slot.migrateStyles(settings);
            int version = data.has("version") ? data.get("version").getAsInt() : 0;
            if (version < 2) {
                com.yinclient.module.hud.OldLooks.forget(module.getName(), settings);
            }
            if (version < 3) {
                com.yinclient.module.hud.OldLooks.recolor(settings);
            }
            restore(module.getKeybind(), entry.get("keybind"));
            for (Setting<?> setting : module.getSettings()) {
                restore(setting, settings.get(setting.getName()));
            }

            JsonElement enabled = entry.get("enabled");
            module.setEnabled(enabled != null && enabled.isJsonPrimitive() ? enabled.getAsBoolean()
                    : module.enabledByDefault());
        }
    }

    /** Deixa desligados os módulos citados, preservando as demais escolhas. */
    void disable(String... names) {
        JsonObject modules = data.getAsJsonObject("modules");
        for (String name : names) {
            JsonObject entry = object(modules.get(name));
            if (entry.has("enabled")) {
                entry.addProperty("enabled", false);
            }
        }
    }

    public JsonObject toJson() {
        return data;
    }

    private static void restore(Setting<?> setting, JsonElement saved) {
        if (saved == null) {
            setting.reset();
            return;
        }
        // Parte do padrão para que um valor inválido não herde o do perfil anterior.
        setting.reset();
        setting.fromJson(saved);
    }

    private static JsonObject object(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }
}
