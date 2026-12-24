package com.yinclient.moderno.mixin;

import com.yinclient.staff.client.ChatWindows;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O chat do servidor no lugar para onde foi arrastado; o desenho e os cliques passam por aqui. */
@Mixin(ChatComponent.class)
public class ChatShiftMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V", at = @At("HEAD"))
    private void yin$move(ChatComponent.ChatGraphicsAccess access, int height, int ticks, ChatComponent.DisplayMode shown,
                          CallbackInfo info) {
        int x = ChatWindows.shiftX();
        int y = ChatWindows.shiftY();
        access.updatePose(pose -> pose.translate(x, y));
    }
}
