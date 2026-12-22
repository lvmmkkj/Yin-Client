package com.yinclient.moderno.core;

import com.yinclient.moderno.module.AppearanceModule;
import com.yinclient.moderno.module.Hud;
import com.yinclient.moderno.module.Modules;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.moderno.ui.MainMenuView;
import com.yinclient.moderno.ui.MenuView;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.Setting;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Ponto central: módulos, perfil, tecla do menu e desenho do HUD. */
public final class YinCore {

    /** Espera, em ticks, depois da última mudança antes de gravar. */
    private static final int SAVE_DELAY = 20;

    private final Platform platform;
    /** O perfil de sempre; os demais são os prontos. */
    public static final String STANDARD = "Padrão";

    private final Path directory;
    private Config config;
    private String profile;
    private final List<YinModule> modules;
    private boolean menuKeyWasDown;
    private int saveIn = -1;
    private final ServerProfiles servers;
    private String lastServer;

    public YinCore(Platform platform) {
        this.platform = platform;
        com.yinclient.moderno.ui.Shapes.use(platform);
        directory = platform.configDirectory().resolve("yinclient");
        servers = new ServerProfiles(directory);
        profile = activeProfile();
        config = configOf(profile);
        modules = Collections.unmodifiableList(Modules.create(platform));
        config.load(modules);
        applyAppearance();
        Hooks.attach(this);
        for (YinModule module : modules) {
            module.onChange(this::changed);
            for (Setting<?> setting : module.settings()) {
                watch(setting);
            }
        }
    }

    /** Abre a tela inicial do client, se algum módulo a pede e a do jogo está aberta. */
    public boolean openTitle() {
        for (YinModule module : modules) {
            if (module.isEnabled() && module.replacesTitle()) {
                platform.open(new MainMenuView(this));
                return true;
            }
        }
        return false;
    }

    public String profile() {
        return profile;
    }

    private Config configOf(String name) {
        for (Preset preset : Preset.values()) {
            if (preset.title().equals(name)) {
                return new Config(directory, "perfil-" + preset.name().toLowerCase(Locale.ROOT));
            }
        }
        return new Config(directory, "perfil");
    }

    private String activeProfile() {
        try {
            String name = new String(Files.readAllBytes(directory.resolve("ativo.txt")), StandardCharsets.UTF_8)
                    .trim();
            for (Preset preset : Preset.values()) {
                if (preset.title().equals(name)) {
                    return name;
                }
            }
        } catch (IOException e) {
            // Sem escolha gravada, vale o perfil padrão.
        }
        return STANDARD;
    }

    /**
     * Troca de perfil, guardando o atual antes. Um perfil pronto é montado na primeira vez; depois
     * disso os ajustes feitos nele são mantidos.
     *
     * @param preset o perfil pronto, ou {@code null} para o padrão.
     * @return falso quando o perfil atual não pôde ser gravado e a troca foi cancelada.
     */
    public boolean useProfile(Preset preset) {
        String name = preset == null ? STANDARD : preset.title();
        if (name.equals(profile)) {
            return true;
        }
        if (!config.save(modules)) {
            return false;
        }
        Config next = configOf(name);
        if (next.exists()) {
            for (YinModule module : modules) {
                if (Preset.PERSONAL.contains(module.name())) {
                    continue;
                }
                module.setEnabled(false);
                module.resetSettings();
            }
            next.load(modules);
            applyAppearance();
        } else if (preset != null) {
            build(preset);
        }
        config = next;
        profile = name;
        save();
        try {
            Files.write(directory.resolve("ativo.txt"), name.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível lembrar o perfil: " + e.getMessage());
        }
        return true;
    }

    /** O servidor em que se está jogando, ou {@code null}. */
    public String currentServer() {
        return platform.inWorld() ? platform.serverAddress() : null;
    }

    public boolean boundHere() {
        String server = currentServer();
        return server != null && profile.equals(servers.profileFor(server));
    }

    /** Fixa o perfil em uso neste servidor, ou desfaz. */
    public void toggleServerProfile() {
        String server = currentServer();
        if (server != null) {
            servers.bind(server, boundHere() ? null : profile);
        }
    }

    /** Troca o perfil só ao entrar: o que for escolhido depois, à mão, fica. */
    private void followServer() {
        String server = platform.serverAddress();
        if (server == null || platform.titleOpen()) {
            lastServer = null;
        } else if (platform.inWorld() && !server.equals(lastServer)) {
            lastServer = server;
            String wanted = servers.profileFor(server);
            if (wanted == null) {
                return;
            }
            Preset preset = null;
            for (Preset each : Preset.values()) {
                if (each.title().equals(wanted)) {
                    preset = each;
                }
            }
            if (preset != null || STANDARD.equals(wanted)) {
                useProfile(preset);
            }
        }
    }

    /** Aplica as cores escolhidas na Aparência, depois de carregar um perfil. */
    private void applyAppearance() {
        for (YinModule module : modules) {
            if (module instanceof AppearanceModule) {
                ((AppearanceModule) module).applyTheme();
            }
        }
    }

    /** Aparência pessoal e escolhas como o Discord ficam; o restante volta ao de fábrica. */
    private void build(Preset preset) {
        for (YinModule module : modules) {
            if (Preset.PERSONAL.contains(module.name())) {
                continue;
            }
            module.setEnabled(false);
            module.resetSettings();
            if (preset == Preset.DESEMPENHO && module.name().equals("FPS Boost")) {
                for (Setting<?> setting : module.settings()) {
                    if (setting.getName().equals("Sem luz suave") || setting.getName().equals("Poucas partículas")) {
                        ((BooleanSetting) setting).set(true);
                    }
                }
            }
            module.setEnabled(preset.modules().contains(module.name()));
        }
    }

    private <T> void watch(Setting<T> setting) {
        setting.addListener(value -> changed());
    }

    private void changed() {
        saveIn = SAVE_DELAY;
    }

    public Platform platform() {
        return platform;
    }

    public List<YinModule> modules() {
        return modules;
    }

    public void tick() {
        if (platform.titleOpen()) {
            openTitle();
        }
        followServer();
        boolean down = platform.menuKeyDown();
        if (down && !menuKeyWasDown && platform.inWorld() && !platform.screenOpen()) {
            platform.open(new MenuView(this));
        }
        menuKeyWasDown = down;
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.tick();
            }
            if (module instanceof com.yinclient.moderno.module.CustomFont) {
                ((com.yinclient.moderno.module.CustomFont) module).sync();
            }
        }
        if (saveIn > 0 && --saveIn == 0) {
            save();
        }
    }

    /** Grava agora, se houver mudança pendente. */
    public void flush() {
        if (saveIn >= 0) {
            save();
        }
    }

    /** Grava o perfil e desfaz o que os módulos mudaram no jogo. */
    public void shutdown() {
        flush();
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.shutdown();
            }
        }
    }

    private void save() {
        saveIn = config.save(modules) ? -1 : SAVE_DELAY * 10;
    }

    /** Chamado a cada quadro do HUD. */
    public void renderHud(Canvas canvas, int width, int height) {
        boolean visible = platform.inWorld() && !platform.hudHidden();
        for (YinModule module : modules) {
            if (module.isEnabled()) {
                module.frame();
                if (visible) {
                    module.overlay(canvas, width, height);
                }
                if (visible && module instanceof Hud && ((Hud) module).visibleInGame()) {
                    ((Hud) module).draw(canvas, width, height);
                }
            }
        }
    }
}
