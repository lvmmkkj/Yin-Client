package com.yinclient.ui.menu;

import com.yinclient.YinClient;
import com.yinclient.core.ClientCore;
import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.NameBadge;
import com.yinclient.render.RoleBadge;
import com.yinclient.render.SmoothIcon;
import com.yinclient.render.Wordmark;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.Motion;
import com.yinclient.ui.account.AccountsScreen;
import com.yinclient.util.Desktops;
import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.clickgui.CosmeticsScreen;
import com.yinclient.ui.hud.HudEditorScreen;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** Tela inicial do client, no desenho do protótipo: marca e botões ao centro. */
public class MainMenuScreen extends GuiScreen {

    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private static final SmoothIcon WORDMARK = new SmoothIcon(g -> Wordmark.paint(g, SmoothIcon.GRID));
    private final SocialLinks social = SocialLinks.load();
    private Canvas canvas;
    private ServerList servers;
    private int pixelScale = 1;

    @Override
    public void initGui() {
        canvas = new Canvas(fontRendererObj, new Focus());
        servers = new ServerList(mc);
        servers.loadServerList();
        // Sem isto o Forge quebra ao entrar direto num servidor, sem passar pela lista do jogo.
        FMLClientHandler.instance().setupServerList();
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;

        GlStateManager.pushMatrix();
        float factor = pixelScale / (float) gameScale;
        GlStateManager.scale(factor, factor, 1.0F);
        MenuBackground.draw(screenWidth, screenHeight);
        canvas.begin(mouseX(Mouse.getX()), mouseY(Mouse.getY()));

        account();
        topActions(screenWidth);
        center(screenWidth, screenHeight);
        footer(screenWidth, screenHeight);
        GlStateManager.popMatrix();
    }

    /** Cartão do jogador no canto superior esquerdo; o clique abre as contas. */
    private void account() {
        ClientCore core = ClientCore.getInstance();
        String name = mc.getSession().getUsername();
        NameBadge.Icon icon = core.ownBadge();
        int badge = icon == null ? 0 : RoleBadge.SIZE + 4;
        int card = Math.max(108, 40 + badge + fontRendererObj.getStringWidth(name));
        boolean hovered = canvas.hovered(8, 8, card, 30);
        Glass.panel(8, 8, card, 30, 8, hovered);
        PlayerPreview.face(core.getSkins().current().texture, 14, 14, 18);
        if (icon != null) {
            icon.draw(37, 13);
        }
        fontRendererObj.drawString(name, 37 + badge, 14, Theme.TEXT);
        fontRendererObj.drawString("Trocar conta", 37, 24, Theme.TEXT_MUTED);
        canvas.area(8, 8, card, 30, (mx, b) -> {
            click();
            openAccounts();
        });
    }

    private void topActions(int screenWidth) {
        int x = screenWidth - 8;
        x = pill(x, "Contas", this::openAccounts);
        x = pill(x - 4, "Cosméticos", this::openCosmetics);
        String update = ClientCore.getInstance().updateStatus();
        if (!update.isEmpty()) {
            fontRendererObj.drawString(update, screenWidth - 8 - fontRendererObj.getStringWidth(update), 30,
                    Theme.ACCENT);
        }
    }

    /** @return a borda esquerda do botão desenhado encostado em {@code right}. */
    private int pill(int right, String label, Runnable action) {
        int pillWidth = fontRendererObj.getStringWidth(label) + 16;
        int x = right - pillWidth;
        Glass.panel(x, 8, pillWidth, 18, 6, canvas.hovered(x, 8, pillWidth, 18));
        fontRendererObj.drawString(label, x + 8, 13, Theme.TEXT);
        canvas.area(x, 8, pillWidth, 18, (mx, b) -> {
            click();
            action.run();
        });
        return x;
    }

