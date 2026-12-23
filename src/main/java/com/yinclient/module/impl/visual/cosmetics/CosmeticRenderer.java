package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import static com.yinclient.module.impl.visual.cosmetics.AuraModels.*;
import static com.yinclient.module.impl.visual.cosmetics.BodyModels.*;
import static com.yinclient.module.impl.visual.cosmetics.HeadModels.*;
import static com.yinclient.module.impl.visual.cosmetics.WingModels.*;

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
// Um pouco à frente da camada de cabelo da skin, que cobriria o item.
                GlStateManager.translate(0, -loadout.faceLift * 0.0625F, -0.015625F);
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
        // Com item nas costas, a capa sai dos ombros por cima dele e cai por trás.
        float over = loadout.backDepth() - 2.0F;
        if (over > 0) {
            Mesh.quad(Mesh.shade(loadout.color(Slot.CAPE), 0.85F), -5, 0, 0, 5, 0, 0, 5, 0, over, -5, 0, over);
            GlStateManager.translate(0, 0, over * 0.0625F);
        }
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
}
