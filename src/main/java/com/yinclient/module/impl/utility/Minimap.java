package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/** Mapa do que já está carregado em volta, visto de cima, com o norte para cima. */
public class Minimap extends HudModule {

    private static final int CELLS = 48;
    private static final int PIXEL = 2;

    private final int[] colors = new int[CELLS * CELLS];
    private long drawnAt;

    public Minimap() {
        super("Minimap", "Mapa dos arredores, com o norte para cima.", Category.UTILITY, 99, 55);
    }

    private void sample() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null || System.currentTimeMillis() - drawnAt < 500) {
            return;
        }
        drawnAt = System.currentTimeMillis();
        World world = mc.theWorld;
        int left = MathHelper.floor_double(mc.thePlayer.posX) - CELLS / 2;
        int top = MathHelper.floor_double(mc.thePlayer.posZ) - CELLS / 2;
        boolean nether = mc.thePlayer.dimension == -1;
        int[] above = new int[CELLS];
        for (int row = -1; row < CELLS; row++) {
            for (int column = 0; column < CELLS; column++) {
                BlockPos column0 = new BlockPos(left + column, 64, top + row);
                int y = -1;
                int color = 0;
                if (world.isBlockLoaded(column0)) {
                    // No Nether o teto esconderia tudo: procura a partir da altura do jogador.
                    y = nether ? MathHelper.floor_double(mc.thePlayer.posY) + 1 : world.getHeight(column0).getY();
                    while (y > 0) {
                        IBlockState state = world.getBlockState(new BlockPos(left + column, y - 1, top + row));
                        MapColor map = state.getBlock().getMapColor(state);
                        if (map.colorValue != 0) {
                            color = map.colorValue;
                            break;
                        }
                        y--;
                    }
                }
                if (row >= 0) {
                    colors[row * CELLS + column] = color == 0 ? 0 : shade(color, y - above[column]);
                }
                above[column] = y;
            }
        }
    }

    /** Mais claro subindo para o sul, mais escuro descendo, como o mapa do jogo. */
    private static int shade(int rgb, int slope) {
        int factor = slope > 0 ? 255 : slope < 0 ? 180 : 220;
        return 0xFF000000 | (rgb >> 16 & 255) * factor / 255 << 16 | (rgb >> 8 & 255) * factor / 255 << 8
                | (rgb & 255) * factor / 255;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return CELLS * PIXEL + 4;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return CELLS * PIXEL + 4;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        sample();
        box(0, 0, contentWidth(font), contentHeight(font));
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                int color = colors[row * CELLS + start];
                if (column < CELLS && colors[row * CELLS + column] == color) {
                    continue;
                }
                if (color != 0) {
                    fill(2 + start * PIXEL, 2 + row * PIXEL, (column - start) * PIXEL, PIXEL, color);
                }
                start = column;
            }
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        int center = 2 + CELLS * PIXEL / 2;
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw);
        for (int step = 1; step <= 4; step++) {
            fill(center + (int) Math.round(-Math.sin(yaw) * step * 2) - 1,
                    center + (int) Math.round(Math.cos(yaw) * step * 2) - 1, 2, 2, 0xFFFF5555);
        }
        fill(center - 2, center - 2, 4, 4, 0xFFFFFFFF);
    }
}
