package com.yinclient.ui.menu;

import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.yinclient.YinClient;
import com.yinclient.core.ClientCore;
import com.yinclient.profile.ProfileManager;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.NameBadge;
import com.yinclient.render.RoleBadge;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.Motion;
import com.yinclient.ui.account.AccountsScreen;
import com.yinclient.util.Desktops;
import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.clickgui.CosmeticsScreen;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.GuiModList;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tela inicial do client: ações à esquerda e a marca animada no espaço livre. */
public class MainMenuScreen extends GuiScreen {

    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private static final long ENTRANCE = 420;
    private static final long STAGGER = 45;
    /** Uma chave estável por botão, para animar o destaque sob o cursor. */
    private static final Object[] KEYS = {new Object(), new Object(), new Object(), new Object(), new Object(),
            new Object()};

    private final SocialLinks social = SocialLinks.load();
    private Canvas canvas;
    private int pixelScale = 1;
    private long openedAt;

    @Override
    public void initGui() {
        canvas = new Canvas(fontRendererObj, new Focus());
        if (openedAt == 0) {
            openedAt = System.currentTimeMillis();
        }
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        ClientCore core = ClientCore.getInstance();
        core.getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        int mouseX = mouseX(Mouse.getX());
        int mouseY = mouseY(Mouse.getY());

        GlStateManager.pushMatrix();
        float factor = pixelScale / (float) gameScale;
        GlStateManager.scale(factor, factor, 1.0F);
        MenuBackground.draw(screenWidth, screenHeight, mouseX, mouseY);
        canvas.begin(mouseX, mouseY);

        MainMenuLayout layout = new MainMenuLayout(screenWidth, screenHeight);
        // Sombra à esquerda, para os botões se destacarem do fundo.
        int shade = Math.min(screenWidth, layout.left * 2 + layout.width + 40);
        MenuBackground.gradient(0, 0, shade, screenHeight, 0xC0070910, 0, 0xC0070910, 0);
        if (layout.emblem > 0) {
            MenuBackground.emblem(layout.emblemX, layout.emblemY, layout.emblem);
        }
        column(layout);
        account(screenWidth);
        socials(layout, screenWidth, screenHeight);
        footer(screenWidth, screenHeight);
        GlStateManager.popMatrix();
    }

    private void column(MainMenuLayout layout) {
        int x = layout.left + slide(0);
        int y = layout.top;
        MenuBackground.logo(x + 14, y + 15, 14);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 35, y + 4, 0);
        GlStateManager.scale(2, 2, 1);
        fontRendererObj.drawStringWithShadow("YIN", 0, 0, Theme.ACCENT);
        fontRendererObj.drawStringWithShadow(" CLIENT", fontRendererObj.getStringWidth("YIN"), 0, Theme.TEXT);
        GlStateManager.popMatrix();
        fontRendererObj.drawString("Minecraft 1.8.9", x + 36, y + 24, Theme.TEXT_MUTED);
        y += 46;

