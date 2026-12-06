package com.yinclient.moderno.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Desenha os cosméticos do client no jogador, junto com o resto do modelo. */
public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || state.id != mc.player.getId() || state.isInvisible) {
            return;
        }
        Recorder pieces = Hooks.dress(state.isCrouching, state.walkAnimationSpeed, yRot, xRot, state.ageInTicks);
        if (pieces != null) {
            float[] p = pieces.positions();
            collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vertices) -> {
                for (int i = 0; i < pieces.quads(); i++) {
                    int argb = pieces.color(i);
                    for (int v = 0; v < 4; v++) {
                        vertices.addVertex(pose, p[i * 12 + v * 3], p[i * 12 + v * 3 + 1], p[i * 12 + v * 3 + 2])
                                .setColor(argb);
                    }
                }
            });
        }
    }
}
