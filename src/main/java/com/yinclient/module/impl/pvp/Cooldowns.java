package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/**
 * Contagem após lançar uma pérola do Ender. O 1.8 não tem essa recarga: o tempo é a regra
 * de cada servidor, por isso é configurável.
 */
public class Cooldowns extends HudModule {

    private static final int PADDING = 4;
    private static final int ICON = 16;
    private static final int WIDTH = 74;

    private final NumberSetting duration = register(new NumberSetting("Recarga da pérola (s)", 15, 1, 60, 1));
    private final BooleanSetting bar = register(new BooleanSetting("Barra de progresso", true));
    private final ColorSetting barColor = register(new ColorSetting("Cor da barra", 0xFF5CE0C0));
    private final StringSetting text = register(new StringSetting("Texto do tempo", "{valor} s", 32));
    private final CooldownTracker tracker = new CooldownTracker();
    /** Muda ao renascer ou trocar de mundo. */
    private Entity player;

    public Cooldowns() {
        super("Cooldowns", "Conta a recarga da pérola do Ender.", Category.PVP, 50, 82);
    }

    @Override
    protected void onKeyDown(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        if (code == mc.gameSettings.keyBindUseItem.getKeyCode() && holdingPearl()) {
            tracker.arm();
        }
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (player != mc.thePlayer) {
            player = mc.thePlayer;
            tracker.reset();
        }
        KeyBinding use = mc.gameSettings.keyBindUseItem;
        if (use.isKeyDown() && holdingPearl()) {
            tracker.arm();
        }
        tracker.tick(pearls(), (int) (duration.get() * 20));
    }

    @Override
    protected void onDisable() {
        tracker.reset();
        player = null;
    }

    private static boolean holdingPearl() {
        Minecraft mc = Minecraft.getMinecraft();
        ItemStack held = mc.thePlayer == null ? null : mc.thePlayer.getCurrentEquippedItem();
        return held != null && held.getItem() == Items.ender_pearl;
    }

    private static int pearls() {
        int total = 0;
        for (ItemStack stack : Minecraft.getMinecraft().thePlayer.inventory.mainInventory) {
            if (stack != null && stack.getItem() == Items.ender_pearl) {
                total += stack.stackSize;
            }
        }
        return total;
    }

    private boolean visible() {
        return isPreview() || tracker.getRemaining() > 0;
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        // Um texto comprido alarga a caixa em vez de sair dela.
        return visible() ? Math.max(stretched(WIDTH),
                3 * PADDING + ICON + font.getStringWidth(TextFormat.line(text.get(), "60"))) : 0;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return visible() ? ICON + 2 * PADDING + (bar.get() ? 4 : 0) : 0;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        if (!visible()) {
            return;
        }
        int total = (int) (duration.get() * 20);
        int left = isPreview() ? total * 2 / 3 : tracker.getRemaining();
        int full = contentWidth(font);
        box(0, 0, full, contentHeight(font));
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(
                new ItemStack(Items.ender_pearl), PADDING, PADDING);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        text(font, TextFormat.line(text.get(), Integer.toString((left + 19) / 20)), 2 * PADDING + ICON,
                PADDING + 4);
        if (bar.get()) {
            int width = full - 2 * PADDING;
            int y = PADDING + ICON + 2;
            fill(PADDING, y, width, 2, 0x80000000);
            fill(PADDING, y, Math.round(width * Math.min(1.0F, left / (float) Math.max(1, total))), 2,
                    barColor.current());
        }
    }
}
