package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import java.util.ArrayList;
import java.util.List;

public class WorldInfo extends HudModule {

    private static final int PADDING = 4;
    private static final int LINE = 10;
    private static final long DAY = 24000;
    private static final String[] DIFFICULTIES = {"Pacífico", "Fácil", "Normal", "Difícil"};

    private final BooleanSetting day = register(new BooleanSetting("Dia", true));
    private final BooleanSetting clock = register(new BooleanSetting("Horário", true));
    private final BooleanSetting difficulty = register(new BooleanSetting("Dificuldade", true));
    private final BooleanSetting entities = register(new BooleanSetting("Entidades", false));
    private final StringSetting textDay = register(new StringSetting("Texto do dia", "Dia:", 32));
    private final StringSetting textClock = register(new StringSetting("Texto do horário", "Horário:", 32));
    private final StringSetting textDifficulty = register(
            new StringSetting("Texto da dificuldade", "Dificuldade:", 32));
    private final StringSetting textEntities = register(
            new StringSetting("Texto das entidades", "Entidades:", 32));
    private int cachedTexts;

    /** As linhas atuais e o estado que as gerou: elas são pedidas várias vezes por quadro. */
    private final List<String> cached = new ArrayList<String>();
    private long cachedClock = -1;
    private int cachedRest = -1;

    public WorldInfo() {
        super("World Info", "Dia, horário e dados do mundo.", Category.UTILITY, 23, 36);
    }

    /** Relógio do jogo: o tick 0 corresponde às 6h. */
    static String clockText(long worldTime) {
        // Com o ciclo do dia parado, o servidor envia o horário negativo.
        long ticks = Math.abs(worldTime) % DAY;
        long hours = (ticks / 1000 + 6) % 24;
        long minutes = ticks % 1000 * 60 / 1000;
        return String.format("%02d:%02d", hours, minutes);
    }

    private List<String> lines() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            cachedClock = -1;
            cached.clear();
            if (isPreview()) {
                example(cached);
            }
            return cached;
        }
        long time = mc.theWorld.getWorldTime();
        // Um minuto do relógio do jogo é o menor passo que muda o texto.
        long minute = Math.abs(time) * 60 / 1000;
        int rest = (day.get() ? 1 : 0) | (clock.get() ? 2 : 0) | (difficulty.get() ? 4 : 0)
                | (entities.get() ? 8 | mc.theWorld.loadedEntityList.size() << 6 : 0)
                | mc.theWorld.getDifficulty().getDifficultyId() << 4;
        int texts = 31 * (31 * (31 * textDay.get().hashCode() + textClock.get().hashCode())
                + textDifficulty.get().hashCode()) + textEntities.get().hashCode();
        if (minute == cachedClock && rest == cachedRest && texts == cachedTexts) {
            return cached;
        }
        cachedTexts = texts;
        cachedClock = minute;
        cachedRest = rest;
        List<String> lines = cached;
        lines.clear();
        if (day.get()) {
            lines.add(TextFormat.line(textDay.get(), Long.toString(Math.abs(time) / DAY + 1)));
        }
        if (clock.get()) {
            lines.add(TextFormat.line(textClock.get(), clockText(time)));
        }
        if (difficulty.get()) {
            lines.add(TextFormat.line(textDifficulty.get(),
                    DIFFICULTIES[mc.theWorld.getDifficulty().getDifficultyId()]));
        }
        if (entities.get()) {
            lines.add(TextFormat.line(textEntities.get(), Integer.toString(mc.theWorld.loadedEntityList.size())));
        }
        return lines;
    }

    /** Linhas de exemplo para o editor aberto fora de um mundo. */
    private void example(List<String> lines) {
        if (day.get()) {
            lines.add(TextFormat.line(textDay.get(), "1"));
        }
        if (clock.get()) {
            lines.add(TextFormat.line(textClock.get(), clockText(6000)));
        }
        if (difficulty.get()) {
            lines.add(TextFormat.line(textDifficulty.get(), DIFFICULTIES[2]));
        }
        if (entities.get()) {
            lines.add(TextFormat.line(textEntities.get(), "42"));
        }
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        // A largura mínima evita que a caixa oscile com a dificuldade.
        int widest = difficulty.get() ? font.getStringWidth(TextFormat.line(textDifficulty.get(), "Pacífico")) : 60;
        for (String line : lines()) {
            widest = Math.max(widest, font.getStringWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return Math.max(1, lines().size()) * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        List<String> lines = lines();
        box(0, 0, contentWidth(font), contentHeight(font));
        for (int i = 0; i < lines.size(); i++) {
            text(font, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }
}
