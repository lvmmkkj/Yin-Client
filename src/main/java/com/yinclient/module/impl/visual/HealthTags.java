package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;

import java.util.UUID;

/**
 * Vida de jogadores e mobs: corações sobre a cabeça e um aviso com o nome ao golpear.
 * Só aparece para quem está visível, nunca através de paredes.
 */
public class HealthTags extends HudModule {

    private static final String HEARTS = "Corações";
    private static final String HIT = "Aviso ao bater";
    private static final String BOTH = "Ambos";

    private static final int PADDING = 4;
    private static final int BAR_MIN_WIDTH = 90;
    private static final int MAX_HEARTS = 10;
    private static final int HEART_STEP = 8;
    /** Mesma escala que o jogo usa nos nomes sobre as cabeças. */
    private static final float WORLD_SCALE = 0.02666667F;

    private final ModeSetting display = register(new ModeSetting("Exibir", BOTH, BOTH, HEARTS, HIT));
    private final BooleanSetting mobs = register(new BooleanSetting("Incluir mobs", true));
    private final NumberSetting range = register(new NumberSetting("Alcance dos corações", 24, 8, 48, 4));
    private final NumberSetting hold = register(new NumberSetting("Duração do aviso (s)", 3, 1, 10, 1));

    private final BooleanSetting numbers = register(new BooleanSetting("Número de vida", true));
    private final BooleanSetting absorption = register(new BooleanSetting("Mostrar absorção", true));

    /** Guarda o identificador, não o objeto: o servidor pode recriar a entidade a qualquer momento. */
    private int targetId = -1;
    private UUID targetUuid;
    private long hitAt;

    public HealthTags() {
        super("Health Tags", "Vida e absorção sobre a cabeça ou ao bater.", Category.VISUAL, 50, 70);
    }

    private boolean accepts(Entity entity) {
        if (!(entity instanceof EntityLivingBase) || entity instanceof EntityArmorStand || entity.isInvisible()) {
            return false;
        }
        return mobs.get() || entity instanceof EntityPlayer;
    }

    @Override
    protected void onAttack(Entity entity) {
        if (accepts(entity)) {
            targetId = entity.getEntityId();
            targetUuid = entity.getUniqueID();
            hitAt = System.currentTimeMillis();
        }
    }

    @Override
    protected void onDisable() {
        targetId = -1;
        targetUuid = null;
    }

    /** A entidade atual do alvo no mundo, para a vida mostrada nunca ficar parada. */
    private EntityLivingBase target() {
        Minecraft mc = Minecraft.getMinecraft();
        if (targetId < 0 || mc.theWorld == null) {
            return null;
        }
        Entity entity = mc.theWorld.getEntityByID(targetId);
        if (entity instanceof EntityLivingBase && entity.getUniqueID().equals(targetUuid)) {
            return (EntityLivingBase) entity;
        }
        // Jogadores recriados voltam com outro número, mas com o mesmo identificador único.
        EntityPlayer player = mc.theWorld.getPlayerEntityByUUID(targetUuid);
        if (player != null) {
            targetId = player.getEntityId();
        }
        return player;
    }

    private boolean showsTarget() {
        if (HEARTS.equals(display.get()) || System.currentTimeMillis() - hitAt > hold.get().longValue() * 1000) {
            return false;
        }
        EntityLivingBase target = target();
        return target != null && !target.isInvisible();
    }

    private float extra(EntityLivingBase entity) {
        // O jogo só envia a absorção de jogadores.
        return absorption.get() && entity instanceof EntityPlayer ? entity.getAbsorptionAmount() : 0;
    }

    private String describe(float current, float max, float extra) {
        String text = HealthSource.number(current) + " / " + HealthSource.number(max) + " de vida";
        return extra > 0 ? text + " (+" + HealthSource.number(extra) + ")" : text;
    }

    private String name() {
        return showsTarget() ? target().getDisplayName().getFormattedText() : "Jogador de exemplo";
    }

