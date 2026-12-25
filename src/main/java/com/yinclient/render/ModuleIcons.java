package com.yinclient.render;

/** Qual desenho de {@code textures/module} ilustra cada módulo; usado nas duas versões. */
public final class ModuleIcons {

    private ModuleIcons() {
    }

    public static String path(String module) {
        return "textures/module/" + icon(module) + ".png";
    }

    private static String icon(String module) {
        if (module.startsWith("Janela de chat")) {
            return "chat";
        }
        switch (module) {
            case "Entity Culling": return "cube";
            case "FPS Boost": return "bolt";
            case "FPS Display": return "gauge";
            case "Particle Limiter": return "sparkle";
            case "Render Distance Limiter":
            case "Render Distance": return "mountain";
            case "Smart Animations": return "play";
            case "ArmorStatus": return "shield";
            case "Block Overlay": return "box";
            case "Bossbar": return "bar";
            case "Combo Counter": return "swords";
            case "Cooldowns": return "clock";
            case "CPS Counter": return "mouse";
            case "Crosshair": return "crosshair";
            case "Hitboxes": return "box";
            case "Hurt Cam": return "heart";
            case "Keystrokes": return "keys";
            case "Mouse Strokes": return "trail";
            case "Ping Display": return "signal";
            case "PotionStatus": return "flask";
            case "Reach Display": return "ruler";
            case "Scoreboard": return "list";
            case "Tab Editor": return "list";
            case "Tab Icons": return "star";
            case "ToggleSneak / Sprint": return "run";
            case "Toggle Sprint": return "run";
            case "AutoGG": return "trophy";
            case "AutoText": return "text";
            case "AutoTip": return "trophy";
            case "AutoFriend": return "user";
            case "CPS Limiter": return "run";
            case "Pack Display": return "image";
            case "Minimap": return "compass";
            case "Auto Respawn": return "heart";
            case "Item Physics": return "box";
            case "Glint Colorizer": return "sparkle";
            case "Motion Blur": return "wing";
            case "Chunk Animator": return "expand";
            case "AutoWho": return "user";
            case "QuickPlay": return "run";
            case "Waypoints": return "pin";
            case "Old Animations": return "walk";
            case "Biome Display": return "tree";
            case "Coordinates": return "pin";
            case "Direction HUD": return "compass";
            case "Discord RPC": return "discord";
            case "Flight Speed": return "wing";
            case "Global Chat": return "globe";
            case "Nick Hider": return "eyeoff";
            case "Screenshot Uploader": return "camera";
            case "Server Address": return "server";
            case "Session Timer": return "clock";
            case "Spotify Integration": return "music";
            case "World Info": return "globe";
            case "Chat Background": return "image";
            case "Clear Glass": return "glass";
            case "Clear Water": return "drop";
            case "Cosmetics": return "shirt";
            case "Skins": return "user";
            case "FOV Changer": return "expand";
            case "Freelook": return "eye";
            case "Fullbright": return "sun";
            case "Health Tags": return "heart";
            case "Minimal View Bobbing": return "walk";
            case "Nick Display": return "user";
            case "Time Changer": return "moon";
            case "Weather Changer": return "cloud";
            case "Zoom": return "zoom";
            case "Main Menu": return "box";
            case "Aparência": return "sparkle";
            default:
                return "puzzle";
        }
    }
}
