package com.yinclient.moderno.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yinclient.moderno.core.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Old Animations: a mão que usa um item balança ao bater num bloco. Só o desenho; nada vai ao servidor. */
@Mixin(ItemInHandRenderer.class)
public abstract class OldSwingMixin {

    @Shadow
    private void applyItemArmAttackTransform(PoseStack pose, HumanoidArm arm, float swing) {
    }

    @Inject(method = "applyItemArmTransform", at = @At("TAIL"))
    private void yin$swing(PoseStack pose, HumanoidArm arm, float equip, CallbackInfo callback) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!Hooks.enabled("Old Animations") || player == null || !player.isUsingItem() || !mc.options.keyAttack.isDown()
                || mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK) {
            return;
        }
        HumanoidArm used = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? player.getMainArm()
                : player.getMainArm().getOpposite();
        if (arm == used) {
            // Um balanço a cada 300 ms, o tempo do golpe no jogo.
            applyItemArmAttackTransform(pose, arm, System.nanoTime() / 1_000_000 % 300 / 300.0F);
        }
    }
}
