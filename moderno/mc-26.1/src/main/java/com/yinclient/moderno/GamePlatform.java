package com.yinclient.moderno;

import com.mojang.blaze3d.platform.InputConstants;
import com.yinclient.moderno.core.GameKey;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.game.GameBase;
import com.yinclient.moderno.ui.View;
import com.yinclient.module.impl.performance.OptionOverride;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.Optional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

final class GamePlatform extends GameBase {

    private YinCore core;
    private java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> menuSkin;

    void attach(YinCore core) {
        this.core = core;
    }

    private static Minecraft game() {
        return Minecraft.getInstance();
    }

    @Override
    protected List<OptionOverride<?>> fastGraphics(Options options) {
        // Sem o ajuste único das versões anteriores: cada efeito caro tem a sua opção.
        return Arrays.asList(
                override(options.cutoutLeaves(), value -> false),
                override(options.improvedTransparency(), value -> false),
                override(options.vignette(), value -> false),
                override(options.weatherRadius(), value -> Math.min(value, 3)),
                override(options.chunkSectionFadeInTime(), value -> 0.0),
                override(options.textureFiltering(), GameBase::lowest));
    }

    @Override
    public byte[] localSkin() {
        try {
            // No menu não há jogador: a skin vem da conta, pelo gerenciador de skins do jogo.
            ClientAsset.Texture body;
            if (game().player != null) {
                body = game().player.getSkin().body();
            } else {
                if (menuSkin == null) {
                    menuSkin = game().getSkinManager().createLookup(game().getGameProfile(), false);
                }
                body = menuSkin.get().body();
            }
            Identifier id = body.texturePath();
            if (game().getTextureManager().getTexture(id) instanceof DynamicTexture texture) {
                Path file = Files.createTempFile("yin-skin", ".png");
                try {
                    texture.getPixels().writeToFile(file);
                    return Files.readAllBytes(file);
                } finally {
                    Files.deleteIfExists(file);
                }
            }
            // Skins padrão do jogo são arquivos do pacote de recursos, não texturas baixadas.
            Optional<Resource> resource = game().getResourceManager().getResource(id);
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    return in.readAllBytes();
                }
            }
            return null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean inWorld() {
        return game().player != null && game().level != null;
    }

    @Override
    public boolean hudHidden() {
        return game().options.hideGui || game().getDebugOverlay().showDebugScreen();
    }

    @Override
    public boolean screenOpen() {
        return game().screen != null;
    }

    @Override
    public int[] chatPointer() {
        if (!com.yinclient.moderno.core.Hooks.yinChatOpen
                && !(game().screen instanceof net.minecraft.client.gui.screens.ChatScreen)) {
            return null;
        }
        var window = game().getWindow();
        int x = (int) (game().mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth());
        int y = (int) (game().mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());
        return new int[]{x, y, (org.lwjgl.glfw.GLFW.glfwGetMouseButton(game().getWindow().handle(), 0) == 1 ? 1 : 0)
                | (org.lwjgl.glfw.GLFW.glfwGetMouseButton(game().getWindow().handle(), 1) == 1 ? 2 : 0)};
    }

    @Override
    public int fps() {
        return game().getFps();
    }

    @Override
    public int ping() {
        if (!inWorld() || game().getConnection() == null) {
            return -1;
        }
        PlayerInfo info = game().getConnection().getPlayerInfo(game().player.getUUID());
        return info == null ? -1 : info.getLatency();
    }

    @Override
    public String serverAddress() {
        ServerData server = game().getCurrentServer();
        return server == null ? null : server.ip;
    }

    @Override
    public double x() {
        return game().player.getX();
    }

    @Override
    public double y() {
        return game().player.getY();
    }

    @Override
    public double z() {
        return game().player.getZ();
    }

    @Override
    public float yaw() {
        return game().player.getYRot();
    }

    private static KeyMapping mapping(GameKey key) {
        Options options = game().options;
        switch (key) {
            case FORWARD:
                return options.keyUp;
            case LEFT:
                return options.keyLeft;
            case BACK:
                return options.keyDown;
            case RIGHT:
                return options.keyRight;
            case JUMP:
                return options.keyJump;
            case ATTACK:
                return options.keyAttack;
            default:
                return options.keyUse;
        }
    }

