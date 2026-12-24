package com.yinclient.ui.menu;

import com.yinclient.YinClient;
import com.yinclient.core.ClientCore;
import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.SmoothIcon;
import com.yinclient.render.Wordmark;
import com.yinclient.render.Theme;
import com.yinclient.ui.widget.YinScreen;
import com.yinclient.ui.Motion;
import com.yinclient.ui.account.AccountsScreen;
import com.yinclient.ui.account.SkinScreen;
import com.yinclient.util.Desktops;
import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.clickgui.CosmeticsScreen;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;

import java.io.IOException;

/** Tela inicial do client, no desenho do protótipo: marca e botões ao centro. */
public class MainMenuScreen extends YinScreen {

    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private static final SmoothIcon WORDMARK = new SmoothIcon(g -> Wordmark.paint(g, SmoothIcon.GRID));
    private final SocialLinks social = SocialLinks.load();

    @Override
    public void initGui() {
        super.initGui();
        // Sem isto o Forge quebra ao entrar direto num servidor, sem passar pela lista do jogo.
        FMLClientHandler.instance().setupServerList();
    }

    @Override
    protected void draw(int screenWidth, int screenHeight) {
        MenuBackground.draw(screenWidth, screenHeight);

        String update = ClientCore.getInstance().updateStatus();
        if (!update.isEmpty()) {
            fontRendererObj.drawString(update, screenWidth - 8 - fontRendererObj.getStringWidth(update), 10,
                    Theme.ACCENT);
        }
        center(screenWidth, screenHeight);
        footer(screenWidth, screenHeight);
    }

