package com.yinclient.core;

import com.yinclient.YinClient;
import com.yinclient.render.NameBadge;
import com.yinclient.staff.common.Role;
import net.minecraft.entity.Entity;
import com.yinclient.account.AccountList;
import com.yinclient.account.MicrosoftLogin;
import com.yinclient.account.SessionSwitcher;
import com.yinclient.skin.OfflineSkins;
import com.yinclient.update.AutoUpdate;
import net.minecraftforge.fml.common.Loader;
import com.yinclient.module.impl.visual.cosmetics.CosmeticAccess;
import com.yinclient.module.impl.visual.cosmetics.Cosmetics;
import com.yinclient.module.ModuleManager;
import com.yinclient.module.impl.visual.ChatBackground;
import com.yinclient.module.impl.visual.HealthTags;
import com.yinclient.module.impl.visual.NickDisplay;
import com.yinclient.staff.client.MinecraftGame;
import com.yinclient.staff.client.SkinShare;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.client.StaffCommands;
import com.yinclient.module.impl.utility.ChatWindow;
import com.yinclient.module.impl.utility.GlobalChatModule;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.client.StaffTags;
import com.yinclient.staff.client.TeamList;
import net.minecraft.client.network.NetworkPlayerInfo;
import com.yinclient.ui.staff.StaffLoginScreen;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import com.yinclient.module.impl.utility.ScreenshotUploader;
import com.yinclient.module.impl.utility.DiscordRpc;
import com.yinclient.module.impl.utility.SpotifyIntegration;
import com.yinclient.module.impl.pvp.TabEditor;
import com.yinclient.module.impl.pvp.Cooldowns;
import com.yinclient.module.impl.utility.AutoText;
import com.yinclient.module.impl.performance.ChunkAnimator;
import com.yinclient.module.impl.visual.MotionBlur;
import com.yinclient.module.impl.visual.GlintColorizer;
import com.yinclient.module.impl.pvp.ItemPhysics;
import com.yinclient.module.impl.pvp.AutoRespawn;
import com.yinclient.module.impl.utility.Minimap;
import com.yinclient.module.impl.utility.PackDisplay;
import com.yinclient.module.impl.utility.CpsLimiter;
import com.yinclient.module.impl.utility.AutoFriend;
import com.yinclient.module.impl.visual.OldAnimations;
import com.yinclient.module.impl.utility.Waypoints;
import com.yinclient.module.impl.utility.QuickPlay;
import com.yinclient.module.impl.utility.AutoWho;
import com.yinclient.module.impl.utility.AutoTip;
import com.yinclient.module.impl.utility.NickHider;
import com.yinclient.module.impl.visual.Freelook;
import com.yinclient.module.impl.performance.FpsBoost;
import com.yinclient.module.impl.performance.EntityCulling;
import com.yinclient.module.impl.performance.FpsDisplay;
import com.yinclient.module.impl.performance.ParticleLimiter;
import com.yinclient.module.impl.performance.RenderDistanceLimiter;
import com.yinclient.module.impl.performance.SmartAnimations;
import com.yinclient.module.impl.pvp.ArmorStatus;
import com.yinclient.module.impl.pvp.BlockOverlay;
import com.yinclient.module.impl.pvp.Bossbar;
import com.yinclient.module.impl.pvp.ComboCounter;
import com.yinclient.module.impl.pvp.CpsCounter;
import com.yinclient.module.impl.pvp.Crosshair;
import com.yinclient.module.impl.pvp.Hitboxes;
import com.yinclient.module.impl.pvp.HurtCam;
import com.yinclient.module.impl.pvp.Keystrokes;
import com.yinclient.module.impl.pvp.MouseStrokes;
import com.yinclient.module.impl.pvp.PingDisplay;
import com.yinclient.module.impl.pvp.PotionStatus;
import com.yinclient.module.impl.pvp.ReachDisplay;
import com.yinclient.module.impl.pvp.Scoreboard;
import com.yinclient.module.impl.pvp.ToggleSneakSprint;
import com.yinclient.module.impl.utility.AutoGG;
import com.yinclient.module.impl.utility.BiomeDisplay;
import com.yinclient.module.impl.utility.Coordinates;
import com.yinclient.module.impl.utility.DirectionHud;
import com.yinclient.module.impl.utility.ServerAddress;
import com.yinclient.module.impl.utility.SessionTimer;
import com.yinclient.module.impl.utility.WorldInfo;
import com.yinclient.module.impl.visual.ClearGlass;
import com.yinclient.module.impl.visual.ClearWater;
import com.yinclient.module.impl.visual.Fullbright;
import com.yinclient.module.impl.visual.MinimalViewBobbing;
import com.yinclient.module.impl.visual.TimeChanger;
import com.yinclient.module.impl.visual.WeatherChanger;
import com.yinclient.module.impl.visual.Zoom;
import com.yinclient.profile.ProfileManager;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.Toasts;
import com.yinclient.module.impl.visual.FovChanger;
import com.yinclient.module.impl.utility.FlightSpeed;
import com.yinclient.ui.clickgui.ClickGuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.Display;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Coordena o ciclo de vida do client: onStart, onTick, onRender e onShutdown. */
public final class ClientCore {

