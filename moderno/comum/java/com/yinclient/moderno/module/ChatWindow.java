package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.ui.YinChatView;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;
import com.yinclient.staff.common.ChatText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Janela de chat separada, arrastada pelo editor de HUD: mostra o Yin Global, o Staff ou só as
 * mensagens do servidor que tenham uma das palavras escolhidas.
 */
final class ChatWindow extends Hud {

    private static final String OFF = "Desligada";
    private static final String SERVER = "Filtro do servidor";
    private static final String GLOBAL = "Yin Global";
    private static final String STAFF = "Staff";
    private static final int MAX_KEPT = 50;
    private static final int PADDING = 3;

    private final ModeSetting source;
    private final StringSetting words;
    private final BooleanSetting hide;
    private final NumberSetting rows = register(new NumberSetting("Linhas", 6, 3, 15, 1));
    private final NumberSetting boxWidth = register(new NumberSetting("Largura da janela", 200, 120, 400, 10));
    private final List<String> kept = new ArrayList<>();
    private final Platform platform;
    private final Function<String, List<String>> yin;

    static ModeSetting source(int number) {
        return new ModeSetting("Janela " + number, OFF, OFF, GLOBAL, STAFF, SERVER);
    }

    static StringSetting words(int number) {
        return new StringSetting("Janela " + number + ": palavras", "", 100);
    }

    static BooleanSetting hide(int number) {
        return new BooleanSetting("Janela " + number + ": tirar do chat", false);
    }

    ChatWindow(int number, Platform platform, Function<String, List<String>> yin, ModeSetting source,
               StringSetting words, BooleanSetting hide) {
        super("Janela de chat " + number, Category.UTILITY, 99, 20 + 20 * number);
        this.source = source;
        this.words = words;
        this.hide = hide;
        this.platform = platform;
        this.yin = yin;
    }

    /** Aparece só no editor de HUD; liga e desliga pelas opções do Global Chat. */
    @Override
    public boolean hidden() {
        return true;
    }

    boolean chosen() {
        return !OFF.equals(source.get());
    }

    @Override
    public boolean takes(String plain, String formatted) {
        if (!SERVER.equals(source.get()) || !ChatText.matches(words.get(), plain)) {
            return false;
        }
        kept.add(formatted);
        if (kept.size() > MAX_KEPT) {
            kept.remove(0);
        }
        return hide.get();
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return boxWidth.get().intValue();
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return rows.get().intValue() * Canvas.FONT_HEIGHT;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        // Com o Yin Chat aberto, a janela do mesmo chat só repetiria as mensagens por trás.
        if (!SERVER.equals(source.get()) && Hooks.yinChatOpen) {
            return;
        }
        List<String> all = SERVER.equals(source.get()) ? kept
                : yin.apply(STAFF.equals(source.get()) ? "staff" : "global");
        int limit = rows.get().intValue();
        List<String> lines = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && lines.size() < limit; i--) {
            lines.addAll(0, YinChatView.wrap(canvas, all.get(i), contentWidth(canvas) - 2 * PADDING));
        }
        if (lines.size() > limit) {
            lines = lines.subList(lines.size() - limit, lines.size());
        }
        if (lines.isEmpty()) {
            if (!editing()) {
                return;
            }
            lines = Collections.singletonList("Chat separado (" + source.get() + ")");
        }
        int back = Hooks.chatBackground(0x7F000000);
        // As mensagens encostam embaixo, como no chat do jogo.
        int y = contentHeight(canvas) - lines.size() * Canvas.FONT_HEIGHT;
        for (String line : lines) {
            if (back >>> 24 != 0) {
                fill(canvas, 0, y, contentWidth(canvas), Canvas.FONT_HEIGHT, back);
            }
            rich(canvas, platform.rich(line), PADDING, y + 1);
            y += Canvas.FONT_HEIGHT;
        }
    }
}
