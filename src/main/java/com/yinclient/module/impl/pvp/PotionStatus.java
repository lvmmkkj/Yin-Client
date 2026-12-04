package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Efeitos ativos com nível e tempo restante. */
public class PotionStatus extends HudModule {

    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/container/inventory.png");
    private static final int PADDING = 3;
    private static final int ICON = 18;
    private static final int ROW = 22;

    private final BooleanSetting showIcons = register(new BooleanSetting("Ícones", true));
    private final Gui painter = new Gui();

    public PotionStatus() {
        super("PotionStatus", "Mostra os efeitos de poção e o tempo restante.", Category.PVP, 99, 38);
    }

    private List<PotionEffect> effects() {
        List<PotionEffect> result = new ArrayList<PotionEffect>();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            for (PotionEffect effect : mc.thePlayer.getActivePotionEffects()) {
                if (potion(effect) != null) {
                    result.add(effect);
                }
            }
        }
        if (result.isEmpty() && isPreview()) {
            result.add(new PotionEffect(Potion.moveSpeed.id, 1800, 1));
            result.add(new PotionEffect(Potion.damageBoost.id, 600, 0));
        }
        // Ordem fixa para as linhas não trocarem de lugar.
        Collections.sort(result, new Comparator<PotionEffect>() {
            @Override
            public int compare(PotionEffect a, PotionEffect b) {
                return a.getPotionID() - b.getPotionID();
            }
        });
        return result;
    }

    private static Potion potion(PotionEffect effect) {
        int id = effect.getPotionID();
        return id >= 0 && id < Potion.potionTypes.length ? Potion.potionTypes[id] : null;
    }

    private static String title(PotionEffect effect) {
        String name = I18n.format(potion(effect).getName());
        int level = effect.getAmplifier() + 1;
        if (level <= 1) {
            return name;
        }
        String key = "enchantment.level." + level;
        String numeral = I18n.format(key);
        return name + " " + (numeral.equals(key) ? Integer.toString(level) : numeral);
    }

    private int textLeft() {
        return showIcons.get() ? 2 * PADDING + ICON : PADDING + 1;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = 50;
        for (PotionEffect effect : effects()) {
            widest = Math.max(widest, Math.max(font.getStringWidth(title(effect)),
                    font.getStringWidth(Potion.getDurationString(effect))));
        }
        return textLeft() + widest + PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return 2 * PADDING + Math.max(1, effects().size()) * ROW - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        List<PotionEffect> effects = effects();
        if (effects.isEmpty()) {
            return;
        }
        box(0, 0, contentWidth(font), contentHeight(font));
        for (int i = 0; i < effects.size(); i++) {
            PotionEffect effect = effects.get(i);
            int y = PADDING + i * ROW;
            if (showIcons.get() && potion(effect).hasStatusIcon()) {
                icon(potion(effect).getStatusIconIndex(), PADDING, y + 1);
            }
            text(font, title(effect), textLeft(), y + 1);
            text(font, Potion.getDurationString(effect), textLeft(), y + 11);
        }
    }

    private void icon(int index, int x, int y) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1, 1, 1, getAlpha());
        Minecraft.getMinecraft().getTextureManager().bindTexture(ICONS);
        painter.drawTexturedModalRect(x, y, index % 8 * ICON, 198 + index / 8 * ICON, ICON, ICON);
        GlStateManager.color(1, 1, 1, 1);
    }
}
