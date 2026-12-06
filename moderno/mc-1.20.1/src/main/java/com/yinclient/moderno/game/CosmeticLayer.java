package com.yinclient.moderno.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Desenha os cosméticos do client no jogador, junto com o resto do modelo. */
public final class CosmeticLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public CosmeticLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw,
                       float headPitch) {
        if (player != Minecraft.getInstance().player || player.isInvisible()) {
            return;
        }
        Recorder pieces = Hooks.dress(player.isCrouching(), limbSwingAmount, headYaw, headPitch, age);
        if (pieces != null) {
            VertexConsumer vertices = buffers.getBuffer(RenderType.debugQuads());
            org.joml.Matrix4f matrix = poseStack.last().pose();
            float[] p = pieces.positions();
            for (int i = 0; i < pieces.quads(); i++) {
                int argb = pieces.color(i);
                for (int v = 0; v < 4; v++) {
                    vertices.vertex(matrix, p[i * 12 + v * 3], p[i * 12 + v * 3 + 1], p[i * 12 + v * 3 + 2])
                            .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();
                }
            }
        }
    }
}
