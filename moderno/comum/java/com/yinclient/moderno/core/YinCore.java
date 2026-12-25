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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Ponto central: módulos, perfil, tecla do menu e desenho do HUD. */
public final class YinCore {

    /** Espera, em ticks, depois da última mudança antes de gravar. */
    private static final int SAVE_DELAY = 20;
    private static final String CUSTOM = "perfil-custom-";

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
    private boolean iconSet;
    private final com.yinclient.moderno.ui.Toasts toasts = new com.yinclient.moderno.ui.Toasts();
    private String lastServer;
    /** Perfil recém-montado: os elementos são arrumados no primeiro quadro em que der para medi-los. */
    private boolean arrangePending;
    private final java.util.function.Supplier<String> updateStatus;

    /** Aviso de versão nova baixada, ou vazio. */
    public String updateStatus() {
        return updateStatus.get();
    }

    public AppearanceModule appearance() {
        for (YinModule module : modules) {
            if (module instanceof AppearanceModule) {
                return (AppearanceModule) module;
            }
        }
        throw new IllegalStateException("Sem o módulo de Aparência");
    }

    public YinCore(Platform platform) {
        this.platform = platform;
        com.yinclient.moderno.ui.Shapes.use(platform);
        directory = platform.configDirectory().resolve("yinclient");
        servers = new ServerProfiles(directory);
        profile = activeProfile();
        config = configOf(profile);
        modules = Collections.unmodifiableList(Modules.create(platform));
        arrangePending = !config.exists();
        config.load(modules);
        applyAppearance();
        updateStatus = platform.startUpdate(() -> appearance().updatesItself());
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
            if (module.replacesTitle()) {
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
        return new Config(directory, STANDARD.equals(name) ? "perfil" : CUSTOM + name);
    }

    /** Os perfis criados pelo jogador, em ordem alfabética. */
    public List<String> customProfiles() {
        List<String> names = new ArrayList<>();
        String[] files = directory.toFile().list();
        for (String file : files == null ? new String[0] : files) {
            if (file.startsWith(CUSTOM) && file.endsWith(".json") && !file.endsWith(".backup.json")) {
                names.add(file.substring(CUSTOM.length(), file.length() - ".json".length()));
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** O nome pronto para virar arquivo, ou {@code null} se está vazio ou já é de outro perfil. */
    private String freeName(String typed) {
        String name = typed.replaceAll("[\\\\/:*?\"<>|.\\p{Cntrl}]", "").trim();
        if (name.isEmpty() || name.equalsIgnoreCase(STANDARD)) {
            return null;
        }
        for (Preset preset : Preset.values()) {
            if (preset.title().equalsIgnoreCase(name)) {
                return null;
            }
        }
        for (String other : customProfiles()) {
            if (other.equalsIgnoreCase(name)) {
                return null;
            }
        }
        return name;
    }

    /** Cria um perfil com tudo como está agora e passa a usá-lo. */
    public boolean createProfile(String typed) {
        return createProfile(typed, false);
    }

    /** @param blank começa do zero: módulos desligados e opções de fábrica, menos as escolhas pessoais. */
    public boolean createProfile(String typed, boolean blank) {
        String name = freeName(typed);
        if (name == null || !config.save(modules)) {
            return false;
        }
        if (blank) {
            for (YinModule module : modules) {
                if (!Preset.PERSONAL.contains(module.name()) && !module.hidden()) {
                    module.setEnabled(false);
                    module.resetSettings();
                }
            }
        }
        Config next = configOf(name);
        if (!next.save(modules)) {
            return false;
        }
        config = next;
        profile = name;
        remember(name);
        return true;
    }

    private static final long MAX_IMPORT_BYTES = 1024 * 1024;
    /** Um perfil de outra pessoa não pode começar enviando mensagens nem publicando por você. */
    private static final String[] OFF_ON_IMPORT = {"AutoGG", "AutoTexto", "AutoText", "Discord RPC"};

    private Path fileOf(String name) {
        return directory.resolve((STANDARD.equals(name) ? "perfil" : CUSTOM + name) + ".json");
    }

    /** Copia um perfil (o padrão ou um seu) com um nome livre. */
    public boolean duplicate(String source) {
        if (source.equals(profile) && !config.save(modules)) {
            return false;
        }
        String name = null;
        for (int i = 1; name == null && i < 100; i++) {
            name = freeName(source + " cópia" + (i == 1 ? "" : " " + i));
        }
        try {
            Files.copy(fileOf(source), fileOf(name));
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível duplicar o perfil: " + e.getMessage());
            return false;
        }
    }

    /** Pasta usada para trocar perfis com outras pessoas. */
    public Path sharedDirectory() {
        Path shared = directory.resolve("compartilhados");
        try {
            Files.createDirectories(shared);
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível criar a pasta compartilhada: " + e.getMessage());
        }
        return shared;
    }

    public List<String> sharedProfiles() {
        List<String> names = new ArrayList<>();
        String[] files = sharedDirectory().toFile().list();
        for (String file : files == null ? new String[0] : files) {
            if (file.endsWith(".json")) {
                names.add(file);
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** @return o nome do arquivo gravado na pasta compartilhada, sem sobrescrever outro; nulo se falhou. */
    public String share(String source) {
        if (source.equals(profile) && !config.save(modules)) {
            return null;
        }
        Path target = sharedDirectory().resolve(source + ".json");
        for (int i = 2; Files.exists(target); i++) {
            target = sharedDirectory().resolve(source + " " + i + ".json");
        }
        try {
            Files.copy(fileOf(source), target);
            return target.getFileName().toString();
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível exportar o perfil: " + e.getMessage());
            return null;
        }
    }

    /** @return o nome do perfil criado, ou {@code null} se o arquivo não serve. */
    public String importShared(String file) {
        if (!sharedProfiles().contains(file)) {
            return null;
        }
        Path source = sharedDirectory().resolve(file);
        String base = file.substring(0, file.length() - ".json".length()).replaceAll("[^\\p{L}\\p{N} _-]", " ").trim();
        base = base.isEmpty() ? "importado" : base.substring(0, Math.min(26, base.length())).trim();
        String name = freeName(base);
        for (int i = 2; name == null && i < 100; i++) {
            name = freeName(base + " " + i);
        }
        try {
            if (Files.size(source) > MAX_IMPORT_BYTES) {
                return null;
            }
            com.google.gson.JsonObject saved = com.google.gson.JsonParser
                    .parseString(new String(Files.readAllBytes(source), StandardCharsets.UTF_8)).getAsJsonObject();
            for (String module : OFF_ON_IMPORT) {
                if (saved.has(module) && saved.get(module).isJsonObject()) {
                    saved.getAsJsonObject(module).addProperty("ligado", false);
                }
            }
            Files.write(fileOf(name), new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(saved)
                    .getBytes(StandardCharsets.UTF_8));
            return name;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível importar o perfil: " + e.getMessage());
            return null;
        }
    }

    /** Muda o nome do perfil em uso; só os criados pelo jogador. */
    public boolean renameProfile(String typed) {
        String old = profile;
        if (!customProfiles().contains(old) || !createProfile(typed)) {
            return false;
        }
        configOf(old).delete();
        return true;
    }

    /** Apaga o perfil em uso e volta ao padrão; o padrão e os prontos ficam. */
    public boolean deleteProfile() {
        String old = profile;
        if (!customProfiles().contains(old) || !useProfile(STANDARD)) {
            return false;
        }
        configOf(old).delete();
        return true;
    }

    private void remember(String name) {
        try {
            Files.write(directory.resolve("ativo.txt"), name.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[Yin Client] Não foi possível lembrar o perfil: " + e.getMessage());
        }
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
            if (customProfiles().contains(name)) {
                return name;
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
        return useProfile(preset == null ? STANDARD : preset.title());
    }

    /** Como {@link #useProfile(Preset)}, também para os perfis criados pelo jogador. */
    public boolean useProfile(String name) {
        Preset preset = null;
        for (Preset each : Preset.values()) {
            if (each.title().equals(name)) {
                preset = each;
            }
        }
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
            arrangePending = true;
        }
        config = next;
        profile = name;
        save();
        remember(name);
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
            boolean known = STANDARD.equals(wanted) || customProfiles().contains(wanted);
            for (Preset each : Preset.values()) {
                known |= each.title().equals(wanted);
            }
            if (known) {
                useProfile(wanted);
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
        // No primeiro tick, depois de o jogo já ter posto o ícone dele.
        if (!iconSet) {
            iconSet = true;
            WindowIcon.apply();
        }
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
            if (module.pollShortcut(platform) && toastsOn()) {
                toasts.add(module.name(), module.isEnabled());
            }
            if (module.isEnabled()) {
                module.tick();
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

    private boolean toastsOn() {
        for (YinModule module : modules) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).showToasts();
            }
        }
        return false;
    }

    /** O botão do menu de pausa. */
    public void openMenu() {
        platform.open(new MenuView(this));
    }

    /** Os botões do menu de pausa, na ordem em que aparecem. */
    public String[] pauseLabels() {
        return new String[]{"Yin Mods", "HUD Editor", "Cosméticos",
                "Mods (" + com.yinclient.moderno.ui.ExternalModsView.installed().size() + ")"};
    }

    public void openPause(int button) {
        if (button == 1) {
            platform.open(new com.yinclient.moderno.ui.HudEditorView(this));
            return;
        }
        if (button == 3) {
            platform.open(new com.yinclient.moderno.ui.ExternalModsView(platform, () -> platform.open(null)));
            return;
        }
        if (button == 2) {
            for (YinModule module : modules) {
                if (module instanceof com.yinclient.module.impl.visual.cosmetics.YinCosmetics) {
                    platform.open(new com.yinclient.moderno.ui.CosmeticsView(platform,
                            (com.yinclient.module.impl.visual.cosmetics.YinCosmetics) module,
                            () -> platform.open(null)));
                    return;
                }
            }
        }
        openMenu();
    }

    private long menuDrawnAt;

    /** O menu avisa a cada quadro; com ele aberto o HUD sai da frente, como na 1.8.9. */
    public void menuDrawn() {
        menuDrawnAt = System.nanoTime();
    }

    /** Chamado a cada quadro do HUD. */
    public void renderHud(Canvas canvas, int width, int height) {
        Hud.gui = platform.guiScale();
        boolean visible = platform.inWorld() && !platform.hudHidden()
                && !(platform.screenOpen() && System.nanoTime() - menuDrawnAt < 500_000_000L);
        if (visible && arrangePending) {
            arrangePending = false;
            List<Hud> huds = new ArrayList<>();
            for (YinModule module : modules) {
                if (module instanceof Hud) {
                    huds.add((Hud) module);
                }
            }
            Hud.arrange(huds, canvas, width, height);
        }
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
        if (visible) {
            toasts.draw(canvas, width, height);
        }
    }
}
