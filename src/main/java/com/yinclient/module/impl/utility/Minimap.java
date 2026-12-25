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

    private static final int CELLS = 64;
    private static final int PIXEL = 1;

    private final int[] colors = new int[CELLS * CELLS];
    private long drawnAt;

    public Minimap() {
        super("Minimap", "Mapa dos arredores, com o norte para cima.", Category.UTILITY, 89, 100);
    }

    @Override
    protected void onTick() {
        // O lugar da 0.25.0 ficava em cima do placar.
        leave(99, 55);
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
        return CELLS * PIXEL + 2;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return CELLS * PIXEL + 2 + font.FONT_HEIGHT + 2;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        sample();
        // Só um fio em volta do mapa, sem caixa.
        fill(0, 0, CELLS * PIXEL + 2, CELLS * PIXEL + 2, 0x60000000);
        for (int row = 0; row < CELLS; row++) {
            int start = 0;
            for (int column = 1; column <= CELLS; column++) {
                int color = colors[row * CELLS + start];
                if (column < CELLS && colors[row * CELLS + column] == color) {
                    continue;
                }
                if (color != 0) {
                    fill(1 + start * PIXEL, 1 + row * PIXEL, (column - start) * PIXEL, PIXEL, color);
                }
                start = column;
            }
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        for (WaypointList.Point p : Waypoints.shown()) {
            int x = 1 + WaypointList.cell(p.x, mc.thePlayer.posX, CELLS) * PIXEL;
            int y = 1 + WaypointList.cell(p.z, mc.thePlayer.posZ, CELLS) * PIXEL;
            fill(x - 2, y - 2, 4, 4, 0xFF000000);
            fill(x - 1, y - 1, 2, 2, Waypoints.color());
        }
        int center = 1 + CELLS * PIXEL / 2;
        // Contorno primeiro, depois a seta branca por cima.
        for (int pass = 0; pass < 2; pass++) {
            for (int dy = -5; dy <= 5; dy++) {
                for (int dx = -5; dx <= 5; dx++) {
                    if (WaypointList.inArrow(dx * 3 / 2, dy * 3 / 2, mc.thePlayer.rotationYaw, pass == 0 ? 1.5 : 0)) {
                        fill(center + dx, center + dy, 1, 1, pass == 0 ? 0xFF000000 : 0xFFFFFFFF);
                    }
                }
            }
        }
        String coords = (int) Math.floor(mc.thePlayer.posX) + ", " + (int) Math.floor(mc.thePlayer.posZ);
        text(font, "N", center - font.getStringWidth("N") / 2, 3);
        text(font, coords, center - font.getStringWidth(coords) / 2, CELLS * PIXEL + 4);
    }
}
