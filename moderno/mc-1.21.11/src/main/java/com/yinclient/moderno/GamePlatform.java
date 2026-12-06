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

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

final class GamePlatform extends GameBase {

    private YinCore core;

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
    public void open(View view) {
        game().setScreen(view == null ? null : new GameScreen(view));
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
}
