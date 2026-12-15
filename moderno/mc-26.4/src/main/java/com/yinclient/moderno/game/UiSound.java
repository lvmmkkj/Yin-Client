package com.yinclient.moderno.game;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** O som de clique dos botões; a forma de criá-lo mudou na 26.4. */
final class UiSound {

    private UiSound() {
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    /** Aviso curto, como o de ser mencionado no chat. */
    static void ping(float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                net.minecraft.core.Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), 1.4F, volume));
    }
}