    private static final ClientCore INSTANCE = new ClientCore();

    private final Logger logger = LogManager.getLogger("YinClient");
    private final ModuleManager modules = new ModuleManager();
    private final Appearance appearance = new Appearance();
    private final HealthTags health = new HealthTags();
    private final Cosmetics cosmetics = new Cosmetics();
    private final Toasts toasts = new Toasts();
    private final ScreenshotUploader screenshots = new ScreenshotUploader();
    private final DiscordRpc discord = new DiscordRpc();
    private Waypoints waypoints;
    private final TabEditor tabEditor = new TabEditor(this::isClientUser);
    private final GlobalChatModule chatModule = new GlobalChatModule();
    private boolean hadWorld;
    private final List<ChatWindow> chatWindows = new ArrayList<ChatWindow>();
    private StaffService staff;
    private Badges badges;
    private GlobalChat globalChat;
    /** Linhas do chat global esperando o jogador entrar em um mundo. */
    private TeamList team;
    private CosmeticAccess access;
    private AccountList accounts;
    private SessionSwitcher sessions;
    private OfflineSkins skins;
    private SkinShare skinShare;
    private int skinTicks;
    private AutoUpdate update;
    private final MicrosoftLogin microsoft = new MicrosoftLogin();
    /** Avisos da equipe esperando o jogador entrar em um mundo. */
    private final List<String> notices = new ArrayList<String>();
    private String lastServer;
    private boolean askPassword;
    private ProfileManager profiles;
    private boolean started;

    private ClientCore() {
    }

    public static ClientCore getInstance() {
        return INSTANCE;
    }

    public ModuleManager getModules() {
        return modules;
    }

    public StaffService getStaff() {
        return staff;
    }

    public GlobalChat getGlobalChat() {
        return globalChat;
    }

    public AccountList getAccounts() {
        return accounts;
    }

    public SessionSwitcher getSessions() {
        return sessions;
    }

    /** Skins escolhidas para contas offline; {@code null} antes de o client iniciar. */
    public OfflineSkins getSkins() {
        return skins;
    }

    /** Aviso sobre uma versão nova; vazio quando não há. */
    public String updateStatus() {
        return update == null ? "" : update.status();
    }

    public MicrosoftLogin getMicrosoft() {
        return microsoft;
    }

    /** A identidade na rede do client precisa acompanhar a conta escolhida. */
    public void onAccountChanged() {
        staff.accountChanged();
    }

    public Cosmetics getCosmetics() {
        return cosmetics;
    }

    public Appearance getAppearance() {
        return appearance;
    }

