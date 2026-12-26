package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.StringSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.NumberSetting;
import org.lwjgl.input.Keyboard;

/**
 * Opções do chat global do Yin; só liga e desliga, nada aparece na tela fora do chat. O chat em si mora no
 * {@link GlobalChat}, junto da ligação com o servidor do client.
 */
public class GlobalChatModule extends Module {

    private final KeybindSetting openKey = register(new KeybindSetting("Tecla do Yin Chat", Keyboard.KEY_Y));
    private final BooleanSetting lastTab = register(new BooleanSetting("Tecla do chat abre a última aba", false));
    private final BooleanSetting closeOnSend = register(new BooleanSetting("Fechar ao enviar", true));
    private final BooleanSetting discord = register(new BooleanSetting("Mensagens do Discord", true));
    private final BooleanSetting time = register(new BooleanSetting("Mostrar horário", false));
    private final NumberSetting chatWidth = register(new NumberSetting("Largura do chat", 330, 200, 500, 10));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade do fundo (%)", 50, 0, 100, 5));
    private final ColorSetting accent = register(new ColorSetting("Cor da aba ativa", 0xFF6C8CFF));
    private final BooleanSetting sound = register(new BooleanSetting("Som ao ser mencionado", true));
    private final NumberSetting volume = register(new NumberSetting("Volume da menção (%)", 70, 0, 100, 5));

    private final java.util.List<java.util.List<com.yinclient.setting.Setting<?>>> windowSettings =
            new java.util.ArrayList<java.util.List<com.yinclient.setting.Setting<?>>>();

    public GlobalChatModule() {
        super("Global Chat", "Chat do Yin em qualquer servidor, ligado ao Discord. Abre pela aba Yin Global ou pela tecla Y.",
                Category.UTILITY);
        for (int number = 1; number <= com.yinclient.staff.client.ChatWindows.MAX; number++) {
            java.util.List<com.yinclient.setting.Setting<?>> tab =
                    com.yinclient.staff.client.ChatWindows.settings(number);
            for (com.yinclient.setting.Setting<?> setting : tab) {
                register(setting);
            }
            windowSettings.add(tab);
        }
    }

    /** A janela de chat à parte de número 1 a 3, ligada às opções daqui. */
    /** As janelas se criam e se editam no próprio chat, não no menu. */
    @Override
    public boolean listed(com.yinclient.setting.Setting<?> setting) {
        return !setting.getName().startsWith("Janela ");
    }

    public void connect(com.yinclient.staff.client.ChatWindows windows) {
        for (java.util.List<com.yinclient.setting.Setting<?>> tab : windowSettings) {
            windows.add(tab);
        }
        for (com.yinclient.setting.Setting<?> setting : windows.position()) {
            register(setting);
        }
    }

    public ChatWindow window(int number) {
        return new ChatWindow(number);
    }

    @Override
    public boolean locked() {
        return true;
    }

    @Override
    public boolean enabledByDefault() {
        return true;
    }

    /** Tecla que abre a aba Yin Global; {@link KeybindSetting#NONE} sem atalho. */
    public int openKey() {
        return openKey.get();
    }

    /** A tecla normal do chat (T) reabre a aba usada por último, em vez do chat do servidor. */
    public boolean chatKeyOpensLastTab() {
        return lastTab.get();
    }

    public boolean closeOnSend() {
        return closeOnSend.get();
    }

    public boolean showDiscord() {
        return discord.get();
    }

    public boolean showTime() {
        return time.get();
    }

    public int chatWidth() {
        return chatWidth.get().intValue();
    }

    /** Cor do fundo das mensagens, preta com a opacidade escolhida. */
    public int background() {
        return (int) Math.round(opacity.get() * 2.55) << 24;
    }

    public int accent() {
        return accent.get();
    }

    /** Volume de 0 a 1, ou zero com o som desligado. */
    public float mentionVolume() {
        return sound.get() ? (float) (volume.get() / 100.0) : 0;
    }
}