    @Override
    public boolean keyDown(GameKey key) {
        return mapping(key).isDown();
    }

    @Override
    public String keyName(GameKey key) {
        return mapping(key).getTranslatedKeyMessage().getString();
    }

    @Override
    public void holdSprint(boolean held) {
        // Com a opção "correr: alternar" do próprio jogo, pressionar de novo desligaria a corrida.
        if (!game().options.toggleSprint().get()) {
            game().options.keySprint.setDown(held);
        }
    }

    @Override
    protected boolean rawKeyDown(int code) {
        return InputConstants.isKeyDown(game().getWindow(), code);
    }

    @Override
    public String profileName(Object info) {
        return ((net.minecraft.client.multiplayer.PlayerInfo) info).getProfile().name();
    }

    @Override
    public java.util.UUID profileId(Object info) {
        return ((net.minecraft.client.multiplayer.PlayerInfo) info).getProfile().id();
    }

    @Override
    public void prove(String proofId) throws Exception {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        mc.services().sessionService().joinServer(mc.getUser().getProfileId(), mc.getUser().getAccessToken(), proofId);
    }

    @Override
    public String codeName(int code) {
        return com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
    }

    @Override
    public java.util.List<String> onlineNames() {
        java.util.List<String> names = new java.util.ArrayList<>();
        if (game().getConnection() != null) {
            for (PlayerInfo info : game().getConnection().getOnlinePlayers()) {
                names.add(info.getProfile().name());
            }
        }
        return names;
    }

    @Override
    public void tell(Object line) {
        if (game().player != null) {
            game().player.sendSystemMessage((net.minecraft.network.chat.Component) line);
        }
    }

    @Override
    public void openFile(Path path) {
        net.minecraft.util.Util.getPlatform().openPath(path);
    }

    @Override
    public void openLink(String address) {
        net.minecraft.util.Util.getPlatform().openUri(java.net.URI.create(address));
    }

    @Override
    protected net.minecraft.network.chat.Style button(net.minecraft.network.chat.Style style, String command,
                                                      net.minecraft.network.chat.Component help) {
        return style.withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/" + command))
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(help));
    }

    @Override
    public boolean titleOpen() {
        return game().screen instanceof net.minecraft.client.gui.screens.TitleScreen;
    }

    @Override
    public void openGame(Destination target) {
        net.minecraft.client.gui.screens.Screen parent = game().screen;
        switch (target) {
            case SINGLEPLAYER:
                game().setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(parent));
                break;
            case MULTIPLAYER:
                game().setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(parent));
                break;
            case OPTIONS:
                game().setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(parent, game().options, false));
                break;
            case LANGUAGE:
                game().setScreen(new net.minecraft.client.gui.screens.options.LanguageSelectScreen(parent, game().options, game().getLanguageManager()));
                break;
            default:
                game().stop();
        }
    }

    @Override
    public void open(View view) {
        game().setScreen(view == null ? null : new GameScreen(view));
    }

    @Override
    public void show(Object screen) {
        game().setScreen((net.minecraft.client.gui.screens.Screen) screen);
    }

    @Override
    protected float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    @Override
    protected net.minecraft.client.gui.components.BossHealthOverlay bossOverlay() {
        return Minecraft.getInstance().gui.getBossOverlay();
    }

    @Override
    public boolean lineWidth() {
        return true;
    }

    @Override
    protected long dayTime(net.minecraft.client.multiplayer.ClientLevel level) {
        return level.getOverworldClockTime();
    }

    @Override
    protected net.minecraft.client.User newUser(String name, java.util.UUID id, String token, boolean microsoft) {
        return new net.minecraft.client.User(name, id, token, java.util.Optional.empty(), java.util.Optional.empty());
    }

    @Override
    protected com.mojang.authlib.minecraft.UserApiService userApi(String token) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return new com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(token);
    }

    @Override
    protected Object sessions() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return mc.services().sessionService();
    }
}
