package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Lista dos módulos disponíveis nas versões novas. */
public final class Modules {

    private Modules() {
    }

    public static List<YinModule> create(Platform platform) {
        List<YinModule> modules = new ArrayList<>();
        modules.add(new AppearanceModule(platform.rightShiftCode()));
        Supplier<String> fps = () -> Integer.toString(platform.fps());
        modules.add(new TextHud("FPS Display", Category.PERFORMANCE, 99, 1,
                "FPS", "0000 FPS", fps, () -> fps.get() + " FPS"));
        modules.add(new FpsBoost(platform));
        modules.add(new SmartAnimations());
        modules.add(new EntityCulling(platform));
        modules.add(new ParticleLimiter(platform));
        modules.add(new RenderDistanceLimiter(platform));
        modules.add(new Keystrokes(platform));
        modules.add(new CpsCounter(platform));
        modules.add(new ToggleSprint(platform));
        Supplier<String> ping = () -> platform.ping() < 0 ? "-" : Integer.toString(platform.ping());
        modules.add(new TextHud("Ping Display", Category.PVP, 99, 10,
                "Ping", "0000 ms", ping, () -> ping.get() + " ms"));
        modules.add(new ArmorStatus(platform));
        modules.add(new PotionStatus(platform));
        modules.add(ComboCounter.create(platform));
        modules.add(ReachDisplay.create(platform));
        modules.add(new Cooldowns(platform));
        modules.add(new MouseStrokes(platform));
        modules.add(new Crosshair(platform));
        modules.add(new Hitboxes(platform));
        modules.add(new HealthTags(platform));
        modules.add(new BlockOverlay(platform));
        modules.add(new HurtCam(platform));
        modules.add(new ScoreboardHud(platform));
        modules.add(new Bossbar(platform));
        modules.add(new Zoom(platform));
        modules.add(new Fullbright(platform));
        modules.add(new Freelook(platform));
        modules.add(new FovChanger(platform));
        modules.add(new TimeChanger());
        modules.add(new WeatherChanger());
        modules.add(new ChatBackground());
        modules.add(new ClearGlass(platform));
        TabIcons team = new TabIcons(platform);
        modules.add(team);
        modules.add(new Skins(platform, team));
        GlobalChatHud globalChat = new GlobalChatHud(platform, team);
        modules.add(globalChat);
        modules.addAll(globalChat.windows());
        modules.add(new com.yinclient.module.impl.visual.cosmetics.YinCosmetics(
                platform.gameDirectory().resolve("config").resolve("yinclient").toFile()));
        modules.add(new Coordinates(platform));
        modules.add(new DirectionHud(platform));
        Supplier<String> address = () -> platform.serverAddress() == null ? "Mundo local" : platform.serverAddress();
        modules.add(new TextHud("Server Address", Category.UTILITY, 99, 99,
                "Servidor", "Mundo local", address, address));
        Supplier<String> biome = () -> {
            String raw = platform.inWorld() ? platform.biome() : "plains";
            return raw == null ? "-" : biomeName(raw);
        };
        modules.add(new TextHud("Biome Display", Category.UTILITY, 50, 22,
                "Bioma", "Extreme Hills", biome, () -> "Bioma: " + biome.get()));
        modules.add(new WorldInfo(platform));
        modules.add(new FlightSpeed(platform));
        modules.add(new OptionFlag("Nick Display", Category.VISUAL, OptionFlag.Effect.OWN_NAME));
        modules.add(new OptionFlag("Minimal View Bobbing", Category.VISUAL, OptionFlag.Effect.MINIMAL_BOBBING));
        modules.add(new OptionFlag("Clear Water", Category.VISUAL, OptionFlag.Effect.WATER_OVERLAY));
        long started = System.nanoTime();
        Supplier<String> time = () -> clock((System.nanoTime() - started) / 1_000_000_000L);
        modules.add(new TextHud("Session Timer", Category.UTILITY, 99, 90,
                "Sessão", "00:00:00", time, time));
        modules.add(new AutoGG(platform));
        modules.add(new AutoText(platform));
        modules.add(new AutoTip(platform));
        modules.add(new AutoWho(platform));
        modules.add(new QuickPlay(platform));
        modules.add(new Waypoints(platform));
        modules.add(new AutoFriend(platform));
        modules.add(new AutoRespawn(platform));
        modules.add(new Minimap(platform));
        Supplier<String> pack = platform::resourcePack;
        modules.add(new TextHud("Pack Display", Category.VISUAL, 99, 30, "Pacote", "Padrão", pack, pack));
        modules.add(new NickHider(platform));
        modules.add(new DiscordRpc(platform));
        modules.add(new SpotifyHud(platform));
        modules.add(new Screenshots(platform));
        // No fim, para o atalho ficar depois das opções de cada módulo.
        modules.forEach(YinModule::addShortcut);
        return modules;
    }

    private static String biomeName(String raw) {
        StringBuilder name = new StringBuilder();
        for (String word : raw.split("_")) {
            if (!word.isEmpty()) {
                name.append(name.length() == 0 ? "" : " ").append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1));
            }
        }
        return name.toString();
    }

    private static String clock(long seconds) {
        return String.format("%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
