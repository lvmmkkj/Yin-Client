package com.yinclient.moderno.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Perfis prontos para quem só quer entrar e jogar. */
public enum Preset {

    PVP("PvP", "Teclas, CPS, armadura, poções, alcance e combo.", "ToggleSneak / Sprint", "Keystrokes", "CPS Counter",
            "ArmorStatus", "PotionStatus", "Ping Display", "Combo Counter", "Reach Display", "Crosshair",
            "Hurt Cam", "Fullbright", "Zoom", "FPS Boost", "FPS Display", "Entity Culling", "Screenshot Uploader"),
    BEDWARS("BedWars", "Bloco marcado, direção e menos partículas.", "ToggleSneak / Sprint", "Keystrokes", "CPS Counter",
            "ArmorStatus", "PotionStatus", "Ping Display", "Block Overlay", "Direction HUD", "Fullbright", "Zoom",
            "FPS Boost", "FPS Display", "Entity Culling", "Particle Limiter", "Screenshot Uploader"),
    DESEMPENHO("Desempenho", "O máximo de FPS, para computadores modestos.", "FPS Boost", "FPS Display",
            "Entity Culling", "Particle Limiter", "Render Distance Limiter", "ToggleSneak / Sprint", "Zoom"),
    SOBREVIVENCIA("Sobrevivência", "Coordenadas, direção e armadura.", "ToggleSneak / Sprint", "Coordinates",
            "Direction HUD", "ArmorStatus", "PotionStatus", "Session Timer", "Zoom", "Fullbright",
            "Screenshot Uploader"),
    LIMPO("Minimalista", "Tela limpa, só com o essencial.", "ToggleSneak / Sprint", "Zoom", "Screenshot Uploader");

    /** Escolhas pessoais que um perfil pronto nunca altera. */
    static final Set<String> PERSONAL = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("AutoGG", "AutoText", "Discord RPC", "Spotify Integration", "Nick Hider", "Aparência")));

    private final String title;
    private final String summary;
    private final Set<String> modules;

    Preset(String title, String summary, String... modules) {
        this.title = title;
        this.summary = summary;
        this.modules = new HashSet<>(Arrays.asList(modules));
    }

    public String title() {
        return title;
    }

    public String summary() {
        return summary;
    }

    public Set<String> modules() {
        return modules;
    }
}
