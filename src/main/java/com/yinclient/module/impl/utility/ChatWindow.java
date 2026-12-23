package com.yinclient.module.impl.utility;

import com.yinclient.core.ClientCore;
import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Janela de chat separada, arrastada pelo editor de HUD: mostra o Yin Global, o Staff ou só as
 * mensagens do servidor que tenham uma das palavras escolhidas.
 */
public class ChatWindow extends HudModule {

    private static final String SERVER = "Filtro do servidor";
    private static final String GLOBAL = "Yin Global";
    private static final String STAFF = "Staff";
    private static final int MAX_KEPT = 50;
    private static final int PADDING = 3;

    private final ModeSetting source = register(new ModeSetting("Mostra", SERVER, SERVER, GLOBAL, STAFF));
    private final StringSetting words = register(new StringSetting("Palavras (separe com vírgula)", "", 100));
    private final BooleanSetting hide = register(new BooleanSetting("Tirar do chat principal", false));
    private final NumberSetting rows = register(new NumberSetting("Linhas", 6, 3, 15, 1));
    private final NumberSetting boxWidth = register(new NumberSetting("Largura da janela", 200, 120, 400, 10));
    private final List<String> kept = new ArrayList<String>();
    /** Linhas de uma aba do Yin ({@code global} ou {@code staff}), ligado pelo núcleo. */
    private final Function<String, List<String>> yin;

    public ChatWindow(int number, Function<String, List<String>> yin) {
        super("Chat Separado " + number, "Uma janela de chat à parte: Yin Chat ou mensagens filtradas do servidor.",
                Category.UTILITY, 99, 20 + 20 * number);
        this.yin = yin;
    }

    /** Verdadeiro se a mensagem tem uma das palavras, sem diferenciar maiúsculas. */
    public static boolean matches(String words, String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        for (String word : words.toLowerCase(Locale.ROOT).split(",")) {
            if (!word.trim().isEmpty() && lower.contains(word.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Recebe uma mensagem do servidor.
     *
     * @return verdadeiro se ela deve sair do chat principal
     */
    public boolean take(String plain, String formatted) {
        if (!isEnabled() || !SERVER.equals(source.get()) || !matches(words.get(), plain)) {
            return false;
        }
        kept.add(formatted);
        if (kept.size() > MAX_KEPT) {
            kept.remove(0);
        }
        return hide.get();
    }

    /** As últimas linhas já quebradas na largura da janela. */
    private List<String> visible(FontRenderer font) {
        List<String> all = SERVER.equals(source.get()) ? kept
                : yin.apply(STAFF.equals(source.get()) ? "staff" : "global");
        int limit = rows.get().intValue();
        List<String> result = new ArrayList<String>();
        for (int i = all.size() - 1; i >= 0 && result.size() < limit; i--) {
            List<String> wrapped = font.listFormattedStringToWidth(all.get(i),
                    boxWidth.get().intValue() - 2 * PADDING);
            result.addAll(0, wrapped);
        }
        return result.size() > limit ? result.subList(result.size() - limit, result.size()) : result;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return stretched(boxWidth.get().intValue());
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return rows.get().intValue() * font.FONT_HEIGHT;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        // Com o Yin Chat aberto, a janela do mesmo chat só repetiria as mensagens por trás.
        if (!SERVER.equals(source.get()) && Minecraft.getMinecraft().currentScreen
                instanceof com.yinclient.ui.staff.YinChatScreen) {
            return;
        }
        List<String> lines = visible(font);
        if (lines.isEmpty()) {
            if (!isPreview()) {
                return;
            }
            lines = java.util.Collections.singletonList(getName() + " (" + source.get() + ")");
        }
        // Igual ao chat do servidor: faixa por linha, com o módulo Chat Background valendo aqui também.
        int back = ClientCore.getInstance().getModules().chatBackground(0x7F000000);
        // As mensagens encostam embaixo, como no chat do jogo.
        int y = contentHeight(font) - lines.size() * font.FONT_HEIGHT;
        for (String line : lines) {
            if (back >>> 24 != 0) {
                fill(0, y, contentWidth(font), font.FONT_HEIGHT, back);
            }
            text(font, line, PADDING, y + 1);
            y += font.FONT_HEIGHT;
        }
    }
}
