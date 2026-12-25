package com.yinclient.mixin;

import com.yinclient.module.impl.pvp.ItemPhysics;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No lugar do flutuar e girar: o item deitado, virado para o lado que caiu. */
@Mixin(RenderEntityItem.class)
public class MixinRenderEntityItem {

    /** A neve fina não segura o item: sem isto ele ficaria deitado por baixo dela. */
    @Unique
    private static float yinclient$snow(EntityItem item) {
        IBlockState state = item.worldObj.getBlockState(new BlockPos(item));
        return state.getBlock() == Blocks.snow_layer ? state.getValue(BlockSnow.LAYERS) * 0.125F : 0;
    }

    @Inject(method = "func_177077_a", at = @At("HEAD"), cancellable = true)
    private void yinclient$lay(EntityItem item, double x, double y, double z, float partialTicks, IBakedModel model,
                               CallbackInfoReturnable<Integer> cir) {
        if (!ItemPhysics.active() || item.getEntityItem().getItem() == null) {
            return;
        }
        boolean block = model.isGui3d();
        GlStateManager.translate((float) x, (float) y + (block ? 0.1F : 0.02F) + yinclient$snow(item), (float) z);
        GlStateManager.rotate(item.hoverStart * 57.29578F, 0, 1, 0);
        if (!block) {
            GlStateManager.rotate(90, 1, 0, 0);
        }
        GlStateManager.color(1, 1, 1, 1);
        int size = item.getEntityItem().stackSize;
        cir.setReturnValue(size > 48 ? 5 : size > 32 ? 4 : size > 16 ? 3 : size > 1 ? 2 : 1);
    }
}
