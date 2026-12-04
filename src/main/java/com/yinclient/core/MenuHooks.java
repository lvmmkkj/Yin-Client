package com.yinclient.core;

import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.menu.MainMenuScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Tela inicial do client e botões de acesso nos menus do jogo. */
public final class MenuHooks {

    /** Identificadores fora da faixa usada pelo jogo e pelo Forge. */
    private static final int MODS = 79001;

    private final ClientCore core;

    MenuHooks(ClientCore core) {
        this.core = core;
    }

    @SubscribeEvent
    public void onOpen(GuiOpenEvent event) {
        if (event.gui instanceof GuiMainMenu && core.getAppearance().customMainMenu()) {
            event.gui = new MainMenuScreen();
        }
    }

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiIngameMenu) {
            // Um único botão, abaixo do último do jogo; o HUD Editor fica dentro do menu.
            int y = Math.min(event.gui.height / 4 + 128, event.gui.height - 22);
            event.buttonList.add(new GuiButton(MODS, event.gui.width / 2 - 100, y, 200, 20, "Yin Client"));
        } else if (event.gui instanceof GuiMainMenu) {
            event.buttonList.add(new GuiButton(MODS, 4, 4, 80, 20, "Yin Client"));
        }
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (!(event.gui instanceof GuiIngameMenu) && !(event.gui instanceof GuiMainMenu)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (event.button.id == MODS) {
            mc.displayGuiScreen(new ClickGuiScreen(core.getModules(), core.getProfiles(), event.gui));
        }
    }
}
