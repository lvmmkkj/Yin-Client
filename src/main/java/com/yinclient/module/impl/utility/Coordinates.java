package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;

import java.util.ArrayList;
import java.util.List;

public class Coordinates extends HudModule {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final ModeSetting layout = register(new ModeSetting("Formato", "Vertical", "Vertical", "Horizontal"));
    private final BooleanSetting showFacing = register(new BooleanSetting("Direção", true));

    public Coordinates() {
        super("Coordinates", "Mostra a posição e a direção do jogador.", Category.UTILITY, 1, 1);
    }

    private static String name(EnumFacing facing) {
        switch (facing) {
            case NORTH:
                return "Norte";
            case SOUTH:
                return "Sul";
            case EAST:
                return "Leste";
            default:
                return "Oeste";
        }
    }

    private List<String> lines() {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        int x = 0;
        int y = 0;
        int z = 0;
        String facing = "-";
        if (viewer != null) {
            x = MathHelper.floor_double(viewer.posX);
            y = MathHelper.floor_double(viewer.getEntityBoundingBox().minY);
            z = MathHelper.floor_double(viewer.posZ);
            facing = name(viewer.getHorizontalFacing());
        }

        List<String> lines = new ArrayList<String>();
        if ("Horizontal".equals(layout.get())) {
            String line = "XYZ: " + x + " " + y + " " + z;
            lines.add(showFacing.get() ? line + "  " + facing : line);
        } else {
            lines.add("X: " + x);
            lines.add("Y: " + y);
            lines.add("Z: " + z);
            if (showFacing.get()) {
                lines.add("Direção: " + facing);
            }
        }
        return lines;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = 60;
        for (String line : lines()) {
            widest = Math.max(widest, font.getStringWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return lines().size() * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        box(0, 0, contentWidth(font), contentHeight(font));
        List<String> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            text(font, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }
}
