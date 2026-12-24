package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.staff.client.ChatWindows;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O chat do servidor no lugar para onde foi arrastado, no desenho e nos cliques. */
@Mixin(ChatComponent.class)
public class ChatShiftMixin {

    @Unique
    private GameCanvas yin$moved;

    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private GuiGraphics yin$move(GuiGraphics graphics) {
        yin$moved = new GameCanvas(graphics, Minecraft.getInstance().font);
        yin$moved.push(ChatWindows.shiftX(), ChatWindows.shiftY(), 1);
        return graphics;
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void yin$back(CallbackInfo info) {
        if (yin$moved != null) {
            yin$moved.pop();
            yin$moved = null;
        }
    }

    @ModifyVariable(method = "screenToChatX", at = @At("HEAD"), argsOnly = true)
    private double yin$clickX(double x) {
        return x - ChatWindows.shiftX();
    }

    @ModifyVariable(method = "screenToChatY", at = @At("HEAD"), argsOnly = true)
    private double yin$clickY(double y) {
        return y - ChatWindows.shiftY();
    }
}
