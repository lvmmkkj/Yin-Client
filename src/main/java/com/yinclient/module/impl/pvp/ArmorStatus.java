package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/**
 * Armadura e item na mão com a durabilidade. Cada peça tem um lugar fixo, para o elemento
 * não mudar de tamanho quando algo é equipado ou quebra. A opacidade não afeta os ícones.
 */
public class ArmorStatus extends HudModule {

    private static final int PADDING = 3;
    private static final int ICON = 16;
    private static final int ROW = 18;

    private final ModeSetting layout = register(new ModeSetting("Formato", "Vertical", "Vertical", "Horizontal"));
    private final ModeSetting durability = register(
            new ModeSetting("Durabilidade", "Restante", "Restante", "Percentual", "Oculta"));
    private final BooleanSetting showHeld = register(new BooleanSetting("Item na mão", true));

    public ArmorStatus() {
        super("ArmorStatus", "Mostra a armadura, o item na mão e a durabilidade.", Category.PVP, 99, 100);
    }

    /** Do capacete às botas, seguidos do item na mão; posições vazias são nulas. */
    private ItemStack[] stacks() {
        ItemStack[] result = new ItemStack[showHeld.get() ? 5 : 4];
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return result;
        }
        for (int i = 0; i < 4; i++) {
            result[i] = mc.thePlayer.inventory.armorInventory[3 - i];
        }
        if (showHeld.get()) {
            result[4] = mc.thePlayer.getCurrentEquippedItem();
        }
        if (isEmpty(result) && isPreview()) {
            result[0] = new ItemStack(Items.diamond_helmet);
            result[1] = new ItemStack(Items.diamond_chestplate);
            result[2] = new ItemStack(Items.diamond_leggings);
            result[3] = new ItemStack(Items.diamond_boots);
            if (showHeld.get()) {
                result[4] = new ItemStack(Items.diamond_sword);
            }
        }
        return result;
    }

    private static boolean isEmpty(ItemStack[] stacks) {
        for (ItemStack stack : stacks) {
            if (stack != null) {
                return false;
            }
        }
        return true;
    }

    private boolean vertical() {
        return "Vertical".equals(layout.get());
    }

    private boolean showText() {
        return !"Oculta".equals(durability.get());
    }

    private String label(ItemStack stack) {
        if (stack.isItemStackDamageable() && stack.getMaxDamage() > 0) {
            int left = stack.getMaxDamage() - stack.getItemDamage();
            return "Percentual".equals(durability.get())
                    ? Math.round(left * 100.0F / stack.getMaxDamage()) + "%"
                    : Integer.toString(left);
        }
        return stack.stackSize > 1 ? Integer.toString(stack.stackSize) : "";
    }

    private int textWidth(FontRenderer font) {
        return showText() ? font.getStringWidth("0000") : 0;
    }

    private int cellWidth(FontRenderer font) {
        return Math.max(ICON, textWidth(font)) + 2;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int slots = showHeld.get() ? 5 : 4;
        if (vertical()) {
            return 2 * PADDING + ICON + (showText() ? PADDING + textWidth(font) : 0);
        }
        return 2 * PADDING + slots * cellWidth(font);
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        int slots = showHeld.get() ? 5 : 4;
        if (vertical()) {
            return 2 * PADDING + slots * ROW;
        }
        return 2 * PADDING + ICON + (showText() ? font.FONT_HEIGHT + 1 : 0);
    }

    @Override
    protected void drawContent(FontRenderer font) {
        ItemStack[] stacks = stacks();
        if (isEmpty(stacks)) {
            return;
        }
        box(0, 0, contentWidth(font), contentHeight(font));
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            if (stack == null) {
                continue;
            }
            String label = showText() ? label(stack) : "";
            if (vertical()) {
                int y = PADDING + i * ROW;
                icon(stack, PADDING, y + 1);
                text(font, label, 2 * PADDING + ICON, y + 5);
            } else {
                int cell = cellWidth(font);
                int x = PADDING + i * cell;
                icon(stack, x + (cell - ICON) / 2, PADDING);
                text(font, label, x + (cell - font.getStringWidth(label)) / 2, PADDING + ICON + 1);
            }
        }
    }

    private static void icon(ItemStack stack, int x, int y) {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.disableLighting();
        // Sem limpar a profundidade, o ícone apareceria sobre painéis desenhados depois.
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }
}
