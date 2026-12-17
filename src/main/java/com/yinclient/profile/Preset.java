package com.yinclient.profile;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yinclient.module.Module;
import com.yinclient.module.ModuleManager;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Perfis prontos para quem só quer entrar e jogar. */
public enum Preset {

    PVP("PvP", "Teclas, CPS, armadura, poções, alcance e combo.", "ToggleSneak / Sprint", "Keystrokes",
            "CPS Counter", "ArmorStatus", "PotionStatus", "Ping Display", "Combo Counter", "Reach Display",
            "Crosshair", "Hurt Cam", "Fullbright", "Zoom", "FPS Boost", "FPS Display", "Entity Culling", "Tab Editor", "Screenshot Uploader"),
    BEDWARS("BedWars", "Bloco marcado, vida dos outros, direção e menos partículas.", "ToggleSneak / Sprint",
            "Keystrokes", "CPS Counter", "ArmorStatus", "PotionStatus", "Ping Display", "Block Overlay",
            "Health Tags", "Direction HUD", "Fullbright", "Zoom", "FPS Boost", "FPS Display", "Entity Culling", "Particle Limiter", "Tab Editor",
            "Screenshot Uploader"),
    DESEMPENHO("Desempenho", "O máximo de FPS, para computadores modestos.", "FPS Boost", "FPS Display", "Entity Culling", "Smart Animations", "Particle Limiter",
            "Render Distance Limiter", "ToggleSneak / Sprint", "Zoom", "Tab Editor"),
    SOBREVIVENCIA("Sobrevivência", "Coordenadas, bioma, direção, mundo e armadura.", "ToggleSneak / Sprint",
            "Coordinates", "Biome Display", "Direction HUD", "World Info", "ArmorStatus", "PotionStatus",
            "Session Timer", "Zoom", "Fullbright", "Tab Editor", "Screenshot Uploader"),
    LIMPO("Minimalista", "Tela limpa, só com o essencial.", "ToggleSneak / Sprint", "Zoom", "Tab Editor",
            "Screenshot Uploader");

    /** Escolhas pessoais que um perfil pronto nunca altera. */
    private static final Set<String> PERSONAL = new HashSet<String>(
            Arrays.asList("AutoGG", "AutoText", "Discord RPC", "Spotify Integration", "Nick Hider", "Custom Font"));

    private final String title;
    private final String summary;
    private final Set<String> modules;

    Preset(String title, String summary, String... modules) {
        this.title = title;
        this.summary = summary;
        this.modules = new HashSet<String>(Arrays.asList(modules));
    }

    /** Nome do perfil criado. */
    public String title() {
        return title;
    }

    public String summary() {
        return summary;
    }

    public Set<String> modules() {
        return modules;
    }

    /**
     * O estado atual com os módulos deste perfil: aparência, cosméticos, atalhos e escolhas
     * pessoais ficam como estão; o restante volta às posições e valores de fábrica.
     */
    Profile build(ModuleManager manager) {
        Profile profile = Profile.capture(manager);
        JsonObject entries = profile.toJson().getAsJsonObject("modules");
        for (Module module : manager.getModules()) {
            if (!module.isVisible() || PERSONAL.contains(module.getName())) {
                continue;
            }
            JsonObject entry = entries.getAsJsonObject(module.getName());
            entry.add("enabled", new JsonPrimitive(modules.contains(module.getName())));
            JsonObject settings = new JsonObject();
            if (this == DESEMPENHO && module.getName().equals("FPS Boost")) {
                settings.addProperty("Sem iluminação suave", true);
                settings.addProperty("Partículas mínimas", true);
            }
            entry.add("settings", settings);
        }
        return profile;
    }
}
