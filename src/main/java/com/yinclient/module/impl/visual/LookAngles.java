package com.yinclient.module.impl.visual;

import net.minecraft.entity.Entity;

/** Direção do olhar, com os valores anteriores usados na interpolação. */
final class LookAngles {

    float yaw;
    float pitch;
    private float previousYaw;
    private float previousPitch;

    void read(Entity entity) {
        yaw = entity.rotationYaw;
        pitch = entity.rotationPitch;
        previousYaw = entity.prevRotationYaw;
        previousPitch = entity.prevRotationPitch;
    }

    void write(Entity entity) {
        entity.rotationYaw = yaw;
        entity.rotationPitch = pitch;
        entity.prevRotationYaw = previousYaw;
        entity.prevRotationPitch = previousPitch;
    }

    /** Sem interpolação: a câmera usa exatamente os ângulos atuais. */
    void settle() {
        previousYaw = yaw;
        previousPitch = pitch;
    }

    static float clamp(float pitch) {
        return Math.max(-90.0F, Math.min(90.0F, pitch));
    }
}
