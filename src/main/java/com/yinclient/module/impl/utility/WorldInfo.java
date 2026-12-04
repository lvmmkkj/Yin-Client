package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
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
        List<String> lines = new ArrayList<String>();
        if (mc.theWorld == null) {
            return lines;
        }
        long time = mc.theWorld.getWorldTime();
        if (day.get()) {
            lines.add("Dia: " + (Math.abs(time) / DAY + 1));
        }
        if (clock.get()) {
            lines.add("Horário: " + clockText(time));
        }
        if (difficulty.get()) {
            lines.add("Dificuldade: " + DIFFICULTIES[mc.theWorld.getDifficulty().getDifficultyId()]);
        }
        if (entities.get()) {
            lines.add("Entidades: " + mc.theWorld.loadedEntityList.size());
        }
        return lines;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = font.getStringWidth("Dificuldade: Pacífico");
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
