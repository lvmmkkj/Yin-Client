package com.yinclient.moderno.module;

import com.mojang.blaze3d.platform.InputConstants;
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
        modules.add(new TextHud("FPS Display", Category.PERFORMANCE, 99, 19,
                "FPS", "0000 FPS", fps, () -> fps.get() + " FPS"));
        modules.add(new FpsBoost(platform));
        modules.add(new SmartAnimations());
        modules.add(new EntityCulling(platform));
        modules.add(new ParticleLimiter(platform));
        modules.add(new RenderDistanceLimiter(platform));
        modules.add(new Keystrokes(platform));
        modules.add(new CpsCounter(platform));
        modules.add(new ToggleSprint(platform));
        Supplier<String> ping = () -> platform.ping() < 0 ? "--" : Integer.toString(platform.ping());
        modules.add(new TextHud("Ping Display", Category.PVP, 99, 1,
                "Ping", "000 ms", ping, () -> ping.get() + " ms")
                .tinted("Cor pela latência", () -> latencyColor(platform.ping())));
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
        Supplier<String> address = () -> platform.serverAddress() == null ? "Um jogador" : platform.serverAddress();
        modules.add(new TextHud("Server Address", Category.UTILITY, 50, 14,
                "Servidor", "Um jogador", address, address));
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
        modules.add(new TextHud("Session Timer", Category.UTILITY, 99, 10,
                "Sessão", "0:00:00", time, time));
        modules.add(new AutoGG(platform));
        modules.add(new AutoText(platform));
        modules.add(new AutoTip(platform));
        modules.add(new AutoWho(platform));
        modules.add(new QuickPlay(platform));
        Waypoints waypoints = new Waypoints(platform);
        modules.add(waypoints);
        modules.add(new AutoFriend(platform));
        modules.add(new AutoRespawn(platform));
        modules.add(new Minimap(platform, waypoints));
        Supplier<String> pack = platform::resourcePack;
        modules.add(new TextHud("Pack Display", Category.VISUAL, 99, 27, "Pacote", "Padrão", pack, () -> "Pacote: " + pack.get()));
        modules.add(new NickHider(platform));
        modules.add(new DiscordRpc(platform));
        modules.add(new SpotifyHud(platform));
        modules.add(new Screenshots(platform));
        modules.add(new CpsLimiter());
        if (platform.hasOldAnimations()) {
            modules.add(new OptionFlag("Old Animations", Category.VISUAL, OptionFlag.Effect.OLD_SWING));
        }
        modules.add(new OptionFlag("Item Physics", Category.PVP, OptionFlag.Effect.ITEM_PHYSICS));
        modules.add(new ChunkAnimator());
        modules.add(new GlintColorizer());
        modules.add(new MotionBlur());
        // No fim, para o atalho ficar depois das opções de cada módulo.
        modules.forEach(YinModule::addShortcut);
        defaultKey(modules, "ToggleSneak / Sprint", InputConstants.KEY_V);
        defaultKey(modules, "Fullbright", InputConstants.KEY_G);
        modules.sort(java.util.Comparator.comparingInt(module -> {
            int at = ORDER.indexOf(module.name());
            return at < 0 ? ORDER.size() : at;
        }));
        return modules;
    }

    /** A ordem em que a 1.8.9 registra, e o menu mostra. */
    private static final List<String> ORDER = java.util.Arrays.asList("ToggleSneak / Sprint", "Fullbright",
            "Keystrokes", "CPS Counter", "Coordinates", "ArmorStatus", "PotionStatus", "Ping Display",
            "Session Timer", "Zoom", "Biome Display", "Direction HUD", "Server Address", "Time Changer",
            "Weather Changer", "Hurt Cam", "Block Overlay", "FPS Boost", "FPS Display", "Particle Limiter",
            "Entity Culling", "Smart Animations", "Render Distance Limiter", "Reach Display", "Combo Counter",
            "Hitboxes", "Crosshair", "Bossbar", "Scoreboard", "Health Tags", "Mouse Strokes", "Clear Water", "Clear Glass",
            "Minimal View Bobbing", "World Info", "AutoGG", "AutoText", "AutoTip", "AutoWho", "QuickPlay",
            "Waypoints", "Old Animations", "AutoFriend", "CPS Limiter", "Pack Display", "Minimap", "Auto Respawn",
            "Item Physics", "Glint Colorizer", "Motion Blur", "Chunk Animator", "Cooldowns", "Freelook",
            "Nick Hider", "Nick Display", "Chat Background", "FOV Changer", "Flight Speed",
            "Screenshot Uploader", "Discord RPC", "Spotify Integration", "Tab Editor", "Global Chat");

    private static void defaultKey(List<YinModule> modules, String name, int code) {
        for (YinModule module : modules) {
            if (module.name().equals(name)) {
                module.defaultShortcut(code);
            }
        }
    }

    private static int latencyColor(int ping) {
        if (ping < 0) {
            return 0;
        }
        return ping < 80 ? 0xFF7CC4FF : ping < 150 ? 0xFFF2C94C : 0xFFE5636B;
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
        return String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
