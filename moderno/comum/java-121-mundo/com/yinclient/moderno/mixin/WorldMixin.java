package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.game.LinePainter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
public class WorldMixin {

    /** Nestas versões o giro da câmera já está nas matrizes, e as posições são relativas a ela. */
    @Inject(method = "render", at = @At("HEAD"))
    private void yin$world(CallbackInfo info) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        LinePainter painter = new LinePainter(new PoseStack(), mc.renderBuffers().bufferSource(),
                camera.x, camera.y, camera.z);
        Hooks.world(painter);
        painter.flush();
    }
}
