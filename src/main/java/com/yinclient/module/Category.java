package com.yinclient.module;

public enum Category {
    PERFORMANCE("Desempenho & Otimização"),
    PVP("PvP & Combate"),
    VISUAL("Visuais & Estética"),
    UTILITY("Utilidades & HUD");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
