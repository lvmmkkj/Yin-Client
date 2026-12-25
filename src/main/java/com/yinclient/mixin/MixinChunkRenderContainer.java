package com.yinclient.mixin;

import com.yinclient.module.impl.performance.ChunkAnimator;
import net.minecraft.client.renderer.GlStateManager;
import com.yinclient.render.RenderBudget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ChunkRenderContainer;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deixa de desenhar os pedaços além do raio do ajuste automático. */
@Mixin(ChunkRenderContainer.class)
public class MixinChunkRenderContainer {

    @Inject(method = "addRenderChunk", at = @At("HEAD"), cancellable = true)
    private void yinclient$limit(RenderChunk chunk, EnumWorldBlockLayer layer, CallbackInfo ci) {
        if (RenderBudget.radius <= 0) {
            return;
        }
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        BlockPos pos = chunk.getPosition();
        if (viewer != null && !RenderBudget.draws(pos.getX() + 8, pos.getZ() + 8, viewer.posX, viewer.posZ)) {
            ci.cancel();
        }
    }

    @Inject(method = "preRenderChunk", at = @At("TAIL"))
    private void yinclient$rise(RenderChunk chunk, CallbackInfo ci) {
        float offset = ChunkAnimator.offset(chunk.getPosition().toLong());
        if (offset > 0) {
            GlStateManager.translate(0.0F, -offset, 0.0F);
        }
    }
}
