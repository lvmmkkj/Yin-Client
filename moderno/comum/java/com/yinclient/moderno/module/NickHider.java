package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.module.impl.utility.NameMask;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Mascara o próprio nick e, se quiser, o dos outros. Muda só o que aparece na tela. */
final class NickHider extends YinModule {

    private final BooleanSetting own = register(new BooleanSetting("Ocultar o meu nick", true));
    private final StringSetting alias = register(new StringSetting("Nome exibido (& = cor)", "Você", 32));
    private final BooleanSetting others = register(new BooleanSetting("Ocultar nicks de outros", false));
    private final StringSetting otherAlias = register(new StringSetting("Nome dos outros", "Jogador", 24));

    private final Platform platform;
    /** Número de cada nome, estável enquanto o jogo estiver aberto. */
    private final Map<String, Integer> numbers = new LinkedHashMap<>();
    private Map<String, String> aliases = Collections.emptyMap();
    private String nickname = "";
    private String shown = "";
    private int wait;

    NickHider(Platform platform) {
        super("Nick Hider", Category.UTILITY);
        this.platform = platform;
    }

    @Override
    public boolean changesText() {
        return true;
    }

    /** A lista de jogadores é relida de tempos em tempos, não a cada texto desenhado. */
    @Override
    public void tick() {
        nickname = own.get() ? platform.nickname() : "";
        shown = TextFormat.colorize(alias.get());
        if (!others.get() || !platform.inWorld()) {
            aliases = Collections.emptyMap();
            wait = 0;
            return;
        }
        if (wait-- > 0) {
            return;
        }
        wait = 20;
        String self = platform.nickname();
        String prefix = TextFormat.colorize(otherAlias.get());
        Map<String, String> next = new HashMap<>();
        for (String name : platform.onlineNames()) {
            if (!name.equals(self)) {
                next.put(name, prefix + " " + numbers.computeIfAbsent(name, key -> numbers.size() + 1));
            }
        }
        aliases = next;
    }

    @Override
    protected void disable() {
        aliases = Collections.emptyMap();
        nickname = "";
        wait = 0;
    }

    @Override
    public String mask(String text) {
        return NameMask.words(NameMask.apply(text, nickname, shown), aliases);
    }
}
