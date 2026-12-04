package com.yinclient.mixin;

import com.yinclient.core.ClientCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntityRendererDispatcher.class)
public class MixinTileEntityRendererDispatcher {

    @Inject(method = "renderTileEntity", at = @At("HEAD"), cancellable = true)
    private void yinclient$cull(TileEntity tile, float partialTicks, int destroyStage, CallbackInfo ci) {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer != null && !ClientCore.getInstance().getModules()
                .rendersTileEntity(tile, tile.getDistanceSq(viewer.posX, viewer.posY, viewer.posZ))) {
            ci.cancel();
        }
    }
}
