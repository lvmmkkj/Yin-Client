package com.yinclient.core;

import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.menu.MainMenuScreen;
import com.yinclient.ui.menu.PauseButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;

/** Tela inicial do client e botões de acesso nos menus do jogo. */
public final class MenuHooks {

    /** Identificadores fora da faixa usada pelo jogo e pelo Forge. */
    private static final int MODS = 79001;
    /** Identificador de "Voltar ao jogo" no menu de pausa. */
    private static final int RESUME = 4;
    private static final int PAUSE_GAP = 4;
    private static final int PAUSE_LIFT = 8;

    private final ClientCore core;

    MenuHooks(ClientCore core) {
        this.core = core;
    }

    /** Só a tecla do chat: o "/" e a aba Servidor continuam abrindo o chat normal. */
    private void redirectChatKey(GuiOpenEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.gui == null || event.gui.getClass() != net.minecraft.client.gui.GuiChat.class
                || mc.currentScreen != null || !org.lwjgl.input.Keyboard.getEventKeyState()
                || org.lwjgl.input.Keyboard.getEventKey() != mc.gameSettings.keyBindChat.getKeyCode()
                || !core.getChatModule().isEnabled() || !core.getChatModule().chatKeyOpensLastTab()) {
            return;
        }
        String tab = com.yinclient.ui.staff.YinChatScreen.lastTab();
        if (!"servidor".equals(tab)) {
            event.gui = new com.yinclient.ui.staff.YinChatScreen(tab, "");
        }
    }

    @SubscribeEvent
    public void onOpen(GuiOpenEvent event) {
        redirectChatKey(event);
        if (event.gui instanceof GuiMainMenu && core.getAppearance().customMainMenu()) {
            event.gui = new MainMenuScreen();
        }
    }

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (event.gui instanceof GuiIngameMenu) {
            addToPause(event.gui, event.buttonList);
        } else if (event.gui instanceof GuiMainMenu) {
            event.buttonList.add(new GuiButton(MODS, 4, 4, 80, 20, "Yin Client"));
        }
    }

    /**
     * Um único botão em destaque, logo abaixo de "Voltar ao jogo": os demais descem para
     * abrir espaço. O HUD Editor fica dentro do menu.
     */
    private static void addToPause(GuiScreen screen, List<GuiButton> buttons) {
        GuiButton resume = null;
        for (GuiButton button : buttons) {
            if (button.id == RESUME) {
                resume = button;
            }
        }
        if (resume == null) {
            // Outro mod trocou o menu: o botão vai para baixo, sem mexer nos demais.
            buttons.add(new PauseButton(MODS, screen.width / 2 - 100, screen.height - PauseButton.HEIGHT - 6, 200));
            return;
        }
        int top = resume.yPosition;
        int room = PauseButton.HEIGHT + 2 * PAUSE_GAP;
        for (GuiButton button : buttons) {
            if (button.yPosition > top) {
                button.yPosition += room - 4;
            }
        }
        // Sobe o conjunto para continuar centrado.
        for (GuiButton button : buttons) {
            button.yPosition -= PAUSE_LIFT;
        }
        buttons.add(new PauseButton(MODS, resume.xPosition, resume.yPosition + resume.height + PAUSE_GAP,
                resume.width));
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
