package com.yinclient.core;

import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.clickgui.CosmeticsScreen;
import com.yinclient.ui.hud.HudEditorScreen;
import net.minecraftforge.fml.client.GuiModList;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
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
    private static final int OPTIONS = 0;
    private static final int QUIT = 1;
    private static final int ACHIEVEMENTS = 5;
    private static final int STATISTICS = 6;
    private static final int LAN = 7;
    private static final int FORGE_OPTIONS = 12;
    private static final int PAUSE_GAP = 4;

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

    /** O chat do servidor no lugar para onde foi arrastado. */
    @SubscribeEvent
    public void onChatDraw(net.minecraftforge.client.event.RenderGameOverlayEvent.Chat event) {
        event.posX += com.yinclient.staff.client.ChatWindows.shiftX();
        event.posY += com.yinclient.staff.client.ChatWindows.shiftY();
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

    private static final int HUD = 79002;
    private static final int COSMETICS = 79003;
    private static final int EXTERNAL = 79004;

    /** Duas linhas logo abaixo de "Voltar ao jogo": os demais descem para abrir espaço. */
    private static void addToPause(GuiScreen screen, List<GuiButton> buttons) {
        GuiButton resume = null;
        for (GuiButton button : buttons) {
            if (button.id == RESUME) {
                resume = button;
            }
        }
        int x = screen.width / 2 - 100;
        int y = screen.height - 2 * PauseButton.HEIGHT - 10;
        if (resume != null) {
            y = arrangePause(screen, buttons, resume);
            x = resume.xPosition;
        }
        String[] labels = {"Yin Mods", "HUD Editor", "Cosméticos", "Mods (" + externalMods() + ")"};
        int[] ids = {MODS, HUD, COSMETICS, EXTERNAL};
        for (int i = 0; i < ids.length; i++) {
            buttons.add(new PauseButton(ids[i], x + i % 2 * 102, y + i / 2 * (PauseButton.HEIGHT + PAUSE_GAP), 98,
                    labels[i], i == 0));
        }
    }

    /**
     * Como no protótipo: Opções e LAN lado a lado, as duas linhas do client e "Desconectar" por último. O
     * "Mod Options" do Forge sai, porque o "Mods (N)" abre a mesma lista.
     *
     * @return a altura da primeira linha do client
     */
    private static int arrangePause(GuiScreen screen, List<GuiButton> buttons, GuiButton resume) {
        int step = PauseButton.HEIGHT + PAUSE_GAP;
        // O conjunto sobe meia linha, sem encostar no título.
        int first = Math.max(Math.min(resume.yPosition, 54), resume.yPosition - step / 2);
        for (java.util.Iterator<GuiButton> all = buttons.iterator(); all.hasNext(); ) {
            GuiButton button = all.next();
            if (button.id == FORGE_OPTIONS) {
                all.remove();
            } else if (button.id == RESUME) {
                button.yPosition = first;
            } else if (button.id == ACHIEVEMENTS || button.id == STATISTICS) {
                button.yPosition = first + step;
            } else if (button.id == OPTIONS) {
                button.yPosition = first + 2 * step;
            } else if (button.id == LAN) {
                button.xPosition = screen.width / 2 + 2;
                button.yPosition = first + 2 * step;
                button.width = 98;
            } else if (button.id == QUIT) {
                button.yPosition = first + 5 * step;
            }
        }
        return first + 3 * step;
    }

    /** Mods além do jogo, do Forge e do próprio Yin. */
    private static int externalMods() {
        int count = 0;
        for (ModContainer mod : Loader.instance().getActiveModList()) {
            String id = mod.getModId().toLowerCase(java.util.Locale.ROOT);
            if (!id.equals("mcp") && !id.equals("fml") && !id.equals("forge") && !id.startsWith("yinclient")) {
                count++;
            }
        }
        return count;
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (!(event.gui instanceof GuiIngameMenu) && !(event.gui instanceof GuiMainMenu)) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (event.button.id == MODS) {
            mc.displayGuiScreen(new ClickGuiScreen(core.getModules(), core.getProfiles(), event.gui));
        } else if (event.button.id == HUD) {
            mc.displayGuiScreen(new HudEditorScreen(core.getModules(), core.getProfiles(), event.gui));
        } else if (event.button.id == COSMETICS) {
            mc.displayGuiScreen(new CosmeticsScreen(core.getProfiles(), event.gui, event.gui));
        } else if (event.button.id == EXTERNAL) {
            // A lista do próprio Forge já traz o botão de configurar cada mod.
            mc.displayGuiScreen(new GuiModList(event.gui));
        }
    }
}
