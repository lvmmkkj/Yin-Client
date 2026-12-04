package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;

/** Bússola horizontal centrada na direção do olhar. */
public class DirectionHud extends HudModule {

    private static final String[] POINTS = {"N", "NE", "L", "SE", "S", "SO", "O", "NO"};
    private static final int TICK_DEGREES = 15;
    /** Metade do arco visível, em graus. */
    private static final float HALF_ARC = 90;
    private static final int PADDING = 3;

    private final NumberSetting width = register(new NumberSetting("Largura", 130, 80, 240, 10));
    private final BooleanSetting showDegrees = register(new BooleanSetting("Graus", true));

    public DirectionHud() {
        super("Direction HUD", "Bússola com a direção para onde você olha.", Category.UTILITY, 50, 1);
    }

    /** Rumo em graus, com 0 no norte. No Minecraft, o giro 0 aponta para o sul. */
    private static float heading() {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer == null) {
            return 0;
        }
        float heading = (viewer.rotationYaw + 180) % 360;
        return heading < 0 ? heading + 360 : heading;
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return stretched(width.get().intValue());
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return showDegrees.get() ? 28 : 18;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        int total = contentWidth(font);
        float heading = heading();
        box(0, 0, total, contentHeight(font));

        float reach = total / 2.0F - PADDING;
        for (int angle = 0; angle < 360; angle += TICK_DEGREES) {
            float delta = MathHelper.wrapAngleTo180_float(angle - heading);
            if (Math.abs(delta) > HALF_ARC) {
                continue;
            }
            int x = Math.round(total / 2.0F + delta / HALF_ARC * reach);
            if (angle % 45 == 0) {
                String point = POINTS[angle / 45];
                int half = font.getStringWidth(point) / 2;
                // Rótulos que passariam da borda são omitidos, nunca cortados.
                if (x - half >= 1 && x + half <= total - 1) {
                    text(font, point, x - half, PADDING + 1);
                }
                fill(x, PADDING + 11, 1, 3, 0xFFFFFFFF);
            } else {
                fill(x, PADDING + 12, 1, 2, 0x80FFFFFF);
            }
        }
        fill(total / 2, 0, 1, PADDING, 0xFF7C6CFF);

        if (showDegrees.get()) {
            String degrees = (Math.round(heading) % 360) + "°";
            text(font, degrees, (total - font.getStringWidth(degrees)) / 2, 18);
        }
    }
}
