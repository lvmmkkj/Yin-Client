package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.Session;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Mascara nomes no que aparece na sua tela; os outros jogadores continuam vendo os originais. */
public class NickHider extends Module {

    private final BooleanSetting own = register(new BooleanSetting("Ocultar o meu nick", true));
    private final StringSetting alias = register(new StringSetting("Nome exibido (& = cor)", "Você", 32));
    private final BooleanSetting others = register(new BooleanSetting("Ocultar nicks de outros", false));
    private final StringSetting otherAlias = register(new StringSetting("Nome dos outros", "Jogador", 24));

    /** Número de cada nome, estável enquanto o jogo estiver aberto. */
    private final Map<String, Integer> numbers = new LinkedHashMap<String, Integer>();
    private Map<String, String> aliases = Collections.emptyMap();
    private int wait;

    public NickHider() {
        super("Nick Hider", "Mascara o seu nick e, se quiser, o dos outros. Útil para gravar.",
                Category.UTILITY);
    }

    @Override
    protected boolean changesText() {
        return true;
    }

    /** A lista de jogadores é relida de tempos em tempos, não a cada texto desenhado. */
    @Override
    protected void onTick() {
        if (!others.get()) {
            aliases = Collections.emptyMap();
            return;
        }
        if (wait-- > 0) {
            return;
        }
        wait = 20;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getNetHandler() == null) {
            return;
        }
        String self = mc.getSession().getUsername();
        String prefix = TextFormat.colorize(otherAlias.get());
        Map<String, String> next = new HashMap<String, String>();
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            String name = info.getGameProfile().getName();
            if (name != null && !name.equals(self)) {
                Integer number = numbers.get(name);
                if (number == null) {
                    number = numbers.size() + 1;
                    numbers.put(name, number);
                }
                next.put(name, prefix + " " + number);
            }
        }
        aliases = next;
    }

    @Override
    protected void onDisable() {
        aliases = Collections.emptyMap();
        wait = 0;
    }

    @Override
    protected String modifyText(String text) {
        Minecraft mc = Minecraft.getMinecraft();
        Session session = mc == null ? null : mc.getSession();
        if (session == null || text == null) {
            return text;
        }
        String result = own.get() ? NameMask.apply(text, session.getUsername(), TextFormat.colorize(alias.get()))
                : text;
        return NameMask.words(result, aliases);
    }
}
