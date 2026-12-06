package com.yinclient.moderno.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;

/** Desenha os cosméticos do client no jogador, junto com o resto do modelo. */
public final class CosmeticLayer extends RenderLayer<PlayerRenderState, PlayerModel> {

    public CosmeticLayer(RenderLayerParent<PlayerRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffers, int light, PlayerRenderState state,
                       float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || state.isInvisible) {
            return;
        }
        Recorder pieces = Hooks.dress(state.isCrouching, state.walkAnimationSpeed, yRot, xRot, state.ageInTicks);
        if (pieces != null) {
            VertexConsumer vertices = buffers.getBuffer(RenderType.debugQuads());
            PoseStack.Pose pose = poseStack.last();
            float[] p = pieces.positions();
            for (int i = 0; i < pieces.quads(); i++) {
                int argb = pieces.color(i);
                for (int v = 0; v < 4; v++) {
                    vertices.addVertex(pose, p[i * 12 + v * 3], p[i * 12 + v * 3 + 1], p[i * 12 + v * 3 + 2])
                            .setColor(argb);
                }
            }
        }
    }
}
