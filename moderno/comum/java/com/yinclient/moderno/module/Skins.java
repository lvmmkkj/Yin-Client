package com.yinclient.moderno.module;

import com.yinclient.account.AccountList;
import com.yinclient.account.MicrosoftLogin;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.ui.SkinsView;
import com.yinclient.module.Category;
import com.yinclient.skin.SkinLibrary;
import com.yinclient.staff.client.SkinShare;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.UUID;

/**
 * Skins para contas offline: escolhe um PNG da pasta ou copia a skin de um nick original. Quem
 * usa o client pode compartilhar a própria skin e ver a dos outros, se os dois lados quiserem.
 */
public final class Skins extends YinModule {

    private static final int SHARE_TICKS = 10;

    private final KeySetting key = register(new KeySetting("Tecla das skins", KeySetting.NONE));
    private final Platform platform;
    private final SkinLibrary library;
    private final SkinShare share;
    private final KeyWatch edge = new KeyWatch();
    private int ticks;
    private final AccountList accounts;
    private final MicrosoftLogin microsoft = new MicrosoftLogin();
    private final TabIcons team;

    /** Base do sistema: um perfil pronto não pode desligar. */
    @Override
    public boolean locked() {
        return true;
    }

    Skins(Platform platform, TabIcons team) {
        super("Skins", Category.VISUAL);
        this.platform = platform;
        setEnabled(true);
        File directory = platform.gameDirectory().resolve("config").resolve("yinclient").toFile();
        library = new SkinLibrary(directory, new SkinLibrary.Textures() {
            @Override
            public Object create(byte[] png) {
                com.yinclient.moderno.core.Hooks.sharpPicture = true;
                try {
                    return platform.picture(png);
                } catch (IOException | RuntimeException e) {
                    return null;
                } finally {
                    com.yinclient.moderno.core.Hooks.sharpPicture = false;
                }
            }

            @Override
            public void drop(Object texture) {
                ((Picture) texture).release();
            }
        }, platform::runLater);
        share = new SkinShare(directory, team.staff(), line -> platform.runLater(() -> platform.tell(platform.line(line))));
        team.staff().onSkinPackets(share::receive);
        library.connect(share);
        this.team = team;
        accounts = new AccountList(new File(directory, "accounts.json"));
        try {
            accounts.load();
        } catch (IOException e) {
            org.apache.logging.log4j.LogManager.getLogger("YinClient").warn("Lista de contas ilegível: " + e);
        }
        team.skinCommands(share::command);
    }

    public SkinLibrary library() {
        return library;
    }

    public AccountList accounts() {
        return accounts;
    }

    public MicrosoftLogin microsoft() {
        return microsoft;
    }

    /** A equipe precisa comprovar a identidade de novo com a conta nova. */
    public void accountChanged() {
        team.staff().accountChanged();
    }

    public SkinShare share() {
        return share;
    }

    /** Abre a tela de skins. */
    public void open() {
        platform.open(new SkinsView(platform, this));
    }

    @Override
    public void tick() {
        if (key.get() != KeySetting.NONE && edge.pressed(platform, key.get())) {
            open();
        }
        // Duas vezes por segundo, para ficar longe do limite de pedidos do servidor.
        if (++ticks >= SHARE_TICKS) {
            ticks = 0;
            boolean offline = platform.offlineAccount();
            share.tick(platform.nickname(), offline ? library.outgoing(platform.nickname()) : null,
                    offline ? platform.offlinePlayers() : Collections.<String>emptyList());
        }
    }

    @Override
    public SkinLibrary.Look skin(String name, UUID id) {
        if (name == null) {
            return null;
        }
        if (name.equals(platform.nickname())) {
            return platform.offlineAccount() ? library.chosen(name) : null;
        }
        // Só jogadores de servidor offline: a skin de uma conta original nunca é trocada.
        return id != null && id.version() == 3 ? library.shared(name) : null;
    }
}