    public ProfileManager getProfiles() {
        return profiles;
    }

    /** O ícone de um jogador na lista do Tab, ou {@code null}. */
    public NameBadge.Icon tabBadge(NetworkPlayerInfo info) {
        return badges == null ? null : badges.tabBadge(info);
    }

    /** O ícone da própria conta, ou {@code null}. */
    public NameBadge.Icon ownBadge() {
        return badges == null ? null : badges.ownBadge();
    }

    /** Depois de o jogo desenhar um nome: acrescenta o ícone do jogador. */
    public void onNameLabel(Entity entity, String text, double x, double y, double z, int maxDistance) {
        if (started) {
            badges.onNameLabel(entity, text, x, y, z, maxDistance);
        }
    }

    private boolean isClientUser(String name) {
        return staff != null && staff.isUser(name);
    }

    public void onStart() {
        if (started) {
            return;
        }
        started = true;
        registerModules();
        profiles = new ProfileManager(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"), modules);
        profiles.load();
        modules.setKeyListener(module -> {
            if (appearance.showToasts()) {
                toasts.add(module.getName(), module.isEnabled());
            }
        });
        sessions = new SessionSwitcher();
        accounts = new AccountList(new File(Minecraft.getMinecraft().mcDataDir, "yinclient/accounts.json"));
        try {
            accounts.load();
        } catch (IOException e) {
            logger.warn("Lista de contas ilegível", e);
        }
        team = new TeamList(staffSetting("lista"));
        access = new CosmeticAccess(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"));
        cosmetics.restrict(access);
        skins = new OfflineSkins(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"), access::isSuspended);
        staff = new StaffService(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"), staffSetting("servidor"),
                new MinecraftGame(), notices::add, tabEditor.sharesPresence());
        badges = new Badges(staff, team, access, tabEditor);
        skinShare = new SkinShare(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"), staff, notices::add);
        staff.onSkinPackets(skinShare::receive);
        globalChat = new GlobalChat(staff, new GlobalChat.View() {
            @Override
            public void mentioned() {
                float volume = chatModule.mentionVolume();
                Minecraft mc = Minecraft.getMinecraft();
                if (volume > 0 && mc.thePlayer != null) {
                    mc.getSoundHandler().playSound(new net.minecraft.client.audio.PositionedSoundRecord(
                            new net.minecraft.util.ResourceLocation("random.orb"), volume, 1.4F,
                            (float) mc.thePlayer.posX, (float) mc.thePlayer.posY, (float) mc.thePlayer.posZ));
                }
            }

            @Override
            public String playerName() {
                return Minecraft.getMinecraft().getSession().getUsername();
            }

            @Override
            public String icon(Role role) {
                return GlobalChat.iconOf(role);
            }
        });
        globalChat.windows.size = new ChatSize();
        chatModule.connect(globalChat.windows);
        for (ChatWindow window : chatWindows) {
            window.attach(globalChat.windows);
        }
        skins.connect(skinShare);
        // Chamado durante o carregamento do próprio mod: o recipiente ativo é o do client.
        update = new AutoUpdate(new File(Minecraft.getMinecraft().mcDataDir, "yinclient/atualizacao"),
                Loader.instance().activeModContainer().getSource(), YinClient.VERSION);
        update.start(appearance::updatesItself);
        MinecraftForge.EVENT_BUS.register(new EventRouter(this));
        MinecraftForge.EVENT_BUS.register(new MenuHooks(this));
        // Sem a versão no título, o Discord e o Windows reconhecem sempre a mesma janela.
        Display.setTitle(YinClient.NAME + " | Minecraft 1.8.9");
        WindowIcon.apply(logger);
        logger.info("Yin Client iniciado, perfil " + profiles.getActiveName());
    }

    private void registerModules() {
        modules.register(new ToggleSneakSprint());
        modules.register(new Fullbright());
        modules.register(new Keystrokes());
        modules.register(new CpsCounter());
        modules.register(new Coordinates());
        modules.register(new ArmorStatus());
        modules.register(new PotionStatus());
        modules.register(new PingDisplay());
        modules.register(new SessionTimer());
        modules.register(new Zoom());
        modules.register(new BiomeDisplay());
        modules.register(new DirectionHud());
        modules.register(new ServerAddress());
        modules.register(new TimeChanger());
        modules.register(new WeatherChanger());
        modules.register(new HurtCam());
        modules.register(new BlockOverlay());
        modules.register(new FpsBoost());
        modules.register(new FpsDisplay());
        modules.register(new ParticleLimiter());
        modules.register(new EntityCulling());
        modules.register(new SmartAnimations());
        modules.register(new RenderDistanceLimiter());
        modules.register(new ReachDisplay());
        modules.register(new ComboCounter());
        modules.register(new Hitboxes());
        modules.register(new Crosshair());
        modules.register(new Bossbar());
        modules.register(new Scoreboard());
        modules.register(health);
        modules.register(new MouseStrokes());
        modules.register(new ClearWater());
        modules.register(new ClearGlass());
        modules.register(new MinimalViewBobbing());
        modules.register(new WorldInfo());
        modules.register(new AutoGG());
        modules.register(new AutoText());
        modules.register(new AutoTip());
        modules.register(new AutoWho());
        modules.register(new QuickPlay());
        waypoints = new Waypoints(new File(Minecraft.getMinecraft().mcDataDir, "yinclient"));
        modules.register(waypoints);
        modules.register(new OldAnimations());
        modules.register(new AutoFriend());
        modules.register(new CpsLimiter());
        modules.register(new PackDisplay());
        modules.register(new Minimap());
        modules.register(new AutoRespawn());
        modules.register(new ItemPhysics());
        modules.register(new GlintColorizer());
        modules.register(new MotionBlur());
        modules.register(new ChunkAnimator());
        modules.register(new Cooldowns());
        modules.register(new Freelook());
        modules.register(new NickHider());
        modules.register(new NickDisplay());
        modules.register(new ChatBackground());
        modules.register(cosmetics);
        modules.register(new FovChanger());
        modules.register(new FlightSpeed());
        modules.register(screenshots);
        modules.register(discord);
        modules.register(new SpotifyIntegration());
        modules.register(tabEditor);
        modules.register(chatModule);
        for (int number = 1; number <= com.yinclient.staff.client.ChatWindows.MAX; number++) {
            ChatWindow window = chatModule.window(number);
            chatWindows.add(window);
            modules.register(window);
        }
        // Fora do catálogo: guarda no perfil a aparência dos menus.
        modules.register(appearance);
    }

    /** Endereço do servidor conectado, ou {@code null} fora do multiplayer. */
    public static String currentServer() {
        Minecraft mc = Minecraft.getMinecraft();
        return mc.getCurrentServerData() != null && mc.getNetHandler() != null && !mc.isSingleplayer()
                ? mc.getCurrentServerData().serverIP : null;
    }

    /** Troca o perfil só ao entrar: o que for escolhido depois, à mão, fica. */
    private void followServer() {
        String server = currentServer();
        if (server != null && !server.equals(lastServer)) {
            String profile = profiles.profileFor(server);
            if (profile != null && !profile.equals(profiles.getActiveName())) {
                try {
                    profiles.switchTo(profile);
                    notices.add("Perfil deste servidor: " + profile);
                } catch (IOException | IllegalArgumentException e) {
                    logger.warn("Não foi possível usar o perfil " + profile + " neste servidor", e);
                }
            }
        }
        lastServer = server;
    }

    /** Todo tick, inclusive nos menus. */
    public void onClientTick() {
        followServer();
        staff.setListed(tabEditor.sharesPresence());
        staff.tick();
        globalChat.configure(chatModule.isEnabled());
        Minecraft game = Minecraft.getMinecraft();
        // O menu inicial do Yin não é o do jogo, que era quem limpava: sem isto o chat e o título do
        // servidor anterior seguem para o próximo.
        if (game.theWorld != null) {
            hadWorld = true;
        } else if (hadWorld) {
            hadWorld = false;
            game.ingameGUI.getChatGUI().clearChatMessages();
            game.ingameGUI.displayTitle(null, null, -1, -1, -1);
        }
        globalChat.windows.server(game.theWorld == null ? null
                : game.getCurrentServerData() == null ? "" : game.getCurrentServerData().serverIP);
        if (globalChat.windows.takeRearranged()) {
            profiles.save();
        }
        for (ChatWindow window : chatWindows) {
            window.setEnabled(window.chosen());
        }
        net.minecraft.client.gui.GuiScreen open = Minecraft.getMinecraft().currentScreen;
        if (globalChat.windows.takeScreenRequest() && open instanceof net.minecraft.client.gui.GuiChat) {
            com.yinclient.ui.staff.YinChatScreen.openStudio();
        }
        globalChat.style(chatModule.showDiscord(), chatModule.showTime());
        globalChat.tick();
        // Duas vezes por segundo, para ficar longe do limite de pedidos do servidor.
        if (++skinTicks >= 10) {
            skinTicks = 0;
            skinShare.tick(Minecraft.getMinecraft().getSession().getUsername(), skins.outgoing(), skins.present());
        }
        team.tick();
        net.minecraft.util.Session session = Minecraft.getMinecraft().getSession();
        if (!access.isSuspended() && team.isBlocked(session.getUsername(), session.getProfile().getId())) {
            access.suspend(session.getUsername());
            notices.add("O acesso aos cosméticos foi retirado desta instalação por mau uso.");
        }
        screenshots.clientTick();
        discord.clientTick(notices::add);
        profiles.tick();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        for (String notice : notices) {
            mc.thePlayer.addChatMessage(new ChatComponentText("\u00a79[Yin]\u00a7r " + notice));
        }
        notices.clear();
        // Aberta no tick seguinte porque o chat fecha a tela logo depois do comando.
        if (askPassword && mc.currentScreen == null) {
            askPassword = false;
            mc.displayGuiScreen(new StaffLoginScreen());
        }
    }

    /** @return verdadeiro se a mensagem era um comando do client e não deve ser enviada. */
    public boolean onChatCommand(String message) {
        if (screenshots.handleCommand(message) || waypoints.handleCommand(message)) {
            return true;
        }
        return StaffCommands.handle(message, new StaffCommands.Actions() {
            @Override
            public void login(String password) {
                if (password.isEmpty()) {
                    askPassword = true;
                } else {
                    staff.login(password);
                }
            }

            @Override
            public void logout() {
                staff.logout();
            }

            @Override
            public void tag(String text) {
                staff.setTag(text);
            }

            @Override
            public void help() {
                showHelp();
            }

            @Override
            public void skin(String command, String argument) {
                skinShare.command(command, argument);
            }

            @Override
            public void server(String address) {
                try {
                    staff.useServer(address);
                } catch (IllegalArgumentException e) {
                    notices.add("Uso: /servidorstaff <endereço:porta>");
                }
            }
        });
    }

    /** A lista de comandos, só na tela de quem pediu. */
    private void showHelp() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        StaffService.Member active = staff.getSelf();
        for (String line : StaffCommands.help(active == null ? Role.MEMBRO : active.role)) {
            mc.thePlayer.addChatMessage(new ChatComponentText(line));
        }
    }

    private String staffSetting(String key) {
        Properties properties = new Properties();
        try (InputStream in = ClientCore.class.getResourceAsStream("/yinclient-equipe.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            logger.warn("Configuração de equipe ilegível", e);
        }
        return properties.getProperty(key, "").trim();
    }

    public IChatComponent onScreenshot(IChatComponent message) {
        return started ? screenshots.onSaved(message) : message;
    }

    public float modifyFov(float fov) {
        return modules.modifyFov(fov);
    }

    public void onMouseClick(int button) {
        modules.mouseClick(button);
    }

    /** Chamado uma vez por tick, somente com jogador e mundo carregados. */
    public void onTick() {
        modules.tick();
    }

    /** Tecla pressionada no jogo, sem nenhuma tela aberta. */
    public void onKeyPressed(int key) {
        if (key == appearance.menuKey()) {
            Minecraft.getMinecraft().displayGuiScreen(new ClickGuiScreen(modules, profiles));
            return;
        }
        if (chatModule.isEnabled() && key != KeybindSetting.NONE && key == chatModule.openKey()
                && globalChat != null && globalChat.windows.pinned(false)) {
            com.yinclient.ui.staff.YinChatScreen.open(GlobalChat.GLOBAL, "");
            return;
        }
        modules.handleKey(key);
    }

    /** A última mensagem entregue cita o jogador e deve ganhar a marca. */
    public boolean highlightChat() {
        return globalChat != null && globalChat.windows.takeHighlight();
    }

    /** O tamanho do chat do jogo, mexido pelo menu da aba "Servidor". */
    private static final class ChatSize implements com.yinclient.staff.client.ChatWindows.Size {
        @Override
        public double get(int which) {
            net.minecraft.client.settings.GameSettings options = Minecraft.getMinecraft().gameSettings;
            return which == 0 ? options.chatScale : which == 1 ? options.chatWidth : options.chatHeightFocused;
        }

        @Override
        public void set(int which, double value) {
            Minecraft mc = Minecraft.getMinecraft();
            if (which == 0) {
                mc.gameSettings.chatScale = (float) value;
            } else if (which == 1) {
                mc.gameSettings.chatWidth = (float) value;
            } else {
                mc.gameSettings.chatHeightFocused = (float) value;
            }
            mc.ingameGUI.getChatGUI().refreshChat();
        }

        @Override
        public int bottom() {
            return 28;
        }

        @Override
        public void done() {
            Minecraft.getMinecraft().gameSettings.saveOptions();
        }
    }

    /** Entrega a mensagem do servidor às janelas separadas; verdadeiro para tirá-la do chat principal. */
    public boolean routeChat(String plain, String formatted) {
        if (globalChat == null || !chatModule.isEnabled()) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        java.util.List<String> online = new java.util.ArrayList<String>();
        if (mc.thePlayer != null) {
            for (NetworkPlayerInfo info : mc.thePlayer.sendQueue.getPlayerInfoMap()) {
                online.add(info.getGameProfile().getName());
            }
        }
        boolean hide = globalChat.windows.receive(plain, formatted, mc.getSession().getUsername(), online);
        if (globalChat.windows.takeChime() && mc.thePlayer != null) {
            mc.thePlayer.playSound("random.orb", 0.7F, 1.0F);
        }
        return hide;
    }


    public GlobalChatModule getChatModule() {
        return chatModule;
    }

    /** Chamado ao desenhar o overlay 2D, somente com jogador e mundo carregados. */
    public void onRender2D(float partialTicks) {
        modules.render2D(partialTicks);
    }

    /** Avisos do client, desenhados por cima de todo o resto. */
    public void onRenderTop() {
        appearance.applyTheme();
        toasts.render();
    }

    /** Chamado após o render do mundo, somente com jogador e mundo carregados. */
    public void onRender3D(float partialTicks) {
        modules.render3D(partialTicks);
        StaffTags.render(staff, team, partialTicks, health.isEnabled() ? 1.5 : 0.85);
    }

    public void onShutdown() {
        if (!started) {
            return;
        }
        started = false;
        // Salva antes da limpeza dos módulos, preservando quais estavam ativos.
        profiles.save();
        modules.shutdown();
        staff.shutdown();
        logger.info("Yin Client encerrado");
    }
}
