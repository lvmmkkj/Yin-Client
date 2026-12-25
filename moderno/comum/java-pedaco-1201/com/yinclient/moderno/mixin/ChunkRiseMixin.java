package com.yinclient.moderno.mixin;

import com.yinclient.moderno.module.ChunkAnimator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Chunk Animator: só o desenho do pedaço começa mais baixo. */
@Mixin(LevelRenderer.class)
public class ChunkRiseMixin {

    @Redirect(method = "renderChunkLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/ChunkRenderDispatcher$RenderChunk;getOrigin()Lnet/minecraft/core/BlockPos;"))
    private BlockPos yin$rise(ChunkRenderDispatcher.RenderChunk section) {
        BlockPos origin = section.getOrigin();
        int below = ChunkAnimator.offset(origin.asLong(), Minecraft.getInstance().level);
        return below == 0 ? origin : origin.below(below);
    }
}
