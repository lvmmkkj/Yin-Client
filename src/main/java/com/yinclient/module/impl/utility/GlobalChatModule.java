package com.yinclient.module.impl.utility;

import com.yinclient.core.ClientCore;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.GlobalChat;

/**
 * Opções do chat global do Yin e o indicador de canal no HUD. O chat em si mora no
 * {@link GlobalChat}, junto da ligação com o servidor do client.
 */
public class GlobalChatModule extends TextHudModule {

    private final ModeSetting channel = register(new ModeSetting("Canal padrão", "global",
            "global", "brasil", "inglês", "português"));
    private final BooleanSetting hud = register(new BooleanSetting("Mostrar no HUD", true));
    private final BooleanSetting sound = register(new BooleanSetting("Som ao ser mencionado", true));
    private final NumberSetting volume = register(new NumberSetting("Volume da menção (%)", 70, 0, 100, 5));

    public GlobalChatModule() {
        super("Global Chat", "Chat entre servidores com quem usa o Yin. /ycajuda mostra os comandos.",
                Category.UTILITY, 2, 60, "Chat");
    }

    @Override
    public boolean enabledByDefault() {
        return true;
    }

    public String defaultChannel() {
        return channel.get();
    }

    /** Volume de 0 a 1, ou zero com o som desligado. */
    public float mentionVolume() {
        return sound.get() ? (float) (volume.get() / 100.0) : 0;
    }

    @Override
    protected void onRender2D(float partialTicks) {
        if (hud.get()) {
            super.onRender2D(partialTicks);
        }
    }

    @Override
    protected String value() {
        GlobalChat chat = ClientCore.getInstance().getGlobalChat();
        return chat == null ? "-" : chat.status();
    }

    @Override
    protected String widestValue() {
        return "#português · 200 online · ativo";
    }
}
