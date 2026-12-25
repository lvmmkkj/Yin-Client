package com.yinclient.module.hud;

import com.yinclient.module.Module;
import com.yinclient.render.Screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Organiza os elementos ligados conforme o tamanho da tela. A barra de chefe e o placar não
 * são movidos, porque acompanham lugares do próprio jogo; os outros desviam deles.
 */
public final class HudArranger {

    /** A ordem desta lista é a ordem de empilhamento em cada região. */
    private static final Map<String, HudLayout.Zone> PLACES = new LinkedHashMap<String, HudLayout.Zone>();

    static {
        put(HudLayout.Zone.LEFT, "Coordinates", "Waypoints", "World Info", "CPS Counter", "ToggleSneak / Sprint",
                "Keystrokes", "Mouse Strokes");
        put(HudLayout.Zone.RIGHT, "FPS Display", "Ping Display", "Session Timer", "Pack Display", "PotionStatus",
                "Spotify Integration");
        put(HudLayout.Zone.RIGHT_BOTTOM, "ArmorStatus", "Minimap");
        put(HudLayout.Zone.TOP, "Direction HUD", "Server Address", "Biome Display");
        put(HudLayout.Zone.LOW, "Combo Counter", "Reach Display", "Health Tags", "Cooldowns");
    }

    private static final List<String> FIXED = Arrays.asList("Bossbar", "Scoreboard");

    private static void put(HudLayout.Zone zone, String... names) {
        for (String name : names) {
            PLACES.put(name, zone);
        }
    }

    private HudArranger() {
    }

    public static void arrange(Collection<Module> modules, int screenWidth, int screenHeight) {
        List<HudModule> elements = new ArrayList<HudModule>();
        List<HudLayout.Item> items = new ArrayList<HudLayout.Item>();
        // Mede com o conteúdo de exemplo, para reservar lugar ao que ainda não apareceu.
        HudModule.setMeasuring(true);
        try {
            for (Map.Entry<String, HudLayout.Zone> place : PLACES.entrySet()) {
                for (Module module : modules) {
                    if (module instanceof HudModule && module.isEnabled() && module.getName().equals(place.getKey())) {
                        HudModule element = (HudModule) module;
                        element.setScale(1);
                        if (element.getWidth() > 0 && element.getHeight() > 0) {
                            elements.add(element);
                            items.add(new HudLayout.Item(place.getValue(), element.getWidth(), element.getHeight()));
                        }
                    }
                }
            }
            for (Module module : modules) {
                if (module instanceof HudModule && module.isEnabled() && FIXED.contains(module.getName())) {
                    HudModule element = (HudModule) module;
                    items.add(HudLayout.Item.fixed(element.getX(screenWidth), element.getY(screenHeight),
                            element.getWidth(), element.getHeight()));
                }
            }
            HudLayout.gui = Screen.of(net.minecraft.client.Minecraft.getMinecraft()).getScaleFactor();
            double scale = HudLayout.arrange(items, screenWidth, screenHeight);
            for (int i = 0; i < elements.size(); i++) {
                elements.get(i).setScale(scale);
                elements.get(i).moveTo(items.get(i).x, items.get(i).y, screenWidth, screenHeight);
            }
        } finally {
            HudModule.setMeasuring(false);
        }
    }
}
