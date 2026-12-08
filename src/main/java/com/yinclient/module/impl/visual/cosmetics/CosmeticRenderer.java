package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** Desenha os cosméticos no espaço do modelo: origem no pescoço, y para baixo, costas em +z. */
final class CosmeticRenderer {

    private CosmeticRenderer() {
    }

    static void draw(Loadout loadout, boolean sneaking, float swing, float headYaw, float headPitch, float age) {
        begin();
        try {
            if (loadout.item(Slot.CAPE) != 0) {
                back(sneaking);
                cape(loadout, swing, sneaking, age);
                GlStateManager.popMatrix();
            }
            if (loadout.item(Slot.WINGS) != 0) {
                back(sneaking);
                wings(loadout, age);
                GlStateManager.popMatrix();
            }
            if (loadout.item(Slot.BODY) != 0) {
                back(sneaking);
                scaleAround(0, 6, 2, loadout.bodySize);
                body(loadout, swing, age);
                GlStateManager.popMatrix();
            }
            if (loadout.item(Slot.HEAD) != 0 || loadout.item(Slot.FACE) != 0) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, sneaking ? 0.0625F : 0, 0);
                GlStateManager.rotate(headYaw, 0, 1, 0);
                GlStateManager.rotate(headPitch, 1, 0, 0);
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, -loadout.headLift * 0.0625F, 0);
                scaleAround(0, -4, 0, loadout.headSize);
                head(loadout, age);
                GlStateManager.popMatrix();
                GlStateManager.translate(0, -loadout.faceLift * 0.0625F, 0);
                face(loadout, age);
                GlStateManager.popMatrix();
            }
            if (loadout.item(Slot.AURA) != 0) {
                GlStateManager.pushMatrix();
                scaleAround(0, 11, 0, loadout.auraSize);
                aura(loadout, age * loadout.auraSpeed / 100.0F);
                GlStateManager.popMatrix();
            }
        } finally {
            end();
        }
    }

    /**
     * Um único item sobre uma silhueta discreta, para o catálogo do menu. A matriz já deve
     * estar posicionada na origem do modelo, em unidades de bloco.
     */
    static void showcase(Slot slot, Loadout loadout, float age) {
        begin();
        try {
            switch (slot) {
                case CAPE:
                    cape(loadout, 0, false, age);
                    break;
                case WINGS:
                    wings(loadout, age);
                    break;
                case HEAD:
                    Mesh.box(0xFF4A5064, -4, -8, -4, 8, 8, 8);
                    head(loadout, age);
                    break;
                case FACE:
                    Mesh.box(0xFF6A7087, -4, -8, -4, 8, 8, 8);
                    face(loadout, age);
                    break;
                case BODY:
                    Mesh.box(0xFF4A5064, -4, 0, -2, 8, 12, 4);
                    body(loadout, 0, age);
                    break;
                default:
                    Mesh.box(0xFF4A5064, -4, -8, -4, 8, 8, 8);
                    Mesh.box(0xFF4A5064, -4, 0, -2, 8, 22, 4);
                    aura(loadout, age);
                    break;
            }
        } finally {
            end();
        }
    }

    private static void begin() {
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void end() {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
    }

    /** Aumenta ou diminui o que vier depois, mantendo parado o ponto dado em pixels do modelo. */
    private static void scaleAround(float x, float y, float z, int percent) {
        float factor = percent / 100.0F;
        GlStateManager.translate(x * 0.0625F, y * 0.0625F, z * 0.0625F);
        GlStateManager.scale(factor, factor, factor);
        GlStateManager.translate(-x * 0.0625F, -y * 0.0625F, -z * 0.0625F);
    }

    /** Abre uma matriz presa ao tronco, acompanhando o agachar. */
    private static void back(boolean sneaking) {
        GlStateManager.pushMatrix();
        if (sneaking) {
            GlStateManager.translate(0, 0.2F, 0);
            GlStateManager.rotate(28.6F, 1, 0, 0);
        }
    }

    private static void cape(Loadout loadout, float swing, boolean sneaking, float age) {
        GlStateManager.translate(0, 0, 0.145F);
        float lift = 6 + (Math.min(1.0F, swing) * 55 + (float) Math.sin(age * 0.08F) * 2) * loadout.capeFlow / 100;
        GlStateManager.rotate(sneaking ? lift * 0.5F : lift, 1, 0, 0);
        if (loadout.capeTexture >= 0) {
            picture(loadout.capeTexture, swing, age, loadout.capeFlow);
            return;
        }
        double width = 10.0 / CapeArt.COLUMNS;
        double height = 16.0 / CapeArt.ROWS;
        for (int row = 0; row < CapeArt.ROWS; row++) {
            double top = ripple(row, swing, age, loadout.capeFlow);
            double bottom = ripple(row + 1, swing, age, loadout.capeFlow);
            for (int column = 0; column < CapeArt.COLUMNS; column++) {
                double x = -5 + column * width;
                double y = row * height;
                int color = CapeArt.color(loadout.item(Slot.CAPE), loadout.color(Slot.CAPE), loadout.capeDetail,
                        column, row, age);
                Mesh.quad(color, x, y, top, x + width, y, top, x + width, y + height, bottom, x, y + height, bottom);
            }
        }
    }

    /** A imagem do usuário no lugar dos desenhos, com o mesmo tamanho da capa. */
    private static void picture(int texture, float swing, float age, int flow) {
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(texture);
        GlStateManager.color(1, 1, 1, 1);
        double half = 5 * 0.0625;
        double length = 16 * 0.0625;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        // Visto das costas, o lado de x positivo fica à esquerda: ali começa a imagem.
        for (int row = 0; row < CapeArt.ROWS; row++) {
            double from = (double) row / CapeArt.ROWS;
            double to = (double) (row + 1) / CapeArt.ROWS;
            double top = ripple(row, swing, age, flow) * 0.0625;
            double bottom = ripple(row + 1, swing, age, flow) * 0.0625;
            buffer.pos(-half, length * from, top).tex(1, from).endVertex();
            buffer.pos(half, length * from, top).tex(0, from).endVertex();
            buffer.pos(half, length * to, bottom).tex(0, to).endVertex();
            buffer.pos(-half, length * to, bottom).tex(1, to).endVertex();
        }
        tessellator.draw();
        GlStateManager.disableTexture2D();
    }

    /** Onda que desce pela capa: leve parado, mais forte correndo. Zero no ombro. */
    private static double ripple(int row, float swing, float age, int flow) {
        return Math.sin(age * 0.25 - row * 0.45) * (0.15 + Math.min(1.0F, swing) * 0.9) * (flow / 100.0)
                * row / CapeArt.ROWS;
    }

    private static void wings(Loadout loadout, float age) {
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

    private static final String[] ANJO = {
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

    private static final String[] DRAGAO = {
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

    private static final String[] ENERGIA = {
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

    private static final String[] FADA = {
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

    private static final String[] MORCEGO = {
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

    private static final String[] BORBOLETA = {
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

    private static final String[] MECANICA = {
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

    private static final String[] CRISTAL = {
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

    private static final String[] FENIX = {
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

    private static void wing(Loadout loadout, float age) {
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
    private static void sprite(String[] art, int color, float opacity, float pulse) {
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

    private static boolean filled(String[] art, int column, int row) {
        return row >= 0 && row < art.length && column >= 0 && column < 18 && art[row].charAt(column) != '.';
    }

    private static int pixel(char key, int color) {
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

    /** Ponto de uma curva de Bézier quadrática. */
    private static double bez(double a, double b, double c, double t) {
        return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c;
    }

    /** Traço de espessura variável no plano das asas. */
    private static void stroke(int color, double ax, double ay, double bx, double by, double wa, double wb, double z) {
        double length = Math.max(0.001, Math.hypot(bx - ax, by - ay));
        double nx = -(by - ay) / length / 2;
        double ny = (bx - ax) / length / 2;
        Mesh.quad(color, ax + nx * wa, ay + ny * wa, z, bx + nx * wb, by + ny * wb, z, bx - nx * wb, by - ny * wb, z,
                ax - nx * wa, ay - ny * wa, z);
    }

    /** Polígono cheio, em leque a partir do centro. */
    private static void shape(int color, double[] p, double z) {
        int n = p.length / 2;
        double cx = 0;
        double cy = 0;
        for (int i = 0; i < n; i++) {
            cx += p[i * 2] / n;
            cy += p[i * 2 + 1] / n;
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            Mesh.triangle(color, cx, cy, z, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z);
        }
    }

    /** Parede redonda entre duas alturas (cilindro, cone ou um pedaço torto de um deles). */
    private static void tube(int color, int sides, double x0, double y0, double z0, double r0, double x1, double y1,
                             double z1, double r1) {
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double b = Math.PI * 2 * (i + 1) / sides;
            int tone = Mesh.shade(color, (float) (0.82 + 0.22 * Math.cos((a + b) / 2 - 4.2)));
            Mesh.quad(tone, x0 + Math.cos(a) * r0, y0, z0 + Math.sin(a) * r0, x0 + Math.cos(b) * r0, y0,
                    z0 + Math.sin(b) * r0, x1 + Math.cos(b) * r1, y1, z1 + Math.sin(b) * r1,
                    x1 + Math.cos(a) * r1, y1, z1 + Math.sin(a) * r1);
        }
    }

    /** Arruela deitada; com raio de dentro zero, um disco. */
    private static void washer(int color, double y, double inner, double outer) {
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20;
            double b = Math.PI * 2 * (i + 1) / 20;
            Mesh.quad(color, Math.cos(a) * inner, y, Math.sin(a) * inner, Math.cos(a) * outer, y, Math.sin(a) * outer,
                    Math.cos(b) * outer, y, Math.sin(b) * outer, Math.cos(b) * inner, y, Math.sin(b) * inner);
        }
    }

    private static void ball(int color, double x, double y, double z, double radius) {
        for (int i = 0; i < 6; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 6;
            double b = -Math.PI / 2 + Math.PI * (i + 1) / 6;
            tube(Mesh.shade(color, 1.14F - i * 0.07F), 10, x, y + Math.sin(a) * radius, z, Math.cos(a) * radius, x,
                    y + Math.sin(b) * radius, z, Math.cos(b) * radius);
        }
    }

    /** Placa de contorno {x, y...} com espessura, entre as profundidades z0 (frente) e z1. */
    private static void prism(int color, double[] p, double z0, double z1) {
        shape(color, p, z0);
        shape(Mesh.shade(color, 0.82F), p, z1);
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            Mesh.quad(Mesh.shade(color, 0.68F), p[i * 2], p[i * 2 + 1], z0, p[j * 2], p[j * 2 + 1], z0, p[j * 2],
                    p[j * 2 + 1], z1, p[i * 2], p[i * 2 + 1], z1);
        }
    }

    private static void head(Loadout loadout, float age) {
        if (loadout.pixel(Slot.HEAD)) {
            headBlocks(loadout, age);
            return;
        }
        int color = loadout.color(Slot.HEAD);
        switch (loadout.item(Slot.HEAD)) {
            case 1: {
                double y = -11.6 + Math.sin(age * 0.1F) * 0.4;
                tube(color, 20, 0, y, 0, 4.8, 0, y - 0.8, 0, 4.8);
                tube(Mesh.shade(color, 0.8F), 20, 0, y, 0, 3.7, 0, y - 0.8, 0, 3.7);
                washer(Mesh.blend(color, 0xFFFFFFFF, 0.45F), y - 0.8, 3.7, 4.8);
                washer(Mesh.shade(color, 0.7F), y, 3.7, 4.8);
                washer(Mesh.alpha(color, 0.28F), y - 0.4, 2.8, 5.9);
                break;
            }
            case 2:
                crown(color);
                break;
            case 3: {
                int brim = Mesh.shade(color, 0.82F);
                tube(brim, 20, 0, -8.5, 0, 6.4, 0, -9.2, 0, 6.4);
                washer(brim, -9.2, 0, 6.4);
                washer(Mesh.shade(color, 0.6F), -8.5, 0, 6.4);
                tube(color, 20, 0, -9.2, 0, 4, 0, -15.6, 0, 4.4);
                washer(Mesh.shade(color, 1.12F), -15.6, 0, 4.4);
                tube(Mesh.shade(color, 0.36F), 20, 0, -9.2, 0, 4.12, 0, -10.9, 0, 4.18);
                Mesh.box(0xFFF5E6B0, -1, -10.8, -4.4, 2, 1.5, 0.3);
                Mesh.box(Mesh.shade(color, 0.36F), -0.5, -10.4, -4.45, 1, 0.7, 0.2);
                break;
            }
            case 4:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 8; i++) {
                        double t = i / 8.0;
                        double u = (i + 1) / 8.0;
                        tube(Mesh.shade(color, (float) (0.72 + t * 0.55)), 8, side * bez(2.6, 6.6, 5.4, t),
                                bez(-8.3, -9, -13.8, t), -1, 1.4 - t * 1.25, side * bez(2.6, 6.6, 5.4, u),
                                bez(-8.3, -9, -13.8, u), -1, 1.4 - u * 1.25);
                    }
                }
                break;
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    prism(color, new double[]{side * 0.9, -8.4, side * 2.5, -11.3, side * 3.9, -12.6,
                            side * 4.4, -11.2, side * 4.6, -8.4}, -1.8, -0.4);
                    shape(0xFFF2A7B8, new double[]{side * 1.9, -8.8, side * 3, -10.8, side * 3.8, -11.5,
                            side * 4, -8.8}, -1.86);
                }
                break;
            case 6: {
                Mesh.box(color, -4.7, -9.4, -4.7, 9.4, 2, 9.4);
                Mesh.box(Mesh.shade(color, 1.06F), -4.1, -10.4, -4.1, 8.2, 1, 8.2);
                Mesh.box(Mesh.shade(color, 1.12F), -3, -11, -3, 6, 0.6, 6);
                ball(Mesh.shade(color, 0.75F), 0, -11.1, 0, 0.8);
                int visor = Mesh.shade(color, 0.72F);
                Mesh.quad(visor, -4.3, -7.9, -4.7, 4.3, -7.9, -4.7, 3.4, -7.6, -7.4, -3.4, -7.6, -7.4);
                Mesh.quad(Mesh.shade(visor, 0.85F), -3.4, -7.6, -7.4, 3.4, -7.6, -7.4, 1.7, -7.5, -8.5, -1.7, -7.5, -8.5);
                Mesh.box(Mesh.blend(color, 0xFFFFFFFF, 0.75F), -1.2, -9.3, -4.85, 2.4, 1.4, 0.2);
                break;
            }
            case 7: {
                for (int i = 0; i < 4; i++) {
                    double t = i / 4.0;
                    double u = (i + 1) / 4.0;
                    tube(Mesh.shade(color, 1 - i * 0.04F), 16, bez(0, 0, 6.2, t), bez(-9.4, -17.5, -13.6, t), 0,
                            4.5 - t * 3.8, bez(0, 0, 6.2, u), bez(-9.4, -17.5, -13.6, u), 0, 4.5 - u * 3.8);
                }
                for (int i = 0; i < 20; i++) {
                    double a = Math.PI * 2 * i / 20;
                    Mesh.box(Mesh.shade(0xFFF7F8FC, 1 - (i % 2) * 0.07F), Math.cos(a) * 4.5 - 1, -9.9 + (i % 2) * 0.3,
                            Math.sin(a) * 4.5 - 1, 2, 1.8, 2);
                }
                ball(0xFFF7F8FC, 6.4, -13.2, 0, 1.6);
                break;
            }
            case 8: {
                int brim = Mesh.shade(color, 0.7F);
                tube(brim, 20, 0, -8.5, 0, 7.4, 0, -9, 0, 7.4);
                washer(brim, -9, 0, 7.4);
                washer(Mesh.shade(color, 0.5F), -8.5, 0, 7.4);
                for (int i = 0; i < 6; i++) {
                    double t = i / 6.0;
                    double u = (i + 1) / 6.0;
                    tube(Mesh.shade(color, 1 - i * 0.03F), 16, bez(0, -0.6, 4.8, t), bez(-9, -17.5, -17, t),
                            bez(0, 0, 2, t), 4.5 - t * 4.35, bez(0, -0.6, 4.8, u), bez(-9, -17.5, -17, u),
                            bez(0, 0, 2, u), 4.5 - u * 4.35);
                }
                tube(0xFF6B4A86, 20, 0, -9, 0, 4.75, 0, -10.4, 0, 4.4);
                Mesh.box(0xFFF5C84C, -1.1, -10.5, -4.75, 2.2, 1.5, 0.3);
                Mesh.box(0xFF6B4A86, -0.5, -10.1, -4.8, 1, 0.7, 0.2);
                break;
            }
            case 9:
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * i / 12;
                    double b = Math.PI * (i + 1) / 12;
                    double ax = Math.cos(a) * 4.9;
                    double ay = -5 - Math.sin(a) * 4.5;
                    double bx = Math.cos(b) * 4.9;
                    double by = -5 - Math.sin(b) * 4.5;
                    prism(0xFF2B2E3A, new double[]{ax, ay, bx, by, bx * 1.12, by - Math.sin(b) * 0.5,
                            ax * 1.12, ay - Math.sin(a) * 0.5}, -0.8, 0.8);
                }
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(0xFF2B2E3A, side * 4.7 - 0.5, -6.6, -2.2, 1, 4.6, 4.4);
                    Mesh.box(color, side * 5.5 - 0.5, -6.2, -1.8, 1, 3.8, 3.6);
                    Mesh.box(Mesh.blend(color, 0xFFFFFFFF, 0.45F), side * 6.05 - 0.1, -5.2, -0.8, 0.2, 1.8, 1.6);
                }
                stroke(0xFF2B2E3A, -5.2, -2.6, -4.4, -2, 0.7, 0.5, -3.2);
                Mesh.box(0xFF2B2E3A, -5.2, -2.7, -5, 0.5, 0.5, 3);
                ball(color, -4.7, -2.4, -5.2, 0.75);
                break;
            case 10:
                for (int side = -1; side <= 1; side += 2) {
                    double sway = Math.sin(age * 0.07 + side) * 0.35;
                    prism(color, new double[]{side * 1.2, -8.4, side * 0.8, -11.6, side * 1.1 + sway, -14.8,
                            side * 2.1 + sway, -16.4, side * 3.2 + sway, -15, side * 3.5, -11.6, side * 3,
                            -8.4}, -0.9, 0.3);
                    shape(0xFFF2A7B8, new double[]{side * 1.8, -9, side * 1.6, -11.8, side * 1.8 + sway, -14.4,
                            side * 2.2 + sway, -15.1, side * 2.7 + sway, -14.4, side * 2.8, -11.8, side * 2.5,
                            -9}, -0.96);
                }
                break;
            case 11:
                for (int side = -1; side <= 1; side += 2) {
                    prism(Mesh.shade(color, 0.82F), new double[]{2.4, -8.4, 2.4 + side * 1.2, -6.2,
                            2.4 + side * 2.6, -6.4, 2.4 + side * 1, -8.8}, -2.9, -2.5);
                    prism(color, new double[]{2.4, -9.4, 2.4 + side * 1.8, -11.4, 2.4 + side * 3.5, -11.2,
                            2.4 + side * 3.9, -9.6, 2.4 + side * 3.3, -7.9, 2.4 + side * 1.8, -8}, -3.4, -2.4);
                    shape(Mesh.shade(color, 0.72F), new double[]{2.4 + side * 0.6, -9.2, 2.4 + side * 2.6, -10.1,
                            2.4 + side * 2.4, -9}, -3.46);
                }
                ball(Mesh.shade(color, 0.85F), 2.4, -9, -3, 1.1);
                break;
            case 12:
                for (int i = 0; i < 4; i++) {
                    double along = i < 2 ? 0 : 1;
                    double at = i % 2 == 0 ? -4.4 : 4.4;
                    Mesh.box(0xFF3E7C4A, along == 0 ? -4.6 : at - 0.25, -8.9, along == 0 ? at - 0.25 : -4.6,
                            along == 0 ? 9.2 : 0.5, 0.5, along == 0 ? 0.5 : 9.2);
                }
                for (int i = 0; i < 12; i++) {
                    double a = Math.PI * 2 * i / 12;
                    double reach = 4.55 / Math.max(Math.abs(Math.cos(a)), Math.abs(Math.sin(a)));
                    double x = Math.cos(a) * reach;
                    double z = Math.sin(a) * reach;
                    if (i % 2 == 1) {
                        Mesh.box(0xFF5DA864, x - 0.8, -8.9, z - 0.8, 1.6, 0.4, 1.6);
                    } else {
                        int petals = i % 4 == 0 ? color : Mesh.blend(color, 0xFFFFFFFF, 0.65F);
                        double size = i == 8 || i == 10 ? 1.25 : 1;
                        Mesh.box(petals, x - size * 1.1, -9.3 - size * 0.4, z - 0.45, size * 2.2, size * 0.8, 0.9);
                        Mesh.box(petals, x - 0.45, -9.3 - size * 0.4, z - size * 1.1, 0.9, size * 0.8, size * 2.2);
                        Mesh.box(petals, x - 0.45, -9.3 - size * 1.1, z - 0.45, 0.9, size * 2.2, 0.9);
                        ball(0xFFFFD84A, x * 1.1, -9.3, z * 1.1, 0.55);
                    }
                }
                break;
            case 13:
                for (int side = -1; side <= 1; side += 2) {
                    double bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                    for (int i = 0; i < 5; i++) {
                        double t = i / 5.0;
                        double u = (i + 1) / 5.0;
                        tube(0xFF4A4E5E, 6, side * bez(1.6, 1.4, 3.4, t) + bob * t, bez(-8.4, -12, -13.4, t), 0,
                                0.28, side * bez(1.6, 1.4, 3.4, u) + bob * u, bez(-8.4, -12, -13.4, u), 0, 0.28);
                    }
                    ball(color, side * 3.4 + bob, -13.9, 0, 1.15);
                    ball(Mesh.alpha(color, 0.25F), side * 3.4 + bob, -13.9, 0, 1.8);
                }
                break;
            default:
                break;
        }
    }

    // ==== Estilo Realista (volumes arredondados) e acessórios do estilo Pixel ====

    /** Curva da asa: as pontas se afastam das costas. */
    private static double bow(double x) {
        return x * x * 0.0048;
    }

    /** Haste redonda entre dois pontos quaisquer, afinando de ra para rb. */
    private static void rod(int color, int sides, double ax, double ay, double az, double bx, double by, double bz,
                            double ra, double rb) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
        dx /= length;
        dy /= length;
        dz /= length;
        boolean flat = Math.abs(dz) > 0.9;
        double ux = flat ? 0 : dy;
        double uy = flat ? dz : -dx;
        double uz = flat ? -dy : 0;
        double norm = Math.max(0.001, Math.sqrt(ux * ux + uy * uy + uz * uz));
        ux /= norm;
        uy /= norm;
        uz /= norm;
        double vx = dy * uz - dz * uy;
        double vy = dz * ux - dx * uz;
        double vz = dx * uy - dy * ux;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double b = Math.PI * 2 * (i + 1) / sides;
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            double cb = Math.cos(b);
            double sb = Math.sin(b);
            int tone = Mesh.shade(color, (float) (0.86 + 0.2 * Math.cos((a + b) / 2 - 0.8)));
            Mesh.quad(tone, ax + (ux * ca + vx * sa) * ra, ay + (uy * ca + vy * sa) * ra, az + (uz * ca + vz * sa) * ra,
                    ax + (ux * cb + vx * sb) * ra, ay + (uy * cb + vy * sb) * ra, az + (uz * cb + vz * sb) * ra,
                    bx + (ux * cb + vx * sb) * rb, by + (uy * cb + vy * sb) * rb, bz + (uz * cb + vz * sb) * rb,
                    bx + (ux * ca + vx * sa) * rb, by + (uy * ca + vy * sa) * rb, bz + (uz * ca + vz * sa) * rb);
        }
    }

    /** Pedra facetada: um octaedro, com a ponta de cima na altura dada. */
    private static void gem(int color, double x, double y, double z, double r, double up) {
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i;
            double b = Math.PI / 2 * (i + 1);
            float light = (float) (0.92 + 0.2 * Math.cos(a - 3.6));
            Mesh.triangle(Mesh.shade(color, light * 1.08F), x, y - up, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                    x + Math.cos(b) * r, y, z + Math.sin(b) * r);
            Mesh.triangle(Mesh.shade(color, light * 0.8F), x, y + r, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                    x + Math.cos(b) * r, y, z + Math.sin(b) * r);
        }
    }

    /** Pena com nervura saliente: as duas metades pegam luzes diferentes e dão volume. */
    private static void feather(int base, int tip, double bx, double by, double tx, double ty, double width, double z) {
        double dx = tx - bx;
        double dy = ty - by;
        double length = Math.max(0.001, Math.hypot(dx, dy));
        double nx = -dy / length;
        double ny = dx / length;
        double[] at = new double[]{0, 0.3, 0.65, 0.88, 1};
        double[] wide = new double[]{0.45, 0.95, 1, 0.68, 0.06};
        for (int i = 0; i < 4; i++) {
            double ax = bx + dx * at[i];
            double ay = by + dy * at[i];
            double cx = bx + dx * at[i + 1];
            double cy = by + dy * at[i + 1];
            double wa = width * wide[i] / 2;
            double wc = width * wide[i + 1] / 2;
            double az = z + bow(ax);
            double cz = z + bow(cx);
            int tone = Mesh.blend(base, tip, (float) (i / 3.0));
            Mesh.quad(Mesh.shade(tone, 1.06F), ax, ay, az + 0.35, cx, cy, cz + 0.35, cx + nx * wc, cy + ny * wc, cz,
                    ax + nx * wa, ay + ny * wa, az);
            Mesh.quad(Mesh.shade(tone, 0.86F), ax, ay, az + 0.35, cx, cy, cz + 0.35, cx - nx * wc, cy - ny * wc, cz,
                    ax - nx * wa, ay - ny * wa, az);
        }
    }

    /** Asa de ave em três camadas de penas sobre o osso do ombro. */
    private static void bird(int color, int tip, double flicker) {
        int soft = Mesh.blend(color, tip, 0.35F);
        for (int i = 0; i < 9; i++) {
            double t = i / 8.0;
            double x = bez(9, 17, 21, t);
            double y = bez(-6.8, -9.4, -6.6, t);
            double wave = Math.sin(flicker * 0.25 - i * 0.7) * 0.7;
            feather(soft, tip, x, y, 10.5 + t * 12 + wave, 7.5 + Math.sin(t * 3) * 3.5 - t * 6.5 + wave, 3.2,
                    -0.3 + t * 0.2);
        }
        for (int i = 0; i < 7; i++) {
            double t = i / 6.0;
            double wave = Math.sin(flicker * 0.25 - i * 0.9) * 0.5;
            feather(color, soft, 1 + t * 10, -0.6 - t * 6.6, 1.4 + t * 9 + wave, 8 + t * 3.2 + wave, 3.4,
                    0.1 + (i % 2) * 0.06);
        }
        for (int i = 0; i < 12; i++) {
            double t = i / 11.0;
            double x = bez(0.6, 9, 20, t);
            double y = bez(-0.8, -10.4, -7, t);
            feather(Mesh.blend(color, 0xFFFFFFFF, 0.25F), color, x, y, x + 0.6 + t * 1.8, y + 6.2 - t * 1.2, 2.8, 0.55);
        }
        for (int i = 0; i < 10; i++) {
            double t = i / 9.0;
            double x = bez(0.4, 9, 19, t);
            double y = bez(-1, -10.8, -7.8, t);
            feather(Mesh.blend(color, 0xFFFFFFFF, 0.5F), Mesh.blend(color, 0xFFFFFFFF, 0.2F), x, y, x + 1, y + 3.2, 2.2,
                    0.95);
        }
        for (int i = 0; i < 10; i++) {
            double t = i / 10.0;
            double u = (i + 1) / 10.0;
            double ax = bez(0, 9, 21, t);
            double bx = bez(0, 9, 21, u);
            rod(Mesh.blend(color, 0xFFFFFFFF, 0.3F), 6, ax, bez(0, -12, -6.8, t), bow(ax) + 0.8, bx,
                    bez(0, -12, -6.8, u), bow(bx) + 0.8, 1.05 - t * 0.7, 1.05 - u * 0.7);
        }
    }

    /** Membrana entre o ponto c e a borda curva de a até b, um pouco enfunada. */
    private static void web(int color, double cx, double cy, double ax, double ay, double bx, double by, double sag) {
        double mx = (ax + bx) / 2 + (cx - (ax + bx) / 2) * sag;
        double my = (ay + by) / 2 + (cy - (ay + by) / 2) * sag;
        for (int i = 0; i < 6; i++) {
            double t = i / 6.0;
            double u = (i + 1) / 6.0;
            double px = bez(ax, mx, bx, t);
            double py = bez(ay, my, by, t);
            double qx = bez(ax, mx, bx, u);
            double qy = bez(ay, my, by, u);
            double ix = (cx + px) / 2;
            double iy = (cy + py) / 2;
            double jx = (cx + qx) / 2;
            double jy = (cy + qy) / 2;
            double belly = Math.sin(Math.PI * (t + u) / 2) * 0.9;
            float light = (float) (0.82 + 0.26 * (t + u) / 2);
            Mesh.triangle(Mesh.shade(color, light), cx, cy, bow(cx), ix, iy, bow(ix) - belly, jx, jy, bow(jx) - belly);
            Mesh.quad(Mesh.shade(color, light * 0.92F), ix, iy, bow(ix) - belly, px, py, bow(px), qx, qy, bow(qx), jx, jy,
                    bow(jx) - belly);
        }
    }

    private static void bone(int color, double ax, double ay, double bx, double by, double ra, double rb) {
        double mx = (ax + bx) / 2;
        double my = (ay + by) / 2 - 0.7;
        rod(color, 6, ax, ay, bow(ax), mx, my, bow(mx), ra, (ra + rb) / 2);
        rod(color, 6, mx, my, bow(mx), bx, by, bow(bx), (ra + rb) / 2, rb);
    }

    /** Asa de dragão ou de morcego: ossos, dedos e membrana recortada. */
    private static void leather(int skin, int bones, int claw, double wx, double wy, double sag) {
        web(skin, wx, wy, 22.5, -6.5, 20.5, 3.5, sag);
        web(Mesh.shade(skin, 0.94F), wx, wy, 20.5, 3.5, 15, 10, sag);
        web(skin, wx, wy, 15, 10, 8, 11.5, sag);
        web(Mesh.shade(skin, 0.94F), wx, wy, 8, 11.5, 0.5, 4, sag);
        web(Mesh.shade(skin, 0.9F), wx, wy, 0.5, 4, 0.3, -0.5, 0.05);
        bone(bones, 0.2, 0, 5.5, -6.5, 1.25, 0.95);
        bone(bones, 5.5, -6.5, wx, wy, 0.95, 0.8);
        bone(bones, wx, wy, 22.5, -6.5, 0.7, 0.18);
        bone(bones, wx, wy, 20.5, 3.5, 0.55, 0.15);
        bone(bones, wx, wy, 15, 10, 0.55, 0.15);
        bone(bones, wx, wy, 8, 11.5, 0.5, 0.14);
        gem(claw, wx, wy - 0.4, bow(wx), 0.9, 2.8);
        gem(claw, 22.7, -6.5, bow(22.7), 0.45, 1.2);
        gem(claw, 5.5, -6.8, bow(5.5), 0.7, 2);
    }

    /** Lóbulo translúcido ou pintado, entre duas curvas que saem da raiz. */
    private static void lobe(int color, int rim, double rx, double ry, double tx, double ty, double ax, double ay,
                             double bx, double by, double z, double edge) {
        double cx = (rx + tx) / 2;
        double cy = (ry + ty) / 2;
        for (int side = 0; side < 2; side++) {
            double kx = side == 0 ? ax : bx;
            double ky = side == 0 ? ay : by;
            for (int i = 0; i < 10; i++) {
                double t = i / 10.0;
                double u = (i + 1) / 10.0;
                double px = bez(rx, kx, tx, t);
                double py = bez(ry, ky, ty, t);
                double qx = bez(rx, kx, tx, u);
                double qy = bez(ry, ky, ty, u);
                Mesh.triangle(Mesh.shade(color, (float) (0.88 + 0.24 * (t + u) / 2)), cx, cy, bow(cx) + z, px, py,
                        bow(px) + z, qx, qy, bow(qx) + z);
                if (edge > 0) {
                    rod(rim, 4, px, py, bow(px) + z, qx, qy, bow(qx) + z, edge, edge);
                }
            }
        }
    }

    private static void vein(int color, double ax, double ay, double bx, double by, double width) {
        double mx = (ax + bx) / 2;
        double my = (ay + by) / 2 - 0.8;
        rod(color, 4, ax, ay, bow(ax) + 0.2, mx, my, bow(mx) + 0.2, width, width * 0.75);
        rod(color, 4, mx, my, bow(mx) + 0.2, bx, by, bow(bx) + 0.2, width * 0.75, width * 0.3);
    }

    private static void fairy(int color) {
        int glass = Mesh.alpha(color, 0.42F);
        int light = Mesh.alpha(Mesh.blend(color, 0xFFFFFFFF, 0.55F), 0.9F);
        lobe(glass, light, 0.4, 0, 20, -10, 3, -12, 21, 0, 0, 0.22);
        lobe(Mesh.alpha(color, 0.34F), light, 0.4, 1, 13.5, 11.5, 15, 0, 3, 13, -0.15, 0.2);
        vein(light, 0.4, 0, 19, -9.4, 0.22);
        vein(light, 3, -2.4, 16, -3.4, 0.16);
        vein(light, 6, -4.6, 13, -9, 0.14);
        vein(light, 0.4, 1, 12.6, 10.6, 0.2);
        vein(light, 3, 3.4, 11.5, 4.6, 0.14);
        gem(0xFFF7F8FC, 14, -5.4, bow(14) + 0.5, 0.5, 0.5);
        gem(0xFFF7F8FC, 9, 6.4, bow(9) + 0.5, 0.4, 0.4);
    }

    private static void butterfly(int color) {
        int dark = 0xFF1B1C27;
        lobe(dark, dark, 0.4, -0.5, 21, -10, 4, -13.5, 23, 1.5, 0, 0.3);
        lobe(dark, dark, 0.4, 1, 14, 11.5, 18, 0.5, 5, 14, -0.1, 0.3);
        for (int face = -1; face <= 1; face += 2) {
            double z = face * 0.22;
            lobe(color, color, 1.8, -1.2, 18.4, -8.7, 5.4, -11.4, 19.6, 0, z, 0);
            lobe(Mesh.blend(color, 0xFFFFE27A, 0.45F), color, 1.8, 1.8, 12.4, 9.4, 14.6, 2, 5.4, 11.4, z - 0.1, 0);
        }
        vein(dark, 1, -0.8, 19.4, -8.6, 0.28);
        vein(dark, 1, -0.6, 17.6, -2.6, 0.24);
        vein(dark, 1, -1, 11, -9.8, 0.22);
        vein(dark, 1, 1.4, 13, 9.8, 0.26);
        vein(dark, 1, 1.4, 6, 9.4, 0.2);
        gem(0xFFF7F8FC, 19.6, -8, bow(19.6), 0.6, 0.6);
        gem(0xFFF7F8FC, 20, -4.6, bow(20), 0.45, 0.45);
        gem(0xFFF7F8FC, 18.2, -1.4, bow(18.2), 0.45, 0.45);
        gem(0xFFF7F8FC, 13, 9, bow(13), 0.5, 0.5);
        gem(0xFFF7F8FC, 15.2, 5.4, bow(15.2), 0.45, 0.45);
    }

    private static void energy(int color, float age) {
        int core = Mesh.blend(color, 0xFFFFFFFF, 0.65F);
        for (int i = 0; i < 6; i++) {
            double t = i / 5.0;
            double pulse = 0.75 + 0.25 * Math.sin(age * 0.2 - i * 0.8);
            double bx = 0.6 + t * 3.4;
            double by = -1 - t * 1.6 + t * t * 2.4;
            double tx = 21.5 - t * t * 13;
            double ty = -10.5 + t * 22;
            feather(Mesh.alpha(color, (float) (0.28 * pulse)), Mesh.alpha(color, 0.08F), bx, by, tx + 1.2, ty + (t - 0.4) * 1.4,
                    4.6 - t, -0.4);
            feather(Mesh.alpha(core, (float) (0.95 * pulse)), Mesh.alpha(color, (float) (0.7 * pulse)), bx, by, tx, ty,
                    2.1 - t * 0.5, 0.15);
        }
        gem(core, 1, -0.6, 0.8, 1.3, 1.3);
    }

    private static void mechanical(int color) {
        int steel = 0xFFD3D8E4;
        int iron = 0xFF7C8398;
        for (int i = 0; i < 6; i++) {
            double t = i / 5.0;
            double bx = 4 + t * 15;
            double by = bez(-5.4, -9.6, -7, t);
            double tx = 4.6 + t * 17.5;
            double ty = 8.5 + Math.sin(t * 3.1) * 3 - t * 7;
            double z = bow(bx) - 0.5 + i * 0.07;
            prism(i % 2 == 0 ? steel : Mesh.shade(steel, 0.88F), new double[]{bx - 1.2, by, bx + 1.3, by, tx + 1,
                    ty - 2.4, tx, ty, tx - 1.1, ty - 1.4}, z + 0.55, z);
            stroke(color, bx, by + 1.6, tx - 0.15, ty - 2.6, 0.75, 0.35, z + 0.6);
            stroke(color, bx, by + 1.6, tx - 0.15, ty - 2.6, 0.75, 0.35, z - 0.06);
        }
        rod(iron, 8, 0, 0, 0.3, 7, -8, bow(7) + 0.3, 1.2, 1);
        rod(iron, 8, 7, -8, bow(7) + 0.3, 19.5, -7.4, bow(19.5) + 0.3, 1, 0.6);
        rod(steel, 6, 1.5, 1.5, 0.3, 9, -5.4, bow(9) + 0.3, 0.45, 0.45);
        gem(Mesh.blend(color, 0xFFFFFFFF, 0.3F), 0.6, -0.2, 1.3, 1.3, 1.3);
        gem(color, 7, -8, bow(7) + 1.3, 1.1, 1.1);
        gem(color, 19.5, -7.4, bow(19.5) + 0.9, 0.8, 0.8);
    }

    /** Lasca de cristal: duas pirâmides unidas por um losango. */
    private static void shard(int color, double bx, double by, double tx, double ty, double width, double z) {
        double dx = tx - bx;
        double dy = ty - by;
        double length = Math.max(0.001, Math.hypot(dx, dy));
        double nx = -dy / length * width / 2;
        double ny = dx / length * width / 2;
        double mx = bx + dx * 0.32;
        double my = by + dy * 0.32;
        double mz = z + bow(mx);
        double front = mz + width * 0.35;
        double back = mz - width * 0.35;
        Mesh.triangle(Mesh.shade(color, 1.25F), tx, ty, z + bow(tx), mx + nx, my + ny, mz, mx, my, front);
        Mesh.triangle(Mesh.shade(color, 0.9F), tx, ty, z + bow(tx), mx - nx, my - ny, mz, mx, my, front);
        Mesh.triangle(Mesh.shade(color, 1.05F), bx, by, z + bow(bx), mx + nx, my + ny, mz, mx, my, front);
        Mesh.triangle(Mesh.shade(color, 0.68F), bx, by, z + bow(bx), mx - nx, my - ny, mz, mx, my, front);
        Mesh.triangle(Mesh.shade(color, 0.8F), tx, ty, z + bow(tx), mx + nx, my + ny, mz, mx, my, back);
        Mesh.triangle(Mesh.shade(color, 0.6F), tx, ty, z + bow(tx), mx - nx, my - ny, mz, mx, my, back);
    }

    private static void crystal(int color) {
        int glass = Mesh.alpha(color, 0.86F);
        int pale = Mesh.alpha(Mesh.blend(color, 0xFFFFFFFF, 0.4F), 0.86F);
        shard(glass, 2, -2, 13, -11.5, 3.4, 0);
        shard(pale, 4, -2.5, 22.5, -8, 4, 0.25);
        shard(glass, 4, -1, 21, 0, 3.6, -0.1);
        shard(pale, 3, 0, 17, 7.5, 3.4, 0.15);
        shard(glass, 2, 1, 11, 12, 3, -0.05);
        shard(pale, 1, 2, 4.5, 10.5, 2.2, 0.2);
        shard(pale, 0.3, 0, 8, -4, 2.6, 0.7);
        shard(glass, 13, -8, 18, -12, 1.8, 0.5);
        shard(pale, 15, 2, 20.5, 6.5, 1.6, 0.4);
    }

    private static void wingReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.WINGS);
        switch (loadout.item(Slot.WINGS)) {
            case 1:
                bird(color, Mesh.shade(color, 0.82F), 0);
                break;
            case 2:
                leather(color, Mesh.shade(color, 0.62F), 0xFFF1E9D6, 11, -8.5, 0.28);
                break;
            case 3:
                energy(color, age);
                break;
            case 4:
                fairy(color);
                break;
            case 5:
                leather(Mesh.shade(color, 0.55F), Mesh.shade(color, 0.36F), Mesh.shade(color, 0.85F), 9, -7.5, 0.42);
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
                bird(Mesh.blend(color, 0xFFE8362C, 0.45F), Mesh.blend(color, 0xFFFFD23C, 0.8F), age + 1);
                break;
        }
    }

    /** Coroa lisa: quatro paredes com o topo em arcos, rentes à cabeça. */
    private static void crown(int color) {
        for (int wall = 0; wall < 4; wall++) {
            float light = wall == 0 ? 1.0F : wall == 2 ? 0.86F : 0.76F;
            double sign = wall < 2 ? -1 : 1;
            boolean along = wall % 2 == 0;
            for (int i = 0; i < 12; i++) {
                double u = -4.6 + i * 9.2 / 12;
                double v = u + 9.2 / 12;
                double top = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(u * Math.PI / 4.6)), 4);
                double next = -9.1 - 2.5 * Math.pow(Math.abs(Math.cos(v * Math.PI / 4.6)), 4);
                int tone = Mesh.shade(color, light * (float) (0.94 + 0.1 * Math.sin(i * 0.8)));
                double d = sign * 4.55;
                if (along) {
                    Mesh.quad(tone, u, top, d, v, next, d, v, -7.7, d, u, -7.7, d);
                    rod(Mesh.blend(color, 0xFFFFFFFF, 0.5F), 4, u, top, d, v, next, d, 0.2, 0.2);
                } else {
                    Mesh.quad(tone, d, top, u, d, next, v, d, -7.7, v, d, -7.7, u);
                    rod(Mesh.blend(color, 0xFFFFFFFF, 0.5F), 4, d, top, u, d, next, v, 0.2, 0.2);
                }
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) {
                    gem(Mesh.blend(color, 0xFFFFFFFF, 0.35F), x * 4.55, -11.9, z * 4.55, 0.6, 0.7);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            rod(Mesh.shade(color, 0.7F), 5, -4.6, -7.8, side * 4.6, 4.6, -7.8, side * 4.6, 0.3, 0.3);
            rod(Mesh.shade(color, 0.7F), 5, side * 4.6, -7.8, -4.6, side * 4.6, -7.8, 4.6, 0.3, 0.3);
            gem(0xFF4C8DF0, side * 2.4, -8.7, -4.7, 0.55, 0.7);
        }
        gem(0xFFE0455A, 0, -9.1, -4.75, 0.8, 1);
    }

    /** Contorno fechado {x, y...} feito de haste, para armações. */
    private static void loop(int color, double[] p, double z, double radius) {
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            rod(color, 5, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z, radius, radius);
        }
    }

    /** Elipse (power 1) ou retângulo arredondado (power menor) em 16 pontos. */
    private static double[] oval(double cx, double cy, double rx, double ry, double power) {
        double[] p = new double[32];
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * (i + 0.5) / 16;
            p[i * 2] = cx + Math.signum(Math.cos(a)) * Math.pow(Math.abs(Math.cos(a)), power) * rx;
            p[i * 2 + 1] = cy + Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), power) * ry;
        }
        return p;
    }

    private static void faceReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.FACE);
        switch (loadout.item(Slot.FACE)) {
            case 1:
            case 2: {
                boolean dark = loadout.item(Slot.FACE) == 2;
                for (int side = -1; side <= 1; side += 2) {
                    double[] lens = oval(side * 2.1, -4.1, 1.65, 1.25, dark ? 0.65 : 1);
                    shape(dark ? 0xF0121319 : 0x48A9D8FF, lens, -4.42);
                    loop(color, lens, -4.5, 0.22);
                    stroke(0x70FFFFFF, side * 2.1 - 1, -4.2, side * 2.1 - 0.2, -4.9, 0.3, 0.2, -4.52);
                    rod(color, 5, side * 3.7, -4.5, -4.5, side * 4.35, -4.7, -4.1, 0.2, 0.2);
                    rod(color, 5, side * 4.35, -4.7, -4.1, side * 4.35, -4.5, 0, 0.2, 0.2);
                    rod(color, 5, side * 4.35, -4.5, 0, side * 4.25, -3.4, 0.9, 0.2, 0.14);
                }
                rod(color, 5, -0.55, -4.4, -4.55, 0, -4.9, -4.65, 0.18, 0.18);
                rod(color, 5, 0, -4.9, -4.65, 0.55, -4.4, -4.55, 0.18, 0.18);
                break;
            }
            case 3: {
                double scan = Math.sin(age * 0.15F) * 3.6;
                for (int i = 0; i < 12; i++) {
                    double x = -4.5 + i * 0.75;
                    double next = x + 0.75;
                    double z = -5.1 + x * x * 0.03;
                    double nz = -5.1 + next * next * 0.03;
                    double shine = Math.max(0, 1 - Math.abs(x + 0.4 - scan) / 1.4);
                    int tone = Mesh.blend(Mesh.alpha(color, 0.7F), 0xFFFFFFFF, (float) shine);
                    Mesh.quad(Mesh.shade(tone, 1.15F), x, -5.4, z + 0.25, next, -5.4, nz + 0.25, next, -4.3, nz, x, -4.3, z);
                    Mesh.quad(Mesh.shade(tone, 0.85F), x, -4.3, z, next, -4.3, nz, next, -3.1, nz + 0.25, x, -3.1, z + 0.25);
                    rod(Mesh.shade(color, 0.55F), 4, x, -5.4, z + 0.25, next, -5.4, nz + 0.25, 0.22, 0.22);
                    rod(Mesh.shade(color, 0.55F), 4, x, -3.1, z + 0.25, next, -3.1, nz + 0.25, 0.18, 0.18);
                }
                for (int side = -1; side <= 1; side += 2) {
                    rod(Mesh.shade(color, 0.45F), 6, side * 4.5, -4.3, -4.3, side * 4.4, -4.3, -0.4, 0.4, 0.3);
                    gem(Mesh.blend(color, 0xFFFFFFFF, 0.4F), side * 4.75, -4.3, -4.1, 0.5, 0.5);
                }
                break;
            }
            case 4: {
                for (int i = 0; i < 10; i++) {
                    double x = -4.25 + i * 0.85;
                    double next = x + 0.85;
                    double z = -5.15 + x * x * 0.045;
                    double nz = -5.15 + next * next * 0.045;
                    for (int fold = 0; fold < 3; fold++) {
                        double y = -3.1 + fold * 1.05;
                        double low = y + 1.05;
                        Mesh.quad(Mesh.shade(color, (float) (1.14 - fold * 0.13)), x, y, z + 0.3, next, y, nz + 0.3, next,
                                low, nz, x, low, z);
                    }
                }
                for (int side = -1; side <= 1; side += 2) {
                    rod(Mesh.shade(color, 1.4F), 4, side * 4.2, -2.8, -4.2, side * 4.3, -4, 0.2, 0.14, 0.14);
                    rod(Mesh.shade(color, 1.4F), 4, side * 4.2, -0.2, -4.2, side * 4.3, -3, 0.2, 0.14, 0.14);
                }
                break;
            }
            case 5: {
                double[] glass = oval(2.1, -4.1, 1.5, 1.5, 1);
                shape(0x48A9D8FF, glass, -4.42);
                loop(color, glass, -4.5, 0.28);
                stroke(0x80FFFFFF, 1.1, -4.1, 2, -5.1, 0.35, 0.2, -4.52);
                for (int i = 0; i < 9; i++) {
                    double t = i / 8.0;
                    gem(color, bez(3.5, 3.4, 4.4, t), bez(-3.6, 0.4, -0.4, t), -4.45, 0.22, 0.22);
                }
                break;
            }
            case 6:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 8; i++) {
                        double t = i / 8.0;
                        double u = (i + 1) / 8.0;
                        rod(Mesh.shade(color, (float) (1.1 - t * 0.2)), 7, side * bez(0, 2.6, 3.3, t),
                                bez(-2.35, -1, -3.3, t), -4.4, side * bez(0, 2.6, 3.3, u), bez(-2.35, -1, -3.3, u),
                                -4.4, 0.68 - t * 0.55, 0.68 - u * 0.55);
                    }
                }
                break;
            default:
                break;
        }
    }

    /** Placa de cantos arredondados com espessura. */
    private static void pad(int color, double cx, double cy, double halfW, double halfH, double z0, double z1) {
        prism(color, oval(cx, cy, halfW, halfH, 0.45), z0, z1);
    }

    private static void katana(int color) {
        double c = Math.cos(0.663);
        double s = Math.sin(0.663);
        for (int i = 0; i < 14; i++) {
            double b = -3.6 + i;
            double n = b + 1;
            double bend = i * i * 0.006;
            double next = (i + 1) * (i + 1) * 0.006;
            double half = i == 13 ? 0 : 0.6;
            double ax = -b * s + bend * c;
            double ay = 6 + b * c + bend * s;
            double bx = -n * s + next * c;
            double by = 6 + n * c + next * s;
            Mesh.quad(0xFFF4F6FB, ax - 0.6 * c, ay - 0.6 * s, 2.9, bx - half * c, by - half * s, 2.9, bx, by, 3.2, ax, ay,
                    3.2);
            Mesh.quad(0xFFAEB6C6, ax, ay, 3.2, bx, by, 3.2, bx + half * c, by + half * s, 2.9, ax + 0.6 * c, ay + 0.6 * s,
                    2.9);
        }
        double gx = 3.9 * s;
        double gy = 6 - 3.9 * c;
        prism(0xFFF5C84C, oval(gx, gy, 1.5, 1.5, 1), 3.4, 2.4);
        for (int i = 0; i < 7; i++) {
            double b = -4.2 - i * 0.82;
            double n = b - 0.82;
            rod(i % 2 == 0 ? color : Mesh.shade(color, 0.45F), 8, -b * s, 6 + b * c, 2.9, -n * s, 6 + n * c, 2.9, 0.62,
                    0.62);
        }
        gem(0xFFF5C84C, 10.2 * s, 6 - 10.2 * c, 2.9, 0.8, 0.8);
    }

    private static void shield(int color) {
        double[] outline = new double[]{-4.6, 1.2, -1.5, 0.8, 0, 1.3, 1.5, 0.8, 4.6, 1.2, 4.5, 5.2, 3.2, 8.6, 0, 11.6,
                -3.2, 8.6, -4.5, 5.2};
        int n = outline.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double ax = outline[i * 2];
            double ay = outline[i * 2 + 1];
            double bx = outline[j * 2];
            double by = outline[j * 2 + 1];
            Mesh.triangle(Mesh.shade(color, (float) (0.9 + 0.2 * Math.cos(i * 0.7 + 1))), 0, 5, 3.7, ax, ay, 2.6, bx, by,
                    2.6);
            rod(0xFFC9CFDC, 6, ax, ay, 2.6, bx, by, 2.6, 0.45, 0.45);
            gem(0xFFF2F3F7, ax, ay, 3, 0.35, 0.35);
        }
        shape(0xFF8A92A6, outline, 2.25);
        for (int side = -1; side <= 1; side += 2) {
            rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 2.6, 2.8, 3.3, 0.4, 0.15);
            rod(0xFFF2F3F7, 5, 0, 5, 3.9, side * 1.8, 8.4, 3.2, 0.4, 0.15);
        }
        ball(0xFFF5C84C, 0, 5, 3.7, 0.9);
    }

    private static void bodyReal(Loadout loadout, float swing, float age) {
        int color = loadout.color(Slot.BODY);
        switch (loadout.item(Slot.BODY)) {
            case 1:
                pad(color, 0, 5.6, 3.5, 4.4, 4.5, 2.1);
                pad(Mesh.shade(color, 0.78F), 0, 7.4, 2.7, 2.2, 5.5, 4.5);
                pad(Mesh.shade(color, 1.12F), 0, 2.9, 3.6, 1.9, 5, 4.4);
                rod(0xFF2B2E3A, 5, -2.2, 6.2, 5.6, 2.2, 6.2, 5.6, 0.14, 0.14);
                gem(0xFFD9DCE4, 0, 4.5, 5.2, 0.6, 0.6);
                rod(Mesh.shade(color, 0.55F), 6, -1.2, 1.2, 4.4, 1.2, 1.2, 4.4, 0.35, 0.35);
                for (int side = -1; side <= 1; side += 2) {
                    pad(Mesh.shade(color, 0.9F), side * 3.5, 7.2, 0.8, 1.9, 4, 2.4);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, 1.6, 2.6, side * 2.8, -0.4, 1.6, 0.45, 0.45);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, -0.4, 1.6, side * 2.8, -0.4, -1.8, 0.45, 0.45);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.8, -0.4, -1.8, side * 2.9, 3, -2.4, 0.45, 0.4);
                    rod(Mesh.shade(color, 0.55F), 6, side * 2.9, 3, -2.4, side * 3.4, 8, -2.2, 0.4, 0.35);
                }
                break;
            case 2:
                katana(color);
                break;
            case 3:
                shield(color);
                break;
            case 4: {
                double sway = Math.sin(age * 0.09F) * 0.5 + swing * 2;
                for (int i = 0; i < 16; i++) {
                    double a = Math.PI * 2 * i / 16;
                    double b = Math.PI * 2 * (i + 1) / 16;
                    rod(Mesh.shade(color, i % 2 == 0 ? 1.0F : 0.88F), 8, Math.cos(a) * 4.1, 0.5 + Math.sin(a) * 0.35,
                            Math.sin(a) * 2.4, Math.cos(b) * 4.1, 0.5 + Math.sin(b) * 0.35, Math.sin(b) * 2.4, 1.15,
                            1.15);
                }
                for (int i = 0; i < 8; i++) {
                    double x = 0.8 + sway * i * 0.08;
                    double nx = 0.8 + sway * (i + 1) * 0.08;
                    double y = 1 + i * 1.05;
                    double z = -3.3 - Math.sin(i * 0.8 + age * 0.1) * 0.25;
                    double nz = -3.3 - Math.sin((i + 1) * 0.8 + age * 0.1) * 0.25;
                    int stripe = Mesh.shade(color, i == 5 || i == 6 ? 0.6F : 0.96F);
                    Mesh.quad(Mesh.shade(stripe, 1.08F), x, y, z, x + 1.3, y, z - 0.35, nx + 1.3, y + 1.05, nz - 0.35, nx,
                            y + 1.05, nz);
                    Mesh.quad(Mesh.shade(stripe, 0.86F), x + 1.3, y, z - 0.35, x + 2.6, y, z, nx + 2.6, y + 1.05, nz,
                            nx + 1.3, y + 1.05, nz - 0.35);
                }
                for (int i = 0; i < 5; i++) {
                    double x = 1 + sway * 0.64 + i * 0.55;
                    rod(Mesh.shade(color, 0.75F), 4, x, 9.4, -3.3, x + sway * 0.1, 10.8, -3.3, 0.18, 0.1);
                }
                break;
            }
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(0xFFF2F3F7, side * 0.3, 0.2, -2.35, side * 2.9, 0, -2.2, side * 1.3, 2.4, -2.3);
                }
                prism(Mesh.shade(color, 1.1F), new double[]{-1.1, 0.4, 1.1, 0.4, 0.7, 2, -0.7, 2}, -2.8, -2.3);
                for (int i = 0; i < 6; i++) {
                    double y = 2 + i * 1.1;
                    double low = y + 1.1;
                    double half = 0.65 + i * 0.13;
                    double wide = half + 0.13;
                    float light = (float) (1.02 - i * 0.025);
                    Mesh.quad(Mesh.shade(color, light * 1.08F), -half, y, -2.35, 0, y, -2.75, 0, low, -2.75, -wide, low,
                            -2.35);
                    Mesh.quad(Mesh.shade(color, light * 0.8F), 0, y, -2.75, half, y, -2.35, wide, low, -2.35, 0, low, -2.75);
                }
                Mesh.triangle(Mesh.shade(color, 0.95F), -1.43, 8.6, -2.35, 0, 8.6, -2.75, 0, 10.4, -2.4);
                Mesh.triangle(Mesh.shade(color, 0.72F), 0, 8.6, -2.75, 1.43, 8.6, -2.35, 0, 10.4, -2.4);
                rod(0xFFF5C84C, 4, -0.9, 4.2, -2.75, 0.9, 4.2, -2.75, 0.16, 0.16);
                break;
            case 6:
                for (int i = 0; i < 14; i++) {
                    double t = i / 14.0;
                    double u = (i + 1) / 14.0;
                    double ax = Math.sin(age * 0.1 - t * 5) * t * 3;
                    double bx = Math.sin(age * 0.1 - u * 5) * u * 3;
                    int tone = i >= 11 ? Mesh.blend(color, 0xFFFFFFFF, 0.6F) : Mesh.shade(color, i % 2 == 0 ? 1.0F : 0.94F);
                    rod(tone, 8, ax, bez(10.4, 16, 7, t), bez(2, 8, 11, t), bx, bez(10.4, 16, 7, u), bez(2, 8, 11, u),
                            0.7 + 0.75 * Math.sin(Math.PI * (0.1 + t * 0.8)), 0.7 + 0.75 * Math.sin(Math.PI * (0.1 + u * 0.8)));
                }
                gem(Mesh.blend(color, 0xFFFFFFFF, 0.6F), Math.sin(age * 0.1 - 5) * 3, 7, 11, 0.8, 1.6);
                break;
            default:
                break;
        }
    }

    /** Coração arredondado com espessura. */
    private static void heart(int color, double x, double y, double z, double size) {
        double[] p = new double[28];
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14;
            double s = Math.sin(a);
            p[i * 2] = x + s * s * s * size;
            p[i * 2 + 1] = y - (13 * Math.cos(a) - 5 * Math.cos(2 * a) - 2 * Math.cos(3 * a) - Math.cos(4 * a))
                    * size / 16;
        }
        prism(color, p, z - 0.35, z + 0.35);
    }

    /** Estrela de cinco pontas com espessura. */
    private static void star(int color, double x, double y, double z, double size) {
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            double l = a - Math.PI / 5;
            double r = a + Math.PI / 5;
            double tx = x + Math.cos(a) * size;
            double ty = y + Math.sin(a) * size;
            double lx = x + Math.cos(l) * size * 0.42;
            double ly = y + Math.sin(l) * size * 0.42;
            double rx = x + Math.cos(r) * size * 0.42;
            double ry = y + Math.sin(r) * size * 0.42;
            for (int face = -1; face <= 1; face += 2) {
                Mesh.triangle(Mesh.shade(color, 1.1F), x, y, z + face * size * 0.28, lx, ly, z, tx, ty, z);
                Mesh.triangle(Mesh.shade(color, 0.82F), x, y, z + face * size * 0.28, tx, ty, z, rx, ry, z);
            }
        }
    }

    private static void auraReal(Loadout loadout, float age) {
        int color = loadout.color(Slot.AURA);
        switch (loadout.item(Slot.AURA)) {
            case 1:
                for (int i = 0; i < 4; i++) {
                    double angle = age * 0.07 + i * Math.PI / 2;
                    double y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                    ball(Mesh.blend(color, 0xFFFFFFFF, 0.5F), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 0.8);
                    ball(Mesh.alpha(color, 0.3F), Math.cos(angle) * 11, y, Math.sin(angle) * 11, 1.5);
                    for (int tail = 1; tail <= 3; tail++) {
                        double past = angle - tail * 0.16;
                        double py = 8 + Math.sin(age * 0.1 + i * 1.7 - tail * 0.23) * 6;
                        gem(Mesh.alpha(color, (float) (0.6 - tail * 0.14)), Math.cos(past) * 11, py,
                                Math.sin(past) * 11, 0.75 - tail * 0.16, 0.75 - tail * 0.16);
                    }
                }
                break;
            case 2:
                washer(Mesh.blend(color, 0xFFFFFFFF, 0.55F), 22.5, 9.6, 10.4);
                washer(Mesh.alpha(color, 0.45F), 22.55, 8.8, 11.2);
                washer(Mesh.alpha(color, 0.18F), 22.6, 7.6, 12.4);
                tube(Mesh.alpha(color, 0.35F), 20, 0, 22.5, 0, 10, 0, 20.9, 0, 10);
                for (int i = 0; i < 6; i++) {
                    double angle = age * 0.05 + i * Math.PI / 3;
                    double rise = (age * 0.2 + i * 1.7) % 6;
                    gem(Mesh.alpha(color, (float) (1 - rise / 6.5)), Math.cos(angle) * 10, 21.5 - rise,
                            Math.sin(angle) * 10, 0.4, 0.8);
                }
                break;
            case 3:
                for (int i = 0; i < 14; i++) {
                    double fall = (age * 0.35 + i * 5.3) % 34;
                    double angle = i * 2.4 + age * 0.01;
                    double radius = 7 + i % 4 * 2;
                    double x = Math.cos(angle) * radius;
                    double y = -10 + fall;
                    double z = Math.sin(angle) * radius;
                    double turn = age * 0.04 + i;
                    for (int arm = 0; arm < 3; arm++) {
                        double a = turn + Math.PI * arm / 3;
                        double dx = Math.cos(a) * 1.05;
                        double dy = Math.sin(a) * 1.05;
                        rod(Mesh.alpha(color, 0.9F), 3, x - dx, y - dy, z, x + dx, y + dy, z, 0.13, 0.13);
                    }
                    gem(0xFFF7F8FC, x, y, z, 0.3, 0.3);
                }
                break;
            case 4:
                for (int i = 0; i < 6; i++) {
                    double rise = (age * 0.22 + i * 5.7) % 34;
                    double angle = i * 1.05 + age * 0.015;
                    heart(Mesh.alpha(color, (float) (1 - rise / 38)), Math.cos(angle) * 10, 22 - rise,
                            Math.sin(angle) * 10, 1.45);
                }
                break;
            case 5:
                for (int i = 0; i < 20; i++) {
                    double rise = (age * 0.45 + i * 3.1) % 12;
                    double angle = i * 0.3142 + Math.sin(age * 0.05 + i) * 0.2;
                    double radius = 7.5 - rise * 0.2;
                    double size = 1.15 * (1 - rise / 13);
                    int tone = Mesh.blend(0xFFFFE27A, color, (float) (rise / 9));
                    double x = Math.cos(angle) * radius;
                    double z = Math.sin(angle) * radius;
                    gem(Mesh.alpha(tone, (float) (0.75 * (1 - rise / 14))), x, 23 - rise, z, size, size * 3);
                    gem(Mesh.alpha(0xFFFFF3C4, (float) (1 - rise / 12)), x, 23.2 - rise, z, size * 0.45, size * 1.4);
                }
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double angle = i * 2.4 + age * 0.012;
                    double radius = 9 + i % 3 * 2.2;
                    double size = Math.max(0.3, 1.8 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                    star(color, Math.cos(angle) * radius, -9 + i * 3.8 % 31, Math.sin(angle) * radius, size);
                }
                break;
            case 7:
                for (int strand = 0; strand < 2; strand++) {
                    int tone = strand == 0 ? color : Mesh.blend(color, 0xFFFFFFFF, 0.5F);
                    for (int i = 0; i < 36; i++) {
                        double a = age * 0.09 + i * 0.25 + strand * Math.PI;
                        double b = a + 0.25;
                        double y = 22 - i * 0.875;
                        double ny = y - 0.875;
                        double wide = 1.5 * (1 - i / 40.0);
                        Mesh.quad(Mesh.alpha(tone, (float) (0.9 - i * 0.019)), Math.cos(a) * 9.5, y, Math.sin(a) * 9.5,
                                Math.cos(b) * 9.5, ny, Math.sin(b) * 9.5, Math.cos(b) * 9.5, ny - wide,
                                Math.sin(b) * 9.5, Math.cos(a) * 9.5, y - wide, Math.sin(a) * 9.5);
                    }
                }
                break;
            case 8:
                for (int i = 0; i < 10; i++) {
                    double rise = (age * 0.18 + i * 3.7) % 32;
                    double angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                    double size = 0.75 + i % 3 * 0.4;
                    double x = Math.cos(angle) * 10;
                    double y = 22 - rise;
                    double z = Math.sin(angle) * 10;
                    for (int ring = 0; ring < 4; ring++) {
                        double a = -Math.PI / 2 + Math.PI * ring / 4;
                        double b = a + Math.PI / 4;
                        tube(Mesh.alpha(color, 0.3F), 8, x, y + Math.sin(a) * size, z, Math.cos(a) * size, x,
                                y + Math.sin(b) * size, z, Math.cos(b) * size);
                    }
                    gem(0xC0FFFFFF, x - size * 0.45, y - size * 0.45, z - size * 0.6, size * 0.22, size * 0.22);
                }
                break;
            default:
                break;
        }
    }

    /** Acessórios em blocos, do estilo Pixel. */
    private static void headBlocks(Loadout loadout, float age) {
        int color = loadout.color(Slot.HEAD);
        switch (loadout.item(Slot.HEAD)) {
            case 1:
                Mesh.ring(color, -12 + Math.sin(age * 0.1F) * 0.4, 4, 1, 28, 0);
                break;
            case 2: {
                // Aro rente à cabeça e pontas em degraus de blocos.
                Mesh.box(color, -4.6, -9.2, -4.6, 9.2, 1.6, 0.7);
                Mesh.box(color, -4.6, -9.2, 3.9, 9.2, 1.6, 0.7);
                Mesh.box(color, -4.6, -9.2, -3.9, 0.7, 1.6, 7.8);
                Mesh.box(color, 3.9, -9.2, -3.9, 0.7, 1.6, 7.8);
                int shine = Mesh.blend(color, 0xFFFFFFFF, 0.35F);
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x != 0 || z != 0) {
                            boolean corner = x != 0 && z != 0;
                            double px = x * 3.95;
                            double pz = z * 3.95;
                            Mesh.box(color, px - 0.65, -10.4, pz - 0.65, 1.3, 1.2, 1.3);
                            if (corner) {
                                Mesh.box(shine, px - 0.4, -11.6, pz - 0.4, 0.8, 1.2, 0.8);
                            }
                        }
                    }
                }
                Mesh.box(0xFFE0455A, -0.6, -9, -4.8, 1.2, 1.2, 0.3);
                Mesh.box(0xFF4C8DF0, -3, -8.8, -4.75, 0.9, 0.8, 0.25);
                Mesh.box(0xFF4C8DF0, 2.1, -8.8, -4.75, 0.9, 0.8, 0.25);
                break;
            }
            case 3:
                Mesh.box(Mesh.shade(color, 0.8F), -6, -9.2, -6, 12, 0.7, 12);
                Mesh.box(color, -3.6, -16, -3.6, 7.2, 6.8, 7.2);
                Mesh.box(Mesh.shade(color, 0.35F), -3.75, -11, -3.75, 7.5, 1.5, 7.5);
                break;
            case 4:
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 4; i++) {
                        double width = 2 - i * 0.4;
                        Mesh.box(Mesh.shade(color, 1 - i * 0.1F), side * (2.6 + i * 0.7) - width / 2,
                                -9.2 - i * 1.3, -2, width, 1.4, width);
                    }
                }
                break;
            case 5:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(color, side * 1.2, -8.1, -1, side * 4.4, -8.1, -1, side * 3.9, -12, -1);
                    Mesh.triangle(0xFFF2A7B8, side * 2, -8.4, -1.05, side * 3.8, -8.4, -1.05, side * 3.6, -10.8,
                            -1.05);
                }
                break;
            case 6:
                Mesh.box(color, -4.5, -9.8, -4.5, 9, 2.3, 9);
                Mesh.box(Mesh.shade(color, 0.75F), -3.5, -8.1, -7.6, 7, 0.6, 3.2);
                Mesh.box(Mesh.shade(color, 1.3F), -0.8, -10.4, -0.8, 1.6, 0.6, 1.6);
                break;
            case 7:
                Mesh.box(0xFFF4F5F9, -4.6, -9.3, -4.6, 9.2, 1.7, 9.2);
                for (int i = 0; i < 4; i++) {
                    double half = 3.7 - i * 0.8;
                    Mesh.box(Mesh.shade(color, 1 - i * 0.05F), -half + i * 0.9, -10.8 - i * 1.5, -half, half * 2, 1.6,
                            half * 2);
                }
                Mesh.box(0xFFF4F5F9, 2.6, -15.6, -1.3, 2.6, 2.6, 2.6);
                break;
            case 8:
                Mesh.box(Mesh.shade(color, 0.75F), -6.5, -9, -6.5, 13, 0.6, 13);
                for (int i = 0; i < 6; i++) {
                    double half = 3.8 - i * 0.62;
                    Mesh.box(Mesh.shade(color, 1 - i * 0.04F), -half + i * i * 0.1, -10.6 - i * 1.6, -half, half * 2,
                            1.7, half * 2);
                }
                Mesh.box(0xFFF5C84C, -3.9, -10.4, -3.9, 7.8, 1, 7.8);
                break;
            case 9:
                Mesh.box(0xFF23252E, -4.6, -9.4, -0.8, 9.2, 0.9, 1.6);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(0xFF23252E, side * 4.6 - 0.35, -9.2, -0.8, 0.7, 4, 1.6);
                    Mesh.box(color, side * 4.9 - 0.7, -6, -1.9, 1.4, 3.8, 3.8);
                }
                Mesh.box(0xFF23252E, -5.2, -2.6, -4.6, 0.5, 0.5, 3);
                Mesh.box(color, -5.4, -2.9, -5.4, 0.9, 1.1, 1);
                break;
            case 10:
                for (int side = -1; side <= 1; side += 2) {
                    double sway = Math.sin(age * 0.07 + side) * 0.35;
                    Mesh.box(color, side * 2.2 - 0.9, -12.5, -0.6, 1.8, 4.2, 1.2);
                    Mesh.box(color, side * 2.2 - 0.9 + sway, -16, -0.6, 1.8, 3.6, 1.2);
                    Mesh.box(0xFFF2A7B8, side * 2.2 - 0.4, -12, -0.75, 0.8, 3.4, 0.2);
                    Mesh.box(0xFFF2A7B8, side * 2.2 - 0.4 + sway, -15.2, -0.75, 0.8, 2.8, 0.2);
                }
                break;
            case 11:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.triangle(color, 2.4, -8.6, -2.6, 2.4 + side * 3.2, -11, -2.6, 2.4 + side * 3.2, -7.8, -2.6);
                }
                Mesh.box(Mesh.shade(color, 0.7F), 1.7, -9.4, -3.1, 1.4, 1.4, 1);
                break;
            case 12:
                for (int i = 0; i < 12; i++) {
                    double angle = Math.PI * 2 * i / 12;
                    int petal = i % 3 == 0 ? 0xFFF4F5F9 : i % 3 == 1 ? color : Mesh.shade(color, 0.65F);
                    Mesh.box(petal, Math.cos(angle) * 4.5 - 0.8, -8.9, Math.sin(angle) * 4.5 - 0.8, 1.6, 1.4, 1.6);
                }
                Mesh.ring(0xFF3E7C4A, -7.8, 4.4, 0.6, 28, 0);
                break;
            case 13:
                for (int side = -1; side <= 1; side += 2) {
                    double bob = Math.sin(age * 0.18 + side * 1.5) * 0.7;
                    for (int i = 0; i < 4; i++) {
                        Mesh.box(0xFF3A3D49, side * (1.6 + i * 0.35 + bob * i * 0.18) - 0.2, -9 - i, -0.2, 0.4, 1.1,
                                0.4);
                    }
                    Mesh.box(color, side * 3.1 + bob * 0.7 - 0.9, -13.9, -0.9, 1.8, 1.8, 1.8);
                }
                break;
            default:
                break;
        }
    }

    /** Itens presos à frente do rosto, que fica em z = -4. */
    private static void face(Loadout loadout, float age) {
        if (!loadout.pixel(Slot.FACE)) {
            faceReal(loadout, age);
            return;
        }
        int color = loadout.color(Slot.FACE);
        switch (loadout.item(Slot.FACE)) {
            case 1:
            case 2: {
                boolean dark = loadout.item(Slot.FACE) == 2;
                for (int side = -1; side <= 1; side += 2) {
                    double left = side * 2.1 - 1.5;
                    if (dark) {
                        Mesh.box(0xF0121319, left, -4.9, -4.35, 3, 1.9, 0.2);
                        Mesh.box(0x60FFFFFF, left + 0.3, -4.7, -4.4, 0.7, 0.4, 0.05);
                    } else {
                        Mesh.box(0x50A9D8FF, left + 0.3, -4.8, -4.3, 2.4, 1.7, 0.1);
                    }
                    Mesh.box(color, left, -5.2, -4.5, 3, 0.35, 0.35);
                    Mesh.box(color, left, -3.1, -4.5, 3, 0.35, 0.35);
                    Mesh.box(color, left, -5.2, -4.5, 0.35, 2.4, 0.35);
                    Mesh.box(color, left + 2.65, -5.2, -4.5, 0.35, 2.4, 0.35);
                    Mesh.box(color, side * 4.25 - 0.15, -4.7, -4.4, 0.3, 0.35, 4.4);
                }
                Mesh.box(color, -0.6, -4.7, -4.5, 1.2, 0.35, 0.35);
                break;
            }
            case 3: {
                float scan = (float) Math.sin(age * 0.15F);
                Mesh.box(Mesh.alpha(color, 0.65F), -4.5, -5.2, -4.55, 9, 2.1, 0.35);
                Mesh.box(0xE0FFFFFF, scan * 3.6 - 0.35, -5.2, -4.65, 0.7, 2.1, 0.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.5F), side * 4.45 - 0.2, -5.2, -4.4, 0.4, 2.1, 4);
                }
                break;
            }
            case 4:
                Mesh.box(color, -4.3, -3, -4.4, 8.6, 3, 0.35);
                Mesh.box(Mesh.shade(color, 0.75F), -4.3, -1.7, -4.45, 8.6, 0.35, 0.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.8F), side * 4.2 - 0.15, -2.6, -4.2, 0.3, 0.5, 4.4);
                }
                break;
            case 5:
                Mesh.box(color, 0.7, -5.3, -4.5, 3, 0.35, 0.35);
                Mesh.box(color, 0.7, -3.1, -4.5, 3, 0.35, 0.35);
                Mesh.box(color, 0.7, -5.3, -4.5, 0.35, 2.5, 0.35);
                Mesh.box(color, 3.35, -5.3, -4.5, 0.35, 2.5, 0.35);
                Mesh.box(0x50A9D8FF, 1, -5, -4.35, 2.4, 2, 0.1);
                for (int i = 0; i < 5; i++) {
                    Mesh.box(color, 3.5 + i * 0.2, -2.7 + i * 0.75, -4.45, 0.25, 0.5, 0.25);
                }
                break;
            case 6:
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(color, side * 0.9 - 0.9, -2.5, -4.5, 1.8, 0.8, 0.5);
                    Mesh.box(color, side * 2.2 - 0.6, -2.2, -4.45, 1.2, 0.7, 0.45);
                    Mesh.box(color, side * 3 - 0.35, -2.9, -4.4, 0.7, 0.8, 0.4);
                }
                break;
            default:
                break;
        }
    }

    /** Itens do tronco: a frente fica em z = -2 e as costas em z = +2. */
    private static void body(Loadout loadout, float swing, float age) {
        if (!loadout.pixel(Slot.BODY)) {
            bodyReal(loadout, swing, age);
            return;
        }
        int color = loadout.color(Slot.BODY);
        switch (loadout.item(Slot.BODY)) {
            case 1:
                Mesh.box(color, -3.4, 1.4, 2.2, 6.8, 8.4, 2.8);
                Mesh.box(Mesh.shade(color, 0.7F), -2.6, 5.4, 5.05, 5.2, 3.6, 1);
                Mesh.box(Mesh.shade(color, 0.85F), -3.5, 1.3, 2.1, 7, 1.8, 3);
                Mesh.box(0xFFD9DCE4, -0.5, 5.7, 6.1, 1, 0.7, 0.2);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(Mesh.shade(color, 0.55F), side * 2.8 - 0.5, 0, -2.4, 1, 8, 0.35);
                    Mesh.box(Mesh.shade(color, 0.55F), side * 2.8 - 0.5, -0.4, -2.2, 1, 0.5, 4.6);
                }
                break;
            case 2:
                GlStateManager.pushMatrix();
                GlStateManager.translate(0, 6 * 0.0625F, 2.9F * 0.0625F);
                GlStateManager.rotate(38, 0, 0, 1);
                Mesh.box(0xFFD9DEE8, -0.5, -4, -0.2, 1, 13, 0.4);
                Mesh.triangle(0xFFD9DEE8, -0.5, 9, 0, 0.5, 9, 0, 0.5, 10.6, 0);
                Mesh.box(0xFFF5C84C, -1.6, -4.8, -0.5, 3.2, 0.8, 1);
                for (int i = 0; i < 5; i++) {
                    Mesh.box(i % 2 == 0 ? color : Mesh.shade(color, 0.45F), -0.6, -9.8 + i, -0.45, 1.2, 1, 0.9);
                }
                GlStateManager.popMatrix();
                break;
            case 3:
                fanShield(Mesh.shade(0xFFB9BFCC, 0.9F), 4.6, 2.45);
                fanShield(color, 3.8, 2.6);
                Mesh.box(0xFFF2F3F7, -0.5, 3.2, 2.7, 1, 4.6, 0.15);
                Mesh.box(0xFFF2F3F7, -2.2, 4.6, 2.7, 4.4, 1, 0.15);
                break;
            case 4: {
                float sway = (float) Math.sin(age * 0.09F) * 0.5F + swing * 2;
                Mesh.box(color, -4.5, -0.6, -3, 9, 2.2, 1.1);
                Mesh.box(color, -4.5, -0.6, 1.9, 9, 2.2, 1.1);
                for (int side = -1; side <= 1; side += 2) {
                    Mesh.box(color, side * 4.5 - 0.5, -0.6, -2, 1, 2, 4);
                }
                for (int i = 0; i < 5; i++) {
                    int stripe = i % 2 == 0 ? Mesh.shade(color, 0.9F) : Mesh.shade(color, 0.6F);
                    Mesh.box(stripe, 1.2 + sway * i * 0.12, 1.6 + i * 1.5, -3.1 - i * 0.05, 2.4, 1.55, 0.6);
                }
                break;
            }
            case 5:
                Mesh.box(0xFFF2F3F7, -2.4, 0, -2.2, 4.8, 1, 0.15);
                Mesh.box(color, -0.8, 0.5, -2.45, 1.6, 1.3, 0.35);
                Mesh.quad(Mesh.shade(color, 0.9F), -0.55, 1.8, -2.4, 0.55, 1.8, -2.4, 1.3, 7.6, -2.4, -1.3, 7.6, -2.4);
                Mesh.triangle(Mesh.shade(color, 0.9F), -1.3, 7.6, -2.4, 1.3, 7.6, -2.4, 0, 9.4, -2.4);
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double sway = Math.sin(age * 0.1 - i * 0.55) * i * 0.35;
                    double thick = 1.9 - i * 0.1;
                    Mesh.box(i >= 7 ? Mesh.shade(color, 1.35F) : color, sway - thick / 2,
                            10.4 + i * 0.35 - Math.max(0, i - 5) * 1.1, 2 + i * 1.15, thick, thick, 1.3);
                }
                break;
            default:
                break;
        }
    }

    private static void fanShield(int color, double half, double z) {
        Mesh.quad(color, -half, 1.4, z, half, 1.4, z, half, 6.4, z, -half, 6.4, z);
        Mesh.triangle(color, -half, 6.4, z, half, 6.4, z, 0, 6.4 + half * 1.1, z);
    }

    private static void aura(Loadout loadout, float age) {
        if (!loadout.pixel(Slot.AURA)) {
            auraReal(loadout, age);
            return;
        }
        int color = loadout.color(Slot.AURA);
        switch (loadout.item(Slot.AURA)) {
            case 1:
                for (int i = 0; i < 4; i++) {
                    double angle = age * 0.07 + i * Math.PI / 2;
                    double y = 8 + Math.sin(age * 0.1 + i * 1.7) * 6;
                    Mesh.box(color, Math.cos(angle) * 11 - 0.8, y, Math.sin(angle) * 11 - 0.8, 1.6, 1.6, 1.6);
                }
                break;
            case 2:
                Mesh.ring(color, 22.5, 10, 0.9, 40, age * 0.03);
                break;
            case 3:
                for (int i = 0; i < 14; i++) {
                    double fall = (age * 0.35 + i * 5.3) % 34;
                    double angle = i * 2.4 + age * 0.01;
                    double radius = 7 + i % 4 * 2;
                    Mesh.box(Mesh.alpha(color, 0.85F), Math.cos(angle) * radius, -10 + fall,
                            Math.sin(angle) * radius, 0.7, 0.7, 0.7);
                }
                break;
            case 4:
                for (int i = 0; i < 6; i++) {
                    double rise = (age * 0.22 + i * 5.7) % 34;
                    double angle = i * 1.05 + age * 0.015;
                    double x = Math.cos(angle) * 10;
                    double y = 22 - rise;
                    double z = Math.sin(angle) * 10;
                    int tone = Mesh.alpha(color, (float) (1 - rise / 38));
                    Mesh.box(tone, x - 1.2, y, z - 0.4, 1.1, 1.1, 0.8);
                    Mesh.box(tone, x + 0.1, y, z - 0.4, 1.1, 1.1, 0.8);
                    Mesh.box(tone, x - 0.9, y + 0.9, z - 0.4, 1.8, 0.8, 0.8);
                    Mesh.box(tone, x - 0.4, y + 1.7, z - 0.4, 0.8, 0.7, 0.8);
                }
                break;
            case 5:
                for (int i = 0; i < 22; i++) {
                    double rise = (age * 0.45 + i * 3.1) % 12;
                    double angle = i * 0.2856 + Math.sin(age * 0.05 + i) * 0.2;
                    double radius = 7.5 - rise * 0.2;
                    double size = 1.7 * (1 - rise / 13);
                    int tone = Mesh.blend(0xFFFFE27A, color, (float) (rise / 9));
                    Mesh.box(Mesh.alpha(tone, (float) (1 - rise / 14)), Math.cos(angle) * radius - size / 2,
                            23 - rise, Math.sin(angle) * radius - size / 2, size, size, size);
                }
                break;
            case 6:
                for (int i = 0; i < 9; i++) {
                    double angle = i * 2.4 + age * 0.012;
                    double radius = 9 + i % 3 * 2.2;
                    double x = Math.cos(angle) * radius;
                    double y = -9 + i * 3.8 % 31;
                    double z = Math.sin(angle) * radius;
                    double size = Math.max(0.15, 1.5 * Math.abs(Math.sin(age * 0.09 + i * 1.9)));
                    Mesh.box(color, x - size, y - 0.2, z - 0.2, size * 2, 0.4, 0.4);
                    Mesh.box(color, x - 0.2, y - size, z - 0.2, 0.4, size * 2, 0.4);
                    Mesh.box(color, x - 0.2, y - 0.2, z - size, 0.4, 0.4, size * 2);
                }
                break;
            case 7:
                for (int strand = 0; strand < 2; strand++) {
                    for (int i = 0; i < 18; i++) {
                        double angle = age * 0.09 + i * 0.5 + strand * Math.PI;
                        double size = 1.3 - i * 0.05;
                        int tone = strand == 0 ? color : Mesh.shade(color, 0.6F);
                        Mesh.box(tone, Math.cos(angle) * 9.5 - size / 2, 22 - i * 1.75, Math.sin(angle) * 9.5
                                - size / 2, size, size, size);
                    }
                }
                break;
            case 8:
                for (int i = 0; i < 10; i++) {
                    double rise = (age * 0.18 + i * 3.7) % 32;
                    double angle = i * 2.1 + Math.sin(age * 0.04 + i) * 0.5;
                    double size = 1 + i % 3 * 0.6;
                    Mesh.box(Mesh.alpha(color, 0.35F), Math.cos(angle) * 10 - size / 2, 22 - rise,
                            Math.sin(angle) * 10 - size / 2, size, size, size);
                    Mesh.box(0xA0FFFFFF, Math.cos(angle) * 10 - size / 2, 22 - rise, Math.sin(angle) * 10 - size / 2,
                            size * 0.3, size * 0.3, size * 0.3);
                }
                break;
            default:
                break;
        }
    }
}
