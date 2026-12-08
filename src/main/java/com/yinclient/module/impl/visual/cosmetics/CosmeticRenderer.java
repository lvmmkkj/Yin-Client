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

    private static void wing(Loadout loadout, float age) {
        int color = loadout.color(Slot.WINGS);
        int style = loadout.item(Slot.WINGS);
        if (style == 1) {
            // Penas em três camadas, cada vez menores e mais claras.
            for (int layer = 0; layer < 3; layer++) {
                for (int i = 0; i < 7; i++) {
                    double x = i * (2.6 - layer * 0.5);
                    double y = -i * (0.9 - layer * 0.2) + layer * 0.6;
                    double length = (6 + i * 1.5) * (1 - layer * 0.28);
                    Mesh.quad(Mesh.shade(color, 0.72F + layer * 0.14F + (i % 2) * 0.05F), x, y, layer * 0.12,
                            x + 2.8, y - 0.8, layer * 0.12, x + 4.2, y + length, layer * 0.12, x + 2.2,
                            y + length + 1.5, layer * 0.12);
                }
            }
        } else if (style == 2) {
            double[][] tips = {{19, -8}, {22, 1}, {17, 9}, {9, 13}, {1, 9}};
            for (int i = 0; i + 1 < tips.length; i++) {
                Mesh.triangle(Mesh.alpha(Mesh.shade(color, 0.55F + 0.08F * (i % 2)), 0.92F), 6, -3, 0,
                        tips[i][0], tips[i][1], 0, tips[i + 1][0], tips[i + 1][1], 0);
            }
            Mesh.triangle(Mesh.alpha(Mesh.shade(color, 0.5F), 0.92F), 0, 0, 0, 6, -3, 0, 1, 9, 0);
            bone(color, 0, 0, 6, -3);
            for (int i = 0; i < 4; i++) {
                bone(color, 6, -3, tips[i][0], tips[i][1]);
            }
        } else if (style == 3) {
            for (int i = 0; i < 6; i++) {
                float pulse = 0.55F + 0.45F * (float) Math.sin(age * 0.2F - i);
                double angle = -0.75 + i * 0.35;
                double endX = Math.cos(angle) * (21 - i);
                double endY = Math.sin(angle) * (21 - i);
                Mesh.triangle(Mesh.alpha(color, 0.35F + 0.5F * pulse), 0, 0, 0, endX, endY, 0,
                        endX * 0.9, endY * 0.9 + 2.4, 0);
            }
        } else if (style == 4) {
            // Fada: duas lâminas translúcidas em cada lado.
            fan(Mesh.alpha(color, 0.45F), 0.1, 0, 0, new double[][]{{4, -8}, {11, -13}, {18, -12}, {19, -7},
                    {12, -2}, {0, 0}});
            fan(Mesh.alpha(Mesh.shade(color, 0.85F), 0.45F), 0, 0, 1, new double[][]{{9, 3}, {13, 8}, {11, 13},
                    {6, 11}, {0, 1}});
            bone(Mesh.shade(color, 1.2F), 0, 0, 17, -11);
            bone(Mesh.shade(color, 1.2F), 0, 1, 11, 11);
        } else if (style == 5) {
            fan(Mesh.shade(color, 0.4F), 0, 0, 0, new double[][]{{7, -9}, {20, -11}, {18, -2}, {15, -4}, {13, 3},
                    {10, 0}, {8, 6}, {5, 2}, {1, 6}});
            bone(Mesh.shade(color, 0.75F), 0, 0, 7, -9);
            bone(Mesh.shade(color, 0.75F), 7, -9, 20, -11);
            bone(Mesh.shade(color, 0.75F), 7, -9, 13, 3);
            bone(Mesh.shade(color, 0.75F), 7, -9, 8, 6);
        } else if (style == 6) {
            fan(color, 0, 0, 0, new double[][]{{3, -9}, {10, -14}, {18, -13}, {20, -6}, {15, -1}, {0, 1}});
            fan(Mesh.shade(color, 0.7F), 0, 1, 0, new double[][]{{13, 2}, {15, 8}, {11, 13}, {5, 11}, {0, 3}});
            dot(0xFF15161E, 13, -8, 3.2);
            dot(0xFFF4F5F9, 13, -8, 1.4);
            dot(0xFF15161E, 9, 6, 2.2);
            dot(0xFFF4F5F9, 9, 6, 0.9);
        } else if (style == 7) {
            // Lâminas metálicas em leque, com um núcleo luminoso.
            for (int i = 0; i < 5; i++) {
                double angle = -0.8 + i * 0.36 + Math.sin(age * 0.06) * 0.05;
                double reach = 21 - i * 2;
                double dx = Math.cos(angle);
                double dy = Math.sin(angle);
                Mesh.triangle(Mesh.shade(0xFFB9BFCC, 1 - i * 0.09F), dx * 3 - dy, dy * 3 + dx, 0.05 * i,
                        dx * reach, dy * reach, 0.05 * i, dx * 4 + dy * 1.6, dy * 4 - dx * 1.6, 0.05 * i);
                bone(color, dx * 5, dy * 5, dx * reach * 0.8, dy * reach * 0.8);
            }
            dot(color, 1.5, 0, 1.8);
        } else if (style == 8) {
            for (int i = 0; i < 6; i++) {
                double angle = -1.0 + i * 0.38;
                double bob = Math.sin(age * 0.1 + i) * 0.8;
                double from = 5 + i % 2 * 2;
                double to = 19 - i % 3 * 3;
                double dx = Math.cos(angle);
                double dy = Math.sin(angle);
                double middle = (from + to) / 2;
                int tone = Mesh.alpha(Mesh.shade(color, 0.8F + 0.1F * (i % 3)), 0.8F);
                Mesh.quad(tone, dx * from, dy * from + bob, 0, dx * middle - dy * 1.6, dy * middle + dx * 1.6 + bob,
                        0, dx * to, dy * to + bob, 0, dx * middle + dy * 1.6, dy * middle - dx * 1.6 + bob, 0);
            }
        } else {
            // Fênix: penas de fogo que oscilam do vermelho ao amarelo.
            for (int i = 0; i < 9; i++) {
                double x = i * 2.1;
                double y = -i * 1.1;
                double length = 8 + i * 1.2 + Math.sin(age * 0.25 + i) * 1.6;
                int root = Mesh.blend(color, 0xFFE8482C, i / 9.0F);
                Mesh.quad(root, x, y, 0.02 * i, x + 2.4, y - 1, 0.02 * i, x + 3, y + length * 0.55, 0.02 * i,
                        x + 1, y + length * 0.6, 0.02 * i);
                Mesh.triangle(Mesh.alpha(0xFFFFC93C, 0.85F), x + 1, y + length * 0.55, 0.02 * i, x + 3,
                        y + length * 0.5, 0.02 * i, x + 3.4, y + length, 0.02 * i);
            }
        }
    }

    /** Leque de triângulos a partir da raiz. */
    private static void fan(int color, double rootX, double rootY, int layer, double[][] points) {
        double z = layer * 0.1;
        for (int i = 0; i + 1 < points.length; i++) {
            Mesh.triangle(Mesh.shade(color, 1 - 0.05F * (i % 2)), rootX, rootY, z, points[i][0], points[i][1], z,
                    points[i + 1][0], points[i + 1][1], z);
        }
    }

    /** Disco pequeno desenhado à frente das asas. */
    private static void dot(int color, double x, double y, double radius) {
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            double b = Math.PI * 2 * (i + 1) / 10;
            Mesh.triangle(color, x, y, 0.3 + radius * 0.02, x + Math.cos(a) * radius, y + Math.sin(a) * radius,
                    0.3 + radius * 0.02, x + Math.cos(b) * radius, y + Math.sin(b) * radius, 0.3 + radius * 0.02);
        }
    }

    private static void bone(int color, double fromX, double fromY, double toX, double toY) {
        double length = Math.max(0.001, Math.hypot(toX - fromX, toY - fromY));
        double offsetX = -(toY - fromY) / length * 0.5;
        double offsetY = (toX - fromX) / length * 0.5;
        Mesh.quad(Mesh.shade(color, 0.95F), fromX + offsetX, fromY + offsetY, 0.15, toX, toY, 0.15, toX, toY, 0.15,
                fromX - offsetX, fromY - offsetY, 0.15);
    }

    private static void head(Loadout loadout, float age) {
        int color = loadout.color(Slot.HEAD);
        switch (loadout.item(Slot.HEAD)) {
            case 1:
                Mesh.ring(color, -12 + Math.sin(age * 0.1F) * 0.4, 4, 1, 28, 0);
                break;
            case 2:
                Mesh.box(color, -4.4, -9.4, -4.4, 8.8, 1.6, 0.6);
                Mesh.box(color, -4.4, -9.4, 3.8, 8.8, 1.6, 0.6);
                Mesh.box(color, -4.4, -9.4, -3.8, 0.6, 1.6, 7.6);
                Mesh.box(color, 3.8, -9.4, -3.8, 0.6, 1.6, 7.6);
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (x != 0 || z != 0) {
                            double px = x * 3.9;
                            double pz = z * 3.9;
                            Mesh.box(color, px - 0.5, -11.8, pz - 0.5, 1, 2.4, 1);
                        }
                    }
                }
                break;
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