    /** Quem está jogando, numa barra discreta embaixo dos botões, com o acesso à conta e à skin. */
    private void account(int centerX, int y) {
        ClientCore core = ClientCore.getInstance();
        String name = mc.getSession().getUsername();
        String kind = mc.getSession().getToken().length() > 32 ? "Microsoft" : "Offline";
        String label = "Conta / Skin";
        int chip = fontRendererObj.getStringWidth(label) + 12;
        int wide = 30 + fontRendererObj.getStringWidth(name) + 6 + fontRendererObj.getStringWidth(kind) + chip + 10;
        int x = centerX - wide / 2;
        Glass.panel(x, y, wide, 20, 9, false);
        PlayerPreview.face(core.getSkins().current().texture, x + 6, y + 4, 12);
        fontRendererObj.drawString(name, x + 24, y + 6, Theme.TEXT);
        fontRendererObj.drawString(kind, x + 30 + fontRendererObj.getStringWidth(name), y + 6, Theme.TEXT_MUTED);
        int chipX = x + wide - chip - 4;
        RenderUtils.roundedRect(chipX, y + 3, chip, 14, 6,
                canvas.hovered(chipX, y + 3, chip, 14) ? Theme.ACCENT : Theme.ACCENT_SOFT);
        fontRendererObj.drawString(label, chipX + 6, y + 6, Theme.TEXT);
        canvas.area(chipX, y + 3, chip, 14, (mx, b) -> {
            click();
            // Conta offline cai direto nas skins, como no protótipo; a troca de conta fica lá dentro.
            if ("Offline".equals(kind)) {
                mc.displayGuiScreen(new SkinScreen(this, name));
            } else {
                openAccounts();
            }
        });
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

    /** Emblema, título e a pilha de botões no meio da tela. */
    private void center(int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        // Em telas baixas o emblema encolhe e depois some, sem empurrar os botões para fora.
        int buttons = 24 + 5 + 24 + 5 + 20 + 5 + 20 + 8 + 20;
        int title = 36;
        int emblem = Math.min(52, screenHeight - buttons - title - 80);
        if (emblem < 24) {
            emblem = 0;
        }
        int y = Math.max(8, (screenHeight - buttons - title - emblem - 10) / 2);
        if (emblem > 0) {
            float bob = Motion.isEnabled() ? (float) Math.sin(System.currentTimeMillis() % 4500 / 4500.0 * Math.PI * 2) * 2 : 0;
            RenderUtils.glow(centerX, y + emblem / 2 + bob, 0, emblem, Theme.ACCENT & 0x00FFFFFF | 0x2A000000,
                    Theme.ACCENT & 0x00FFFFFF);
            MenuBackground.logo(centerX, y + emblem / 2 + bob, emblem / 2.0F);
            y += emblem + 10;
        }
        int wide = Math.min(190, screenWidth - 16);
        WORDMARK.draw(centerX - wide / 2.0F, y + 13 - wide / 2.0F, wide, Theme.TEXT);
        y += title;

        int buttonWidth = Math.min(180, screenWidth - 16);
        int x = centerX - buttonWidth / 2;
        button(x, y, buttonWidth, 24, "SINGLEPLAYER", true, () -> mc.displayGuiScreen(new GuiSelectWorld(this)));
        y += 29;
        button(x, y, buttonWidth, 24, "MULTIPLAYER", false, () -> mc.displayGuiScreen(new GuiMultiplayer(this)));
        y += 29;
        int half = (buttonWidth - 5) / 2;
        int right = x + half + 5;
        int rest = buttonWidth - half - 5;
        button(x, y, half, 20, "Yin Mods", false, this::openMods);
        button(right, y, rest, 20, "Cosméticos", false, this::openCosmetics);
        y += 25;
        button(x, y, half, 20, "Opções...", false, () -> mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)));
        button(right, y, rest, 20, "Mods (" + externalMods() + ")", false,
                () -> mc.displayGuiScreen(new GuiModList(this)));
        account(centerX, y + 28);
    }

    private void button(int x, int y, int buttonWidth, int height, String label, boolean primary, Runnable action) {
        boolean hovered = canvas.hovered(x, y, buttonWidth, height);
        if (primary) {
            Glass.primary(x, y, buttonWidth, height, hovered);
        } else {
            Glass.panel(x, y, buttonWidth, height, 6, hovered);
        }
        fontRendererObj.drawString(label, x + (buttonWidth - fontRendererObj.getStringWidth(label)) / 2,
                y + (height - 8) / 2, primary ? Theme.ON_ACCENT : Theme.TEXT);
        canvas.area(x, y, buttonWidth, height, (mx, b) -> {
            if (b == 0) {
                click();
                action.run();
            }
        });
    }

    /** Versão à esquerda, atalhos à direita, redes e aviso da Mojang. */
    private void footer(int screenWidth, int screenHeight) {
        String version = YinClient.NAME + " " + YinClient.VERSION + "  Minecraft 1.8.9";
        fontRendererObj.drawString(version, 8, screenHeight - 14, Theme.TEXT_MUTED);

        int x = screenWidth - 8;
        x = footerPill(x, screenHeight, "Sair", () -> mc.shutdown());
        footerPill(x - 4, screenHeight, "Idioma",
                () -> mc.displayGuiScreen(new GuiLanguage(this, mc.gameSettings, mc.getLanguageManager())));

        int linkX = 8;
        for (SocialLinks.Link item : social.links()) {
            // O apoio por Pix é o primeiro e ganha uma moldura na cor dele; o resto é só o ícone.
            boolean support = item.name.startsWith("Apoie");
            int wide = support ? 24 + fontRendererObj.getStringWidth("Apoie") : 15;
            boolean hovered = canvas.hovered(linkX, screenHeight - 32, wide, 17);
            if (support) {
                int tint = item.color & 0x00FFFFFF;
                RenderUtils.roundedRect(linkX, screenHeight - 32, wide, 17, 7, tint | (hovered ? 0x48000000 : 0x28000000));
                RenderUtils.roundedBorder(linkX, screenHeight - 32, wide, 17, 7, tint | 0xB0000000);
                fontRendererObj.drawString("Apoie", linkX + 19, screenHeight - 27, item.color);
            } else if (hovered) {
                RenderUtils.roundedRect(linkX, screenHeight - 32, wide, 17, 5, 0x30FFFFFF);
                fontRendererObj.drawString(item.name, linkX, screenHeight - 43, Theme.TEXT);
            }
            icon(item.icon(), linkX + (support ? 5 : 2), screenHeight - 29, 11);
            canvas.area(linkX, screenHeight - 32, wide, 17, (mx, b) -> {
                click();
                Desktops.browse(item.address);
            });
            linkX += wide + 5;
        }
        fontRendererObj.drawString(COPYRIGHT, screenWidth - 8 - fontRendererObj.getStringWidth(COPYRIGHT),
                screenHeight - 35, Theme.TEXT_MUTED);
    }

    private void icon(String path, int x, int y, int size) {
        ResourceLocation image = new ResourceLocation("yinclient", path);
        mc.getTextureManager().bindTexture(image);
        mc.getTextureManager().getTexture(image).setBlurMipmap(true, false);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, 64, 64, size, size, 64, 64);
        GlStateManager.disableBlend();
    }

    private int footerPill(int right, int screenHeight, String label, Runnable action) {
        int pillWidth = fontRendererObj.getStringWidth(label) + 12;
        int x = right - pillWidth;
        int y = screenHeight - 22;
        Glass.panel(x, y, pillWidth, 16, 5, canvas.hovered(x, y, pillWidth, 16));
        fontRendererObj.drawString(label, x + 6, y + 4, Theme.TEXT);
        canvas.area(x, y, pillWidth, 16, (mx, b) -> {
            click();
            action.run();
        });
        return x;
    }

    private void openAccounts() {
        mc.displayGuiScreen(new AccountsScreen(this));
    }

    private void openMods() {
        ClientCore core = ClientCore.getInstance();
        mc.displayGuiScreen(new ClickGuiScreen(core.getModules(), core.getProfiles(), this));
    }

    private void openCosmetics() {
        ClientCore core = ClientCore.getInstance();
        mc.displayGuiScreen(new CosmeticsScreen(core.getProfiles(), this, this));
    }

    private void click() {
        mc.getSoundHandler().playSound(
                PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        // Esc não fecha a tela inicial.
        if (key == ClientCore.getInstance().getAppearance().menuKey() && !Keyboard.isRepeatEvent()) {
            openMods();
        }
    }
}
