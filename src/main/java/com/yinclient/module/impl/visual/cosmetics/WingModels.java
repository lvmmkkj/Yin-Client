package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.GlStateManager;

import static com.yinclient.module.impl.visual.cosmetics.HeadModels.*;
import static com.yinclient.module.impl.visual.cosmetics.Primitives.*;

/** As asas dos cosméticos. */
final class WingModels {

    private WingModels() {
    }

    static void wings(Loadout loadout, float age) {
        double size = loadout.wingSize / 100.0;
        // Quanto menor o ângulo, mais abertas.
        float flap = 28 - (loadout.wingSpread - 100) * 0.4F
                + (float) Math.sin(age * 0.12F * loadout.wingFlap / 100) * 16;
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            // Um corpo vestindo mochila ou katana empurra as asas um pouco para trás.
            GlStateManager.translate(side * 0.07F, 0.14F, loadout.item(Slot.BODY) == 0 ? 0.15F : 0.2F);
            GlStateManager.rotate(-side * flap, 0, 1, 0);
            GlStateManager.scale(side * size, size, size);
            wing(loadout, age);
            GlStateManager.popMatrix();
        }
    }

    static final String[] ANJO = {
            "...........cccc...",
            "........cccccccc..",
            "......ccccccccccc.",
            "....cccccaaaacccc.",
            "...cccaaaaaaaaaac.",
            "..ccaaabaaabaaaaaa",
            ".ccaabaaabaaabaaba",
            "ccaabaabaabaabaaba",
            "caabaabaabaabaa.ba",
            ".abaabaabaab.ab...",
            ".abaabaab.ab......",
            "..baab.ab.........",
            "..bab.............",
            "...b..............",
    };

    static final String[] DRAGAO = {
            "......w...........",
            "......cc..........",
            "......cccccc......",
            ".....ccaaaacccccc.",
            "....ccaacaaaaaaccc",
            "...ccaaacaacaaaaac",
            "..ccaaaacaaacaaaaa",
            "ccccaaaacaaaacaaaa",
            "ccaaaaaacaaaaacaaa",
            ".aaaaaaacaaaaaaca.",
            ".aaaaaa.caaaa.aac.",
            ".aaa.aa.caa.......",
            "..a...a..c........",
    };

    static final String[] ENERGIA = {
            "............a.....",
            "..........aaw.....",
            "........aawa......",
            "......aawa....aaw.",
            "....aawa..aaawa...",
            "...awa.aaawaa.....",
            "..awaaawaa..aaaaw.",
            "awwwwwwwwwwwwwwa..",
            "..awaaawaa..aaaa..",
            "...awa.aaawaa.....",
            "....aawa..aaawa...",
            "......aawa........",
            "........aaw.......",
    };

    static final String[] FADA = {
            "...........cccc...",
            ".........ccaaaac..",
            ".......ccaaaawac..",
            ".....ccaaacaaaac..",
            "...ccaaacaaaaac...",
            "..caaacaaaaacc....",
            ".caacaaaaccc......",
            "cccccccccc........",
            ".caacaaac.........",
            "..caaacaac........",
            "..caaaacaac.......",
            "...caaaacac.......",
            "....caawacc.......",
            ".....cccc.........",
    };

    static final String[] MORCEGO = {
            "....a.............",
            "....aa............",
            "...abbaaaaaaa.....",
            "...abbbbabbbbaaaa.",
            "..abbbbbabbbbbbbaa",
            ".abbbbbbabbbbabbbb",
            "aabbbbbbabbbbbabb.",
            "aabbbbbbbabbbbbbb.",
            ".bbb.bbbbab.bbbbb.",
            ".b....bb.bb...bb..",
            "......b...b....b..",
    };

    static final String[] BORBOLETA = {
            "..........kkkkk...",
            "........kkaaaaak..",
            "......kkaaakkaaak.",
            "....kkaaaakwwkaak.",
            "...kaaccaaakkaaak.",
            "..kacccccaaaaaak..",
            ".kaccaaaaaaakkk...",
            "kkkkkkkkkkkk......",
            ".kaccaaaak........",
            "..kacaaaaak.......",
            "..kaaakkaaak......",
            "...kaakwkaak......",
            "....kaakaakk......",
            ".....kkkkk........",
    };

    static final String[] MECANICA = {
            "................mm",
            "..............mmn.",
            "............mman..",
            "..........mman....",
            "........mman..mmmm",
            "......mman.mmaann.",
            "...nnmmnmmaann....",
            "..nwaammaaaaaammmm",
            "..naammnnaannnnnn.",
            "...nnnmmaann......",
            "......mnnmmaam....",
            ".........nnnmaam..",
            "............nnnn..",
    };

    static final String[] CRISTAL = {
            "..............c...",
            "............cca...",
            "...........caa....",
            "......c....aa.....",
            "......ca......ccc.",
            ".......aa...ccwaa.",
            "...c....a..caaa...",
            "ccaa..............",
            "...aa...ccccwaaaa.",
            ".........aaaaa....",
            "......c...........",
            "......aca...cc....",
            ".......aa....caa..",
            ".........a.....a..",
    };

    static final String[] FENIX = {
            "...........yyyy...",
            "........yyyaaaayy.",
            "......yyaaaaaaaay.",
            "....yyaaaooaaaooa.",
            "...yaaooaooooaoooo",
            "..yaoooorooorooorr",
            ".yaooroorrorrorrrr",
            "yaorrorrorrorrorry",
            "aorrorrorrorry.ry.",
            ".orrorrorry..y...y",
            ".rryrryry.y.......",
            "..ry.ry...........",
            "..y..y............",
    };

    static void wing(Loadout loadout, float age) {
        if (Extras.wing(loadout.item(Slot.WINGS), loadout.color(Slot.WINGS), age)) {
            return;
        }
        if (!loadout.pixel(Slot.WINGS)) {
            wingReal(loadout, age);
            return;
        }
        int color = loadout.color(Slot.WINGS);
        switch (loadout.item(Slot.WINGS)) {
            case 1:
                sprite(ANJO, color, 1.0F, 0);
                break;
            case 2:
                sprite(DRAGAO, color, 1.0F, 0);
                break;
            case 3:
                sprite(ENERGIA, color, 0.8F, age);
                break;
            case 4:
                sprite(FADA, color, 0.55F, 0);
                break;
            case 5:
                sprite(MORCEGO, Mesh.shade(color, 0.72F), 1.0F, 0);
                break;
            case 6:
                sprite(BORBOLETA, color, 1.0F, 0);
                break;
            case 7:
                sprite(MECANICA, color, 1.0F, 0);
                break;
            case 8:
                sprite(CRISTAL, color, 0.85F, 0);
                break;
            default:
                sprite(FENIX, color, 1.0F, 0);
                break;
        }
    }

    /**
     * Asa em blocos com espessura, como um item na mão: as duas faces e só as bordas expostas.
     *
     * @param opacity transparência das cores principais
     * @param pulse relógio do brilho que corre pela asa; zero deixa parada
     */
    static void sprite(String[] art, int color, float opacity, float pulse) {
        double size = 1.25;
        for (int row = 0; row < art.length; row++) {
            for (int column = 0; column < 18; column++) {
                if (!filled(art, column, row)) {
                    continue;
                }
                char key = art[row].charAt(column);
                // Pequena variação de tom por bloco, como nas texturas do jogo.
                int tone = Mesh.shade(pixel(key, color), (float) (0.95 + ((column * 7 + row * 13) % 3) * 0.05));
                if (key == 'a' || key == 'b') {
                    tone = Mesh.alpha(tone, opacity);
                }
                if (pulse > 0) {
                    tone = Mesh.alpha(tone, (float) (0.72 + 0.28 * Math.sin(pulse * 0.2 - column * 0.45)));
                }
                double x = column * size;
                double y = (row - 7) * size;
                double x2 = x + size;
                double y2 = y + size;
                Mesh.quad(tone, x, y, 0.5, x2, y, 0.5, x2, y2, 0.5, x, y2, 0.5);
                Mesh.quad(tone, x, y, -0.5, x2, y, -0.5, x2, y2, -0.5, x, y2, -0.5);
                if (!filled(art, column, row - 1)) {
                    Mesh.quad(Mesh.shade(tone, 1.12F), x, y, -0.5, x2, y, -0.5, x2, y, 0.5, x, y, 0.5);
                }
                if (!filled(art, column, row + 1)) {
                    Mesh.quad(Mesh.shade(tone, 0.6F), x, y2, -0.5, x2, y2, -0.5, x2, y2, 0.5, x, y2, 0.5);
                }
                if (!filled(art, column - 1, row)) {
                    Mesh.quad(Mesh.shade(tone, 0.75F), x, y, -0.5, x, y, 0.5, x, y2, 0.5, x, y2, -0.5);
                }
                if (!filled(art, column + 1, row)) {
                    Mesh.quad(Mesh.shade(tone, 0.75F), x2, y, -0.5, x2, y, 0.5, x2, y2, 0.5, x2, y2, -0.5);
                }
            }
        }
    }

    static boolean filled(String[] art, int column, int row) {
        return row >= 0 && row < art.length && column >= 0 && column < 18 && art[row].charAt(column) != '.';
    }

    static int pixel(char key, int color) {
        switch (key) {
            case 'b':
                return Mesh.shade(color, 0.72F);
            case 'c':
                return Mesh.blend(color, 0xFFFFFFFF, 0.35F);
            case 'k':
                return 0xFF1B1C27;
            case 'w':
                return 0xFFF7F8FC;
            case 'm':
                return 0xFFD3D8E4;
            case 'n':
                return 0xFF7C8398;
            case 'y':
                return 0xFFFFC93C;
            case 'o':
                return Mesh.blend(color, 0xFFF58A27, 0.6F);
            case 'r':
                return Mesh.blend(color, 0xFFE8362C, 0.72F);
            default:
                return color;
        }
    }

    /** O braço da asa: três barras do ombro até a ponta. */
    static void arm(int color, double ex, double ey, double wx, double wy, double tx, double ty,
                            double radius) {
        rod(color, 4, 0.2, 0, 0, ex, ey, 0, radius, radius * 0.9);
        rod(color, 4, ex, ey, 0, wx, wy, 0, radius * 0.9, radius * 0.75);
        rod(color, 4, wx, wy, 0, tx, ty, 0, radius * 0.75, radius * 0.4);
    }

    /** Asa de penas: uma fileira comprida, uma curta por cima e o braço. */
    static void bird(int color, int tip) {
        for (int i = 0; i < 7; i++) {
            double t = i / 6.0;
            double bx = 2 + t * 17;
            double by = bez(-2, -11.5, -7, t);
            double tx = bez(2, 17, 23, t);
            double ty = bez(7.5, 14, -1.5, t);
            plume(Mesh.shade(color, i % 2 == 0 ? 0.9F : 0.82F), bx, by, tx, ty, 4.2, 0.3 + i * 0.025);
            plume(tip, bx + (tx - bx) * 0.62, by + (ty - by) * 0.62, tx, ty, 3.1, 0.36 + i * 0.025);
        }
        for (int i = 0; i < 6; i++) {
            double t = i / 5.0;
            double bx = 1.5 + t * 16;
            double by = bez(-1.5, -12, -7.8, t);
            plume(color, bx, by, bx + 1 + t * 1.5, by + 6.8 - t * 1.8, 4, 0.65 + i * 0.025);
        }
        arm(Mesh.blend(color, 0xFFFFFFFF, 0.3F), 6, -7.5, 14, -10, 21, -7, 1.25);
    }

    /** Um gomo de couro entre o punho e dois dedos, com a borda recortada. */
    static void web(int color, double cx, double cy, double ax, double ay, double bx, double by, double sag) {
        double mx = (ax + bx) / 2 + (cx - (ax + bx) / 2) * sag;
        double my = (ay + by) / 2 + (cy - (ay + by) / 2) * sag;
        Mesh.triangle(color, cx, cy, 0, ax, ay, 0, mx, my, 0);
        Mesh.triangle(Mesh.shade(color, 0.86F), cx, cy, 0, mx, my, 0, bx, by, 0);
    }

    /** Asa de dragão ou de morcego: poucos gomos e ossos grossos. */
    static void leather(int skin, int bones, int claw, double wx, double wy, double sag) {
        web(skin, wx, wy, 22.5, -6.5, 20.5, 4, sag);
        web(skin, wx, wy, 20.5, 4, 13, 10.5, sag);
        web(skin, wx, wy, 13, 10.5, 3, 8, sag);
        web(Mesh.shade(skin, 0.92F), wx, wy, 3, 8, 0.3, 0, 0.1);
        arm(bones, 5.5, -6.5, wx, wy, 22.5, -6.5, 1.15);
        rod(bones, 4, wx, wy, 0, 20.5, 4, 0, 0.6, 0.3);
        rod(bones, 4, wx, wy, 0, 13, 10.5, 0, 0.6, 0.3);
        rod(bones, 4, wx, wy, 0, 3, 8, 0, 0.55, 0.3);
        gem(claw, wx, wy - 0.6, 0, 1, 2.8);
    }

    static void fairy(int color) {
        int rim = Mesh.alpha(Mesh.blend(color, 0xFFFFFFFF, 0.55F), 0.95F);
        double[] upper = new double[]{0.6, -0.5, 5, -7.5, 12, -10.5, 20, -10, 20.5, -5.5, 16, -1.5, 8, 0.5};
        double[] lower = new double[]{0.6, 1, 8, 1.5, 13.5, 5, 13, 10, 8.5, 11.5, 3.5, 7.5};
        shape(Mesh.alpha(color, 0.5F), upper, 0);
        shape(Mesh.alpha(color, 0.4F), lower, 0);
        loop(rim, upper, 0, 0.4);
        loop(rim, lower, 0, 0.4);
        gem(0xFFF7F8FC, 16, -6.5, 0.4, 0.9, 0.9);
        gem(0xFFF7F8FC, 9.5, 7, 0.4, 0.7, 0.7);
    }

    static void butterfly(int color) {
        int dark = 0xFF2A2733;
        prism(dark, new double[]{0.5, -0.5, 4, -8, 12, -11, 21, -10.5, 22, -5, 17, 0, 8, 0.8}, 0.35, -0.35);
        prism(dark, new double[]{0.5, 1, 9, 1, 15.5, 4.5, 14.5, 10.5, 9, 12.5, 3, 8}, 0.32, -0.32);
        prism(color, new double[]{3, -2, 6, -7, 12.5, -9, 19, -8.8, 19.8, -5, 16, -1.8, 9, -1}, 0.5, -0.5);
        prism(Mesh.blend(color, 0xFFFFE27A, 0.5F), new double[]{3, 2.4, 9, 2.8, 13, 5.4, 12.4, 9, 9, 10.4, 5, 7.2},
                0.48, -0.48);
        Mesh.box(0xFFF7F8FC, 18.6, -8, -0.6, 1.4, 1.4, 1.2);
        Mesh.box(0xFFF7F8FC, 19.4, -5.4, -0.6, 1.1, 1.1, 1.2);
        Mesh.box(0xFFF7F8FC, 12.6, 9.4, -0.6, 1.1, 1.1, 1.2);
    }

    static void energy(int color, float age) {
        int core = Mesh.blend(color, 0xFFFFFFFF, 0.45F);
        for (int i = 0; i < 5; i++) {
            double t = i / 4.0;
            double pulse = 0.82 + 0.18 * Math.sin(age * 0.2 - i * 0.8);
            double tx = bez(21, 25, 9, t);
            double ty = bez(-10.5, 3, 12, t);
            plume(Mesh.alpha(color, (float) (0.4 * pulse)), 1, -1 + t * 2, tx, ty, 4.6 - t, 0.2 + i * 0.02);
            plume(Mesh.alpha(core, (float) pulse), 2, -1 + t * 2, tx * 0.9, ty * 0.9, 2 - t * 0.4, 0.4 + i * 0.02);
        }
        gem(core, 1, -0.4, 0.6, 1.5, 1.5);
    }

    static void mechanical(int color) {
        int steel = 0xFFC9CFDC;
        for (int i = 0; i < 5; i++) {
            double t = i / 4.0;
            double bx = 4 + t * 15;
            double by = bez(-6, -11, -7.5, t);
            double tx = 4.5 + t * 17.5;
            double ty = bez(9, 12, -0.5, t);
            double half = 0.35 + i * 0.025;
            prism(i % 2 == 0 ? steel : Mesh.shade(steel, 0.85F), new double[]{bx - 1.6, by, bx + 1.6, by, tx + 1.5,
                    ty - 2.5, tx, ty, tx - 1.5, ty - 1}, half, -half);
            stroke(color, bx, by + 2, tx - 0.1, ty - 3, 1, 0.8, half + 0.08);
            stroke(color, bx, by + 2, tx - 0.1, ty - 3, 1, 0.8, -half - 0.08);
        }
        arm(0xFF6C7388, 6.5, -8, 13, -9.8, 20, -7.5, 1.2);
        Mesh.box(color, -0.4, -1.2, -1.4, 2.6, 2.6, 2.8);
        Mesh.box(color, 5.4, -9, -1.3, 2.2, 2.2, 2.6);
    }

    /** Lasca de cristal: duas pirâmides unidas por um losango. */
    static void shard(int color, double bx, double by, double tx, double ty, double width) {
        double dx = tx - bx;
        double dy = ty - by;
        double length = Math.max(0.001, Math.hypot(dx, dy));
        double nx = -dy / length * width / 2;
        double ny = dx / length * width / 2;
        double mx = bx + dx * 0.35;
        double my = by + dy * 0.35;
        for (int face = -1; face <= 1; face += 2) {
            double mz = face * width * 0.3;
            Mesh.triangle(Mesh.shade(color, 1.2F), tx, ty, 0, mx + nx, my + ny, 0, mx, my, mz);
            Mesh.triangle(Mesh.shade(color, 0.88F), tx, ty, 0, mx - nx, my - ny, 0, mx, my, mz);
            Mesh.triangle(Mesh.shade(color, 1.0F), bx, by, 0, mx + nx, my + ny, 0, mx, my, mz);
            Mesh.triangle(Mesh.shade(color, 0.7F), bx, by, 0, mx - nx, my - ny, 0, mx, my, mz);
        }
    }

    static void crystal(int color) {
        int glass = Mesh.alpha(color, 0.9F);
        int pale = Mesh.alpha(Mesh.blend(color, 0xFFFFFFFF, 0.4F), 0.9F);
        shard(pale, 3, -2.5, 22.5, -10, 5);
        shard(glass, 3.5, -1, 22, 0.5, 4.6);
        shard(pale, 3, 0.5, 16.5, 8.5, 4.2);
        shard(glass, 2, 1.5, 8, 12, 3.6);
        shard(glass, 1.5, -3, 11, -11, 3.4);
    }

    static void wingReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.WINGS);
        switch (loadout.item(Slot.WINGS)) {
            case 1:
                bird(color, Mesh.blend(color, 0xFFFFFFFF, 0.2F));
                break;
            case 2:
                leather(color, Mesh.shade(color, 0.6F), 0xFFF1E9D6, 11, -8.5, 0.28);
                break;
            case 3:
                energy(color, age);
                break;
            case 4:
                fairy(color);
                break;
            case 5:
                leather(Mesh.shade(color, 0.58F), Mesh.shade(color, 0.36F), Mesh.shade(color, 0.85F), 9, -7.5, 0.4);
                break;
            case 6:
                butterfly(color);
                break;
            case 7:
                mechanical(color);
                break;
            case 8:
                crystal(color);
                break;
            default:
                bird(Mesh.blend(color, 0xFFE8362C, 0.45F), Mesh.blend(color, 0xFFFFD23C, 0.8F));
                break;
        }
    }
}
