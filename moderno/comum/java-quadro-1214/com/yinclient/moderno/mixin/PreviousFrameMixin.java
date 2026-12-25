package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.blaze3d.resource.ResourceDescriptor;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A 1.21.4 não guarda alvos de um quadro para o outro, e o Motion Blur precisa do anterior. */
@Mixin(PostChain.class)
public class PreviousFrameMixin {

    @Unique
    private static RenderTarget yin$previous;

    @Redirect(method = "addToFrame", at = @At(value = "INVOKE", target =
            "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;createInternal(Ljava/lang/String;"
            + "Lcom/mojang/blaze3d/resource/ResourceDescriptor;)Lcom/mojang/blaze3d/resource/ResourceHandle;"))
    private <T> ResourceHandle<T> yin$keep(FrameGraphBuilder builder, String name, ResourceDescriptor<T> descriptor) {
        if (!name.endsWith("yinclient_previous") || !(descriptor instanceof RenderTargetDescriptor size)) {
            return builder.createInternal(name, descriptor);
        }
        if (yin$previous == null || yin$previous.width != size.width() || yin$previous.height != size.height()) {
            if (yin$previous != null) {
                yin$previous.destroyBuffers();
            }
            yin$previous = new TextureTarget(size.width(), size.height(), size.useDepth());
        }
        @SuppressWarnings("unchecked")
        T kept = (T) yin$previous;
        return builder.importExternal(name, kept);
    }
}