    /** Emblema, título e a pilha de botões no meio da tela. */
    private void center(int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        boolean quickJoin = servers.countServers() > 0;
        // Em telas baixas o emblema encolhe e depois some, sem empurrar os botões para fora.
        int buttons = 24 + 5 + 24 + 5 + 20 + (quickJoin ? 26 : 0);
        int title = 36;
        int emblem = Math.min(52, screenHeight - buttons - title - 80);
        if (emblem < 24) {
            emblem = 0;
        }
        int y = Math.max(32, (screenHeight - buttons - title - emblem - 10) / 2);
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
        button(x, y, buttonWidth, 24, "MULTIPLAYER", false, () -> mc.displayGuiScreen(new YinServersScreen(this)));
        y += 29;
        int half = (buttonWidth - 5) / 2;
        button(x, y, half, 20, "Yin Mods", false, this::openMods);
        button(x + half + 5, y, buttonWidth - half - 5, 20, "Opções", false,
                () -> mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)));
        y += 28;
        if (quickJoin) {
            quickJoin(centerX, y);
        }
    }

    /** Atalhos para os primeiros servidores salvos. */
    private void quickJoin(int centerX, int y) {
        int count = Math.min(3, servers.countServers());
        String label = "QUICK JOIN";
        int total = fontRendererObj.getStringWidth(label) + 6;
        String[] names = new String[count];
        for (int i = 0; i < count; i++) {
            names[i] = fontRendererObj.trimStringToWidth(servers.getServerData(i).serverName, 80);
            total += fontRendererObj.getStringWidth(names[i]) + 20 + 4;
        }
        int x = centerX - total / 2;
        fontRendererObj.drawString(label, x, y + 4, Theme.TEXT_MUTED);
        x += fontRendererObj.getStringWidth(label) + 8;
        for (int i = 0; i < count; i++) {
            final ServerData server = servers.getServerData(i);
            int chip = fontRendererObj.getStringWidth(names[i]) + 20;
            Glass.panel(x, y, chip, 16, 8, canvas.hovered(x, y, chip, 16));
            RenderUtils.circle(x + 8, y + 8, 2, 0xFF34D399);
            fontRendererObj.drawString(names[i], x + 14, y + 4, Theme.TEXT);
            canvas.area(x, y, chip, 16, (mx, b) -> {
                click();
                FMLClientHandler.instance().connectToServer(this, server);
            });
            x += chip + 4;
        }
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
        x = footerPill(x - 4, screenHeight, "Editar HUD", this::openHudEditor);
        x = footerPill(x - 4, screenHeight, "Mods Forge", () -> mc.displayGuiScreen(new GuiModList(this)));
        footerPill(x - 4, screenHeight, "Idioma",
                () -> mc.displayGuiScreen(new GuiLanguage(this, mc.gameSettings, mc.getLanguageManager())));

        int linkX = 8;
        for (SocialLinks.Link item : social.links()) {
            // O apoio por Pix é o primeiro e ganha uma moldura na cor dele.
            boolean support = item.name.startsWith("Apoie");
            int wide = fontRendererObj.getStringWidth(item.name) + (support ? 14 : 0);
            boolean hovered = canvas.hovered(linkX, screenHeight - 31, wide, 15);
            if (support) {
                int tint = item.color & 0x00FFFFFF;
                RenderUtils.roundedRect(linkX, screenHeight - 31, wide, 15, 7, tint | (hovered ? 0x48000000 : 0x28000000));
                RenderUtils.roundedBorder(linkX, screenHeight - 31, wide, 15, 7, tint | 0xB0000000);
            }
            fontRendererObj.drawString(item.name, linkX + (support ? 7 : 0), screenHeight - 27,
                    support ? item.color : hovered ? Theme.TEXT : Theme.TEXT_MUTED);
            canvas.area(linkX, screenHeight - 31, wide, 15, (mx, b) -> {
                click();
                Desktops.browse(item.address);
            });
            linkX += wide + 8;
        }
        fontRendererObj.drawString(COPYRIGHT, screenWidth - 8 - fontRendererObj.getStringWidth(COPYRIGHT),
                screenHeight - 35, Theme.TEXT_MUTED);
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

    private void openHudEditor() {
        ClientCore core = ClientCore.getInstance();
        mc.displayGuiScreen(new HudEditorScreen(core.getModules(), core.getProfiles(), this));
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

    private int mouseX(int rawX) {
        return rawX / pixelScale;
    }

    private int mouseY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        canvas.click(mouseX(Mouse.getEventX()), mouseY(Mouse.getEventY()), button);
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        // Esc não fecha a tela inicial.
        if (key == ClientCore.getInstance().getAppearance().menuKey() && !Keyboard.isRepeatEvent()) {
            openMods();
        }
    }
}
