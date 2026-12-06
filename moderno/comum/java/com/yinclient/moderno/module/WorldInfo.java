package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.StringSetting;

import java.util.ArrayList;
import java.util.List;

/** Dia, horário, dificuldade e entidades do mundo. */
final class WorldInfo extends Hud {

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
    private final StringSetting textDifficulty = register(new StringSetting("Texto da dificuldade", "Dificuldade:", 32));
    private final StringSetting textEntities = register(new StringSetting("Texto das entidades", "Entidades:", 32));
    private final Platform platform;

    WorldInfo(Platform platform) {
        super("World Info", Category.UTILITY, 23, 36);
        this.platform = platform;
    }

    /** Relógio do jogo: o tick 0 corresponde às 6h. */
    static String clockText(long worldTime) {
        long ticks = Math.abs(worldTime) % DAY;
        long hours = (ticks / 1000 + 6) % 24;
        long minutes = ticks % 1000 * 60 / 1000;
        return String.format("%02d:%02d", hours, minutes);
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<>();
        boolean world = platform.inWorld();
        long time = world ? platform.worldTime() : 6000;
        if (day.get()) {
            lines.add(TextFormat.line(textDay.get(), Long.toString(Math.abs(time) / DAY + 1)));
        }
        if (clock.get()) {
            lines.add(TextFormat.line(textClock.get(), clockText(time)));
        }
        if (difficulty.get()) {
            int id = Math.max(0, Math.min(3, world ? platform.difficulty() : 2));
            lines.add(TextFormat.line(textDifficulty.get(), DIFFICULTIES[id]));
        }
        if (entities.get()) {
            lines.add(TextFormat.line(textEntities.get(), Integer.toString(world ? platform.entityCount() : 42)));
        }
        return lines;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        int widest = difficulty.get() ? canvas.textWidth(TextFormat.line(textDifficulty.get(), "Pacífico")) : 60;
        for (String line : lines()) {
            widest = Math.max(widest, canvas.textWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Math.max(1, lines().size()) * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        List<String> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            text(canvas, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }
}
