package com.yinclient.moderno.core;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;

/** A posição do item deitado, igual em todas as versões. */
public final class ItemLay {

    private ItemLay() {
    }

    /** @param turn para que lado caiu; {@code block} verdadeiro para um item com volume, que fica em pé. */
    public static void apply(PoseStack pose, float turn, boolean block) {
        pose.translate(0.0F, block ? -0.04F : 0.02F, 0.0F);
        pose.mulPose(new Matrix4f().rotateY(turn));
        if (!block) {
            pose.mulPose(new Matrix4f().rotateX((float) (Math.PI / 2)));
        }
    }
}