    private String detail() {
        if (!showsTarget()) {
            return describe(14, 20, 4);
        }
        EntityLivingBase target = target();
        return describe(HealthSource.health(target), target.getMaxHealth(), extra(target));
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        if (!showsTarget() && !isPreview()) {
            return 0;
        }
        return Math.max(stretched(BAR_MIN_WIDTH),
                Math.max(font.getStringWidth(name()), font.getStringWidth(detail()))) + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return showsTarget() || isPreview() ? 2 * font.FONT_HEIGHT + 7 + 2 * PADDING : 0;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        if (!showsTarget() && !isPreview()) {
            return;
        }
        float fraction = 0.7F;
        if (showsTarget()) {
            EntityLivingBase target = target();
            fraction = Math.max(0, Math.min(1, HealthSource.health(target) / Math.max(1, target.getMaxHealth())));
        }
        int width = contentWidth(font);
        box(0, 0, width, contentHeight(font));
        text(font, name(), PADDING, PADDING);
        text(font, detail(), PADDING, PADDING + font.FONT_HEIGHT + 1);
        int y = PADDING + 2 * font.FONT_HEIGHT + 4;
        int bar = width - 2 * PADDING;
        fill(PADDING, y, bar, 3, 0x80000000);
        int color = fraction > 0.5F ? 0xFFE5636B : fraction > 0.25F ? 0xFFF2A65A : 0xFFF2D35C;
        fill(PADDING, y, Math.round(bar * fraction), 3, color);
    }

    @Override
    protected void onRender3D(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (HIT.equals(display.get()) || mc.theWorld == null || !(viewer instanceof EntityLivingBase)
                || mc.gameSettings.hideGUI) {
            return;
        }
        double cameraX = interpolate(viewer.lastTickPosX, viewer.posX, partialTicks);
        double cameraY = interpolate(viewer.lastTickPosY, viewer.posY, partialTicks);
        double cameraZ = interpolate(viewer.lastTickPosZ, viewer.posZ, partialTicks);
        double limit = range.get() * range.get();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (entity == viewer || !accepts(entity) || entity.getDistanceSqToEntity(viewer) > limit
                    || !((EntityLivingBase) viewer).canEntityBeSeen(entity)) {
                continue;
            }
            // Jogadores têm o nome logo acima da cabeça; os corações ficam acima dele.
            double lift = entity instanceof EntityPlayer ? 0.85 : 0.5;
            hearts((EntityLivingBase) entity,
                    interpolate(entity.lastTickPosX, entity.posX, partialTicks) - cameraX,
                    interpolate(entity.lastTickPosY, entity.posY, partialTicks) - cameraY + entity.height + lift,
                    interpolate(entity.lastTickPosZ, entity.posZ, partialTicks) - cameraZ);
        }
    }

    private void hearts(EntityLivingBase entity, double x, double y, double z) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager manager = mc.getRenderManager();
        float health = HealthSource.health(entity);
        float extra = extra(entity);
        float max = entity.getMaxHealth();
        if (health <= 0 || max <= 0) {
            return;
        }
        // Acima de 20 de vida, cada coração passa a valer uma fração maior do total.
        float shown = max <= 2 * MAX_HEARTS ? max : 2 * MAX_HEARTS;
        int halves = (int) Math.ceil(health / max * shown);
        int count = (int) Math.ceil(shown / 2);
        int left = -(count * HEART_STEP + 1) / 2;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(-manager.playerViewY, 0, 1, 0);
        GlStateManager.rotate(manager.playerViewX, 1, 0, 0);
        GlStateManager.scale(-WORLD_SCALE, -WORLD_SCALE, WORLD_SCALE);
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        // Sem gravar profundidade, o fundo e o preenchimento de um coração não disputam entre si.
        GlStateManager.depthMask(false);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(Gui.icons);
        Gui icons = new Gui();
        for (int i = 0; i < count; i++) {
            int heartX = left + i * HEART_STEP;
            icons.drawTexturedModalRect(heartX, 0, 16, 0, 9, 9);
            if (halves >= 2 * i + 2) {
                icons.drawTexturedModalRect(heartX, 0, 52, 0, 9, 9);
            } else if (halves == 2 * i + 1) {
                icons.drawTexturedModalRect(heartX, 0, 61, 0, 9, 9);
            }
        }
        // Absorção em corações dourados, numa fileira acima.
        int golden = Math.min(2 * MAX_HEARTS, (int) Math.ceil(extra));
        for (int i = 0; i < (golden + 1) / 2; i++) {
            int heartX = left + i * HEART_STEP;
            icons.drawTexturedModalRect(heartX, -10, 16, 0, 9, 9);
            icons.drawTexturedModalRect(heartX, -10, golden >= 2 * i + 2 ? 160 : 169, 0, 9, 9);
        }
        if (numbers.get()) {
            String text = HealthSource.number(health) + (extra > 0 ? " +" + HealthSource.number(extra) : "");
            mc.fontRendererObj.drawString(text, -mc.fontRendererObj.getStringWidth(text) / 2, golden > 0 ? -20 : -10,
                    0xFFFFFFFF);
        }
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static double interpolate(double previous, double current, float partialTicks) {
        return previous + (current - previous) * partialTicks;
    }
}
