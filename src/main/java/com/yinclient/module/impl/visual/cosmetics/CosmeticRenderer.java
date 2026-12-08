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

    /** Itens presos à frente do rosto, que fica em z = -4. */
    private static void face(Loadout loadout, float age) {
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
