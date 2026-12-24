package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Gameplay.Hotkey;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.common.Role;

import java.util.ArrayList;
import java.util.List;

/**
 * Chat do Yin: opções, indicador no HUD e as abas Global e Staff em cima do chat
 * ({@link com.yinclient.moderno.ui.YinChatView}). A conversa usa a mesma ligação com o servidor
 * do client que os ícones do Tab.
 */
public final class GlobalChatHud extends YinModule {

    private static final String NO_KEY = "Nenhuma";

    private final ModeSetting openKey = register(new ModeSetting("Tecla do Yin Chat", Hotkey.Y.label(), keys()));
    private final BooleanSetting lastTab = register(new BooleanSetting("Tecla do chat abre a última aba", false));
    private final BooleanSetting closeOnSend = register(new BooleanSetting("Fechar ao enviar", true));
    private final BooleanSetting discord = register(new BooleanSetting("Mensagens do Discord", true));
    private final BooleanSetting time = register(new BooleanSetting("Mostrar horário", false));
    private final NumberSetting chatWidth = register(new NumberSetting("Largura do chat", 330, 200, 500, 10));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade do fundo (%)", 50, 0, 100, 5));
    private final ColorSetting accent = register(new ColorSetting("Cor da aba ativa", 0xFF8E44AD));
    private final BooleanSetting sound = register(new BooleanSetting("Som ao ser mencionado", true));
    private final NumberSetting volume = register(new NumberSetting("Volume da menção (%)", 70, 0, 100, 5));

    /** Janelas de chat à parte: opções daqui, posição e tamanho no editor de HUD. */
    private final List<ChatWindow> windows = new ArrayList<>();
    private final Platform platform;
    private final GlobalChat chat;
    private final TabIcons team;
    private final StaffService staff;
    private boolean keyWasDown;

    GlobalChatHud(Platform platform, TabIcons team) {
        super("Global Chat", Category.UTILITY);
        this.platform = platform;
        this.team = team;
        this.staff = team.staff();
        setEnabled(true);
        for (int number = 1; number <= 3; number++) {
            windows.add(new ChatWindow(number, platform, this::lines, register(ChatWindow.source(number)),
                    register(ChatWindow.words(number)), register(ChatWindow.hide(number))));
        }
        chat = new GlobalChat(staff, new GlobalChat.View() {
            @Override
            public void mentioned() {
                if (sound.get() && volume.get() > 0) {
                    platform.ping((float) (volume.get() / 100.0));
                }
            }

            @Override
            public String playerName() {
                return platform.nickname();
            }

            @Override
            public String icon(Role role) {
                // A estrela existe na fonte padrão de todas as versões; os glifos do Tab não.
                return role.isStaff() ? "\u2726" : "";
            }
        });
        com.yinclient.moderno.ui.YinChatView.attach(platform, chat, this);
    }

    @Override
    public boolean locked() {
        return true;
    }

    List<ChatWindow> windows() {
        return windows;
    }

    private static String[] keys() {
        String[] labels = Hotkey.labels();
        String[] all = new String[labels.length + 1];
        all[0] = NO_KEY;
        System.arraycopy(labels, 0, all, 1, labels.length);
        return all;
    }

    @Override
    public void tick() {
        // A ligação com o servidor do client mora no Tab Icons; desligado, o chat a mantém viva.
        if (!team.isEnabled()) {
            staff.tick();
        }
        for (ChatWindow window : windows) {
            window.setEnabled(window.chosen());
        }
        chat.configure(isEnabled());
        chat.style(discord.get(), time.get());
        chat.tick();
        com.yinclient.moderno.ui.YinChatView.openPending();
        boolean down = !NO_KEY.equals(openKey.get()) && platform.inWorld() && !platform.screenOpen()
                && platform.hotkeyDown(Hotkey.of(openKey.get()));
        if (down && !keyWasDown) {
            com.yinclient.moderno.ui.YinChatView.openTab(GlobalChat.GLOBAL, "", null);
        }
        keyWasDown = down;
    }

    public boolean keyOpensLastTab() {
        return lastTab.get();
    }

    /** Linhas de uma aba do Yin, para as janelas separadas. */
    List<String> lines(String tab) {
        List<String> result = new ArrayList<>();
        if (chat.isEnabled()) {
            for (GlobalChat.Line line : chat.shown(tab)) {
                result.add(line.text);
            }
        }
        return result;
    }

    public boolean closeOnSend() {
        return closeOnSend.get();
    }

    public int chatWidth() {
        return chatWidth.get().intValue();
    }

    public int background() {
        return (int) Math.round(opacity.get() * 2.55) << 24;
    }

    public int accent() {
        return 0xFF000000 | accent.get();
    }

}
