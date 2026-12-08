package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Um personagem desenhado só com o modelo, para prévias em telas, mesmo fora de um mundo. */
public final class PlayerPreview {

    private static final float PIXEL = 0.0625F;

    private static ModelPlayer classic;
    private static ModelPlayer slim;

    private PlayerPreview() {
    }

    /**
     * Desenha o personagem com os pés em (x, bottom), como o jogo desenharia um jogador.
     *
     * @param extras desenhado por último, no mesmo espaço das camadas do jogador; pode ser {@code null}
     */
    public static void draw(ResourceLocation skin, boolean thin, int x, int bottom, int size, float turn,
                            Runnable extras) {
        if (classic == null) {
            classic = new ModelPlayer(0.0F, false);
            slim = new ModelPlayer(0.0F, true);
        }
        ModelPlayer model = thin ? slim : classic;
        pose(model, System.currentTimeMillis() % 3600000 / 50.0F);

        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.pushMatrix();
        // Longe do painel, para as asas atrás do corpo não serem cortadas.
        GlStateManager.translate(x, bottom, 400);
        GlStateManager.scale(-size, size, size);
        GlStateManager.rotate(180, 0, 0, 1);
        RenderHelper.enableStandardItemLighting();
        // As mesmas transformações que o jogo aplica antes de desenhar um jogador.
        GlStateManager.rotate(180 - turn, 0, 1, 0);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(-1, -1, 1);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0, -1.5078125F, 0);
        try {
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableAlpha();
            GlStateManager.enableTexture2D();
            GlStateManager.disableCull();
            Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
            render(model.bipedHead, model.bipedBody, model.bipedRightArm, model.bipedLeftArm,
                    model.bipedRightLeg, model.bipedLeftLeg);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            render(model.bipedHeadwear, model.bipedBodyWear, model.bipedRightArmwear, model.bipedLeftArmwear,
                    model.bipedRightLegwear, model.bipedLeftLegwear);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            if (extras != null) {
                extras.run();
            }
        } finally {
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableColorMaterial();
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.disableDepth();
            GlStateManager.color(1, 1, 1, 1);
        }
    }

    private static void render(ModelRenderer... parts) {
        for (ModelRenderer part : parts) {
            part.render(PIXEL);
        }
    }

    /** Parado, com os braços balançando de leve. */
    private static void pose(ModelPlayer model, float time) {
        float sway = (float) Math.cos(time * 0.09F) * 0.05F + 0.05F;
        model.bipedRightArm.rotateAngleZ = sway;
        model.bipedLeftArm.rotateAngleZ = -sway;
        ModelBase.copyModelAngles(model.bipedRightArm, model.bipedRightArmwear);
        ModelBase.copyModelAngles(model.bipedLeftArm, model.bipedLeftArmwear);
    }

    /** O rosto de uma skin, com a camada do chapéu por cima. */
    public static void face(ResourceLocation skin, int x, int y, int size) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
        net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(x, y, 8, 8, 8, 8, size, size, 64, 64);
        GlStateManager.enableBlend();
        net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(x, y, 40, 8, 8, 8, size, size, 64, 64);
        GlStateManager.disableBlend();
    }
}