        int step = MainMenuLayout.BUTTON_HEIGHT + MainMenuLayout.SPACING;
        button(0, layout.left + slide(1), y, layout.width, "Um jogador", false,
                () -> mc.displayGuiScreen(new GuiSelectWorld(this)));
        y += step;
        button(1, layout.left + slide(2), y, layout.width, "Multijogador", false,
                () -> mc.displayGuiScreen(new GuiMultiplayer(this)));
        y += step;
        button(2, layout.left + slide(3), y, layout.width, "Mods do Yin Client", true, this::openMods);
        y += step;
        button(5, layout.left + slide(4), y, layout.width, "Cosméticos", false, this::openCosmetics);
        y += step;
        int half = (layout.width - MainMenuLayout.SPACING) / 2;
        int rowX = layout.left + slide(5);
        button(3, rowX, y, half, "Opções", false,
                () -> mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)));
        button(4, rowX + half + MainMenuLayout.SPACING, y, layout.width - half - MainMenuLayout.SPACING, "Sair",
                false, () -> mc.shutdown());
        y += step + 2;

        int linkX = layout.left + slide(6);
        linkX += link(linkX, y, "Idioma",
                () -> mc.displayGuiScreen(new GuiLanguage(this, mc.gameSettings, mc.getLanguageManager())));
        linkX += link(linkX + 10, y, "Mods Forge", () -> mc.displayGuiScreen(new GuiModList(this))) + 10;
        link(linkX + 10, y, "Contas", this::openAccounts);
    }

    /** @return deslocamento da entrada: os itens deslizam um depois do outro. */
    private int slide(int order) {
        if (!Motion.isEnabled()) {
            return 0;
        }
        float time = (System.currentTimeMillis() - openedAt - order * STAGGER) / (float) ENTRANCE;
        float left = 1 - Math.max(0, Math.min(1, time));
        return Math.round(-(layoutOffset()) * left * left * left);
    }

    private int layoutOffset() {
        return mc.displayWidth / pixelScale / 3;
    }

    private void button(int key, int x, int y, int buttonWidth, String label, boolean primary, Runnable action) {
        int height = MainMenuLayout.BUTTON_HEIGHT;
        boolean hovered = canvas.hovered(x, y, buttonWidth, height);
        float lit = Motion.progress(KEYS[key], hovered);
        int rest = primary ? Theme.ACCENT : 0xB0000000 | Theme.CONTROL & 0x00FFFFFF;
        int over = primary ? Motion.mix(Theme.ACCENT, 0xFFFFFFFF, 0.18F) : 0xF0000000 | Theme.CONTROL_HOVER & 0x00FFFFFF;
        RenderUtils.roundedRect(x, y, buttonWidth, height, Theme.RADIUS + 1, Motion.mix(rest, over, lit));
        if (!primary && lit > 0.01F) {
            int bar = Math.round((height - 8) * lit);
            RenderUtils.roundedRect(x, y + (height - bar) / 2, 2, bar, 1, Theme.ACCENT);
        }
        int color = primary ? Theme.ON_ACCENT : Theme.TEXT;
        int textY = y + (height - 8) / 2;
        fontRendererObj.drawString(label, x + 10 + Math.round(3 * lit), textY, color);
        // A seta aparece nos botões largos.
        if (buttonWidth > 120 && lit > 0.2F) {
            fontRendererObj.drawString(">", x + buttonWidth - 12, textY, color);
        }
        canvas.area(x, y, buttonWidth, height, (mx, b) -> {
            if (b == 0) {
                click();
                action.run();
            }
        });
    }

    /** @return a largura ocupada pelo atalho. */
    private int link(int x, int y, String label, Runnable action) {
        int linkWidth = fontRendererObj.getStringWidth(label);
        boolean hovered = canvas.hovered(x, y - 2, linkWidth, 12);
        fontRendererObj.drawString(label, x, y, hovered ? Theme.TEXT : Theme.TEXT_MUTED);
        if (hovered) {
            RenderUtils.rect(x, y + 9, linkWidth, 1, Theme.ACCENT);
        }
        canvas.area(x, y - 2, linkWidth, 12, (mx, b) -> {
            click();
            action.run();
        });
        return linkWidth;
    }

    /** Cartão no canto superior direito: quem está jogando e a troca de conta. */
    private void account(int screenWidth) {
        ClientCore core = ClientCore.getInstance();
        String name = mc.getSession().getUsername();
        String active = core.getProfiles().getActiveName();
        String profile = "Perfil: "
                + (active.equalsIgnoreCase(ProfileManager.DEFAULT_PROFILE) ? "Padrão" : active);
        NameBadge.Icon icon = core.ownBadge();
        int badge = icon == null ? 0 : RoleBadge.SIZE + 4;
        int card = Math.max(120,
                38 + Math.max(badge + fontRendererObj.getStringWidth(name), fontRendererObj.getStringWidth(profile)));
        int x = screenWidth - card - 8;
        int y = 8;
        int height = 30 + Theme.CONTROL_HEIGHT + 6;
        RenderUtils.roundedRect(x, y, card, height, Theme.RADIUS + 2, 0xB0000000 | Theme.PANEL & 0x00FFFFFF);
        face(x + 6, y + 6, 18);
        if (icon != null) {
            icon.draw(x + 30, y + 6);
        }
        fontRendererObj.drawString(name, x + 30 + badge, y + 6, Theme.TEXT);
        fontRendererObj.drawString(profile, x + 30, y + 17, Theme.TEXT_MUTED);
        canvas.button(x + 6, y + 30, card - 12, "Trocar de conta", false, (mx, b) -> {
            click();
            openAccounts();
        });
    }

    private void openAccounts() {
        mc.displayGuiScreen(new AccountsScreen(this));
    }

    /** Redes do desenvolvedor no canto inferior direito, acima do aviso da Mojang. */
    private void socials(MainMenuLayout layout, int screenWidth, int screenHeight) {
        if (social.links().isEmpty()) {
            return;
        }
        // Os atalhos quebram de linha para nunca invadir a coluna de botões.
        int limit = screenWidth - (layout.left + layout.width + 12) - 6;
        List<List<SocialLinks.Link>> rows = new ArrayList<List<SocialLinks.Link>>();
        int used = limit + 1;
        for (SocialLinks.Link item : social.links()) {
            int chip = chipWidth(item);
            if (used + chip + 4 > limit) {
                rows.add(new ArrayList<SocialLinks.Link>());
                used = 0;
            }
            rows.get(rows.size() - 1).add(item);
            used += chip + 4;
        }
        int y = screenHeight - 28 - rows.size() * 20;
        if (!social.author().isEmpty()) {
            String label = "Desenvolvido por " + social.author();
            fontRendererObj.drawString(label, screenWidth - 6 - fontRendererObj.getStringWidth(label), y - 12,
                    Theme.TEXT_MUTED);
        }
        for (List<SocialLinks.Link> row : rows) {
            int x = screenWidth - 6;
            for (int i = row.size() - 1; i >= 0; i--) {
                x -= chipWidth(row.get(i));
                chip(row.get(i), x, y);
                x -= 4;
            }
            y += 20;
        }
    }

    private int chipWidth(SocialLinks.Link item) {
        return fontRendererObj.getStringWidth(item.name) + 24;
    }

    private void chip(SocialLinks.Link item, int x, int y) {
        int width = chipWidth(item);
        boolean hovered = canvas.hovered(x, y, width, 16);
        float lit = Motion.progress(item, hovered);
        RenderUtils.roundedRect(x, y, width, 16, 8,
                Motion.mix(0xB0000000 | Theme.CONTROL & 0x00FFFFFF, 0xF0000000 | Theme.CONTROL_HOVER & 0x00FFFFFF, lit));
        RenderUtils.circle(x + 9, y + 8, 3 + lit, item.color);
        fontRendererObj.drawString(item.name, x + 17, y + 4, Motion.mix(Theme.TEXT_MUTED, Theme.TEXT, lit));
        canvas.area(x, y, width, 16, (mx, b) -> {
            click();
            Desktops.browse(item.address);
        });
    }

    private void face(int x, int y, int size) {
        ResourceLocation skin = DefaultPlayerSkin.getDefaultSkin(
                EntityPlayer.getUUID(mc.getSession().getProfile()));
        Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> textures =
                mc.getSkinManager().loadSkinFromCache(mc.getSession().getProfile());
        if (textures.containsKey(MinecraftProfileTexture.Type.SKIN)) {
            skin = mc.getSkinManager().loadSkin(textures.get(MinecraftProfileTexture.Type.SKIN),
                    MinecraftProfileTexture.Type.SKIN);
        }
        mc.getTextureManager().bindTexture(skin);
        GlStateManager.color(1, 1, 1, 1);
        // Rosto e, por cima, a camada do chapéu.
        Gui.drawScaledCustomSizeModalRect(x, y, 8, 8, 8, 8, size, size, 64, 64);
        GlStateManager.enableBlend();
        Gui.drawScaledCustomSizeModalRect(x, y, 40, 8, 8, 8, size, size, 64, 64);
        GlStateManager.disableBlend();
    }

    private void footer(int screenWidth, int screenHeight) {
        String version = YinClient.NAME + " " + YinClient.VERSION;
        fontRendererObj.drawString(version, 6, screenHeight - 12, Theme.TEXT_MUTED);
        int right = screenWidth - 6 - fontRendererObj.getStringWidth(COPYRIGHT);
        // Em janelas estreitas o aviso sobe uma linha, sem cobrir a versão.
        boolean fits = right > 12 + fontRendererObj.getStringWidth(version);
        fontRendererObj.drawString(COPYRIGHT, right, screenHeight - (fits ? 12 : 23), Theme.TEXT_MUTED);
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
