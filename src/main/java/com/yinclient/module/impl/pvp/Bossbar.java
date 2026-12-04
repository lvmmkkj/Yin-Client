package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.boss.BossStatus;

/** Substitui a barra de chefe por um elemento que pode ser movido, redimensionado ou ocultado. */
public class Bossbar extends HudModule {

    private static final int BAR_WIDTH = 182;
    private static final int PADDING = 4;

    private final BooleanSetting hidden = register(new BooleanSetting("Ocultar", false));
    private final StringSetting customName = register(new StringSetting("Nome (& = cor)", "", 64));
    private final ColorSetting barColor = register(new ColorSetting("Cor da barra", 0xFFB45CE0));

    public Bossbar() {
        super("Bossbar", "Move, renomeia ou oculta a barra de chefe.", Category.PVP, 50, 30);
    }

    @Override
    protected boolean hidesBossBar() {
        return true;
    }

    private String title() {
        if (!customName.get().isEmpty()) {
            return TextFormat.colorize(customName.get());
        }
        return active() ? BossStatus.bossName : "Chefe de exemplo";
    }

    private static boolean active() {
        return BossStatus.bossName != null && BossStatus.statusBarTime > 0;
    }

    private boolean visible() {
        return isPreview() || active() && !hidden.get();
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        if (!visible()) {
            return 0;
        }
        String name = title();
        return Math.max(stretched(BAR_WIDTH), font.getStringWidth(name)) + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return visible() ? font.FONT_HEIGHT + 5 + 2 * PADDING : 0;
    }

    @Override
    protected void onTick() {
        // O jogo desconta este tempo ao desenhar a barra original, que aqui não é desenhada.
        if (BossStatus.statusBarTime > 0) {
            BossStatus.statusBarTime--;
        }
    }

    @Override
    protected void drawContent(FontRenderer font) {
        if (!visible()) {
            return;
        }
        boolean real = active();
        String name = title();
        float health = real ? Math.max(0, Math.min(1, BossStatus.healthScale)) : 0.7F;
        int width = contentWidth(font);
        box(0, 0, width, contentHeight(font));
        text(font, name, (width - font.getStringWidth(name)) / 2, PADDING);
        int bar = stretched(BAR_WIDTH);
        int x = (width - bar) / 2;
        int y = PADDING + font.FONT_HEIGHT + 2;
        fill(x, y, bar, 3, 0x80000000);
        fill(x, y, Math.round(bar * health), 3, barColor.current());
    }
}
