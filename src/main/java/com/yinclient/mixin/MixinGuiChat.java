package com.yinclient.mixin;

import com.yinclient.staff.client.StaffCommands;
import net.minecraft.client.gui.GuiChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A tecla Tab manda o texto digitado ao servidor; não com um comando de equipe. */
@Mixin(GuiChat.class)
public class MixinGuiChat {

    @Inject(method = "sendAutocompleteRequest", at = @At("HEAD"), cancellable = true, require = 1)
    private void yinclient$keepPrivate(String leftOfCursor, String full, CallbackInfo ci) {
        if (StaffCommands.isPrivate(leftOfCursor) || StaffCommands.isPrivate(full)) {
            ci.cancel();
        }
    }
}
