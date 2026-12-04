package com.yinclient.module.impl.visual.cosmetics;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cosméticos desenhados sobre o modelo do jogador. Fica fora da lista de módulos: tem uma
 * aba própria no menu, e as escolhas são gravadas no perfil ativo.
 */
public class Cosmetics extends Module {

    private final Map<Slot, ModeSetting> choices = new EnumMap<Slot, ModeSetting>(Slot.class);
    private final Map<Slot, ColorSetting> colors = new EnumMap<Slot, ColorSetting>(Slot.class);
    private final ColorSetting capeDetail;
    private final NumberSetting wingSize;
    private final NumberSetting animation;

    private boolean previewing;
    private final Set<RenderPlayer> dressed = new HashSet<RenderPlayer>();

    public Cosmetics() {
        super("Cosmetics", "Capas, asas, acessórios e auras no seu personagem.", Category.VISUAL);
        // Os nomes das configurações antigas continuam, para os perfis salvos valerem.
        add(Slot.CAPE, "Capa", 4, "Cor da capa", 0xFF8B7BFF);
        capeDetail = register(new ColorSetting("Cor do desenho da capa", 0xFFF2F3F7));
        add(Slot.WINGS, "Asas", 0, "Cor das asas", 0xFFECEEF4);
        wingSize = register(
                new NumberSetting("Tamanho das asas (%)", 100, Loadout.MIN_WINGS, Loadout.MAX_WINGS, 10));
        add(Slot.HEAD, "Acessório", 0, "Cor do acessório", 0xFFF5C84C);
        add(Slot.FACE, "Rosto", 0, "Cor do rosto", 0xFF23252E);
        add(Slot.BODY, "Corpo", 0, "Cor do corpo", 0xFFC8474F);
        add(Slot.AURA, "Aura", 0, "Cor da aura", 0xFF7CE7FF);
        animation = register(new NumberSetting("Velocidade das animações (%)", 100, 0, 200, 10));
    }

    private void add(Slot slot, String name, int initial, String colorName, int color) {
        String[] options = slot.options();
        choices.put(slot, register(new ModeSetting(name, options[initial], options)));
        colors.put(slot, register(new ColorSetting(colorName, color)));
    }

    @Override
    public boolean isVisible() {
        return false;
    }

    public int selected(Slot slot) {
        return Math.max(0, choices.get(slot).getModes().indexOf(choices.get(slot).get()));
    }

    /** Veste um item; escolher algo liga os cosméticos. */
    public void select(Slot slot, int index) {
        choices.get(slot).set(slot.option(index));
        if (index != 0) {
            setEnabled(true);
        }
    }

    public void removeAll() {
        for (Slot slot : Slot.values()) {
            choices.get(slot).set(slot.option(0));
        }
    }

    public ColorSetting color(Slot slot) {
        return colors.get(slot);
    }

    /** Ajustes além da cor principal, próprios de cada lugar. */
    public List<Setting<?>> extras(Slot slot) {
        List<Setting<?>> result = new ArrayList<Setting<?>>();
        if (slot == Slot.CAPE) {
            result.add(capeDetail);
        } else if (slot == Slot.WINGS) {
            result.add(wingSize);
        }
        result.add(animation);
        return result;
    }

    private Loadout own() {
        Loadout loadout = new Loadout();
        for (Slot slot : Slot.values()) {
            loadout.wear(slot, selected(slot), colors.get(slot).current());
        }
        return loadout.capeDetail(capeDetail.current()).wingSize(wingSize.get().intValue());
    }

    private float animated(float age) {
        return age * animation.getFloat() / 100.0F;
    }

    private boolean wears(AbstractClientPlayer player) {
        // A prévia do menu mostra as escolhas mesmo com os cosméticos desligados.
        return player == Minecraft.getMinecraft().thePlayer && (previewing || isEnabled() && !player.isInvisible());
    }

    @Override
    protected void onTick() {
        attach();
    }

    @Override
    protected void onEnable() {
        attach();
    }

    /** Acrescenta uma única camada a cada modelo de jogador do jogo. */
    private void attach() {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager manager = mc == null ? null : mc.getRenderManager();
        if (manager == null) {
            return;
        }
        for (RenderPlayer renderer : manager.getSkinMap().values()) {
            if (dressed.add(renderer)) {
                renderer.addLayer(new Layer());
            }
        }
    }

    private final class Layer implements LayerRenderer<AbstractClientPlayer> {
        @Override
        public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                                  float partialTicks, float age, float headYaw, float headPitch, float scale) {
            if (wears(player)) {
                Loadout loadout = own();
                if (!loadout.isEmpty()) {
                    CosmeticRenderer.draw(loadout, player.isSneaking(), limbSwingAmount, headYaw, headPitch,
                            animated(age));
                }
            }
        }

        @Override
        public boolean shouldCombineTextures() {
            return false;
        }
    }

    /** Miniatura de um item, centrada no retângulo. Com índice zero, nada é desenhado. */
    public void drawThumbnail(Slot slot, int index, int x, int y, int width, int height) {
        if (index <= 0) {
            return;
        }
        Loadout loadout = new Loadout().wear(slot, index, colors.get(slot).current())
                .capeDetail(capeDetail.current());
        // Centro e tamanho do recorte do modelo, em pixels do modelo.
        float centerY;
        float spanX;
        float spanY;
        float turn = 0;
        switch (slot) {
            case CAPE:
                centerY = 8;
                spanX = 12;
                spanY = 18;
                break;
            case WINGS:
                centerY = 0;
                spanX = 40;
                spanY = 30;
                break;
            case HEAD:
                centerY = -9;
                spanX = 16;
                spanY = 17;
                turn = 155;
                break;
            case FACE:
                centerY = -4;
                spanX = 12;
                spanY = 11;
                turn = 165;
                break;
            case BODY:
                centerY = 6;
                spanX = 17;
                spanY = 17;
                int item = index;
                // Cachecol e gravata ficam na frente; o resto, nas costas.
                turn = item == 4 || item == 5 ? 160 : item == 6 ? 65 : 15;
                break;
            default:
                centerY = 7;
                spanX = 30;
                spanY = 36;
                break;
        }
        float unit = Math.min(width / spanX, height / spanY);
        float age = animated(System.currentTimeMillis() % 3600000 / 50.0F);
        GlStateManager.enableDepth();
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + width / 2.0F, y + height / 2.0F, 100);
        GlStateManager.scale(unit, unit, unit);
        GlStateManager.rotate(-10, 1, 0, 0);
        GlStateManager.rotate(turn, 0, 1, 0);
        GlStateManager.translate(0, -centerY, 0);
        GlStateManager.scale(16, 16, 16);
        try {
            CosmeticRenderer.showcase(slot, loadout, age);
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.disableLighting();
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.disableDepth();
        }
    }

    /**
     * Desenha o próprio jogador com os cosméticos, com os pés em (x, bottom).
     *
     * @return falso fora de um mundo, quando não há personagem para mostrar
     */
    public boolean drawModel(int x, int bottom, int size, float turn) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return false;
        }
        attach();
        previewing = true;
        try {
            model(mc, x, bottom, size, turn);
        } finally {
            previewing = false;
        }
        return true;
    }

    /** Desenha o próprio jogador girando, e devolve a rotação original em seguida. */
    private static void model(Minecraft mc, int x, int y, int size, float turn) {
        AbstractClientPlayer player = mc.thePlayer;
        float body = player.renderYawOffset;
        float previousBody = player.prevRenderYawOffset;
        float yaw = player.rotationYaw;
        float pitch = player.rotationPitch;
        float headYaw = player.rotationYawHead;
        float previousHead = player.prevRotationYawHead;
        player.renderYawOffset = player.prevRenderYawOffset = turn;
        player.rotationYaw = player.rotationYawHead = player.prevRotationYawHead = turn;
        player.rotationPitch = 0;
        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 50);
        GlStateManager.scale(-size, size, size);
        GlStateManager.rotate(180, 0, 0, 1);
        RenderHelper.enableStandardItemLighting();
        RenderManager manager = mc.getRenderManager();
        boolean hitboxes = manager.isDebugBoundingBox();
        manager.setDebugBoundingBox(false);
        manager.setPlayerViewY(180);
        manager.setRenderShadow(false);
        try {
            manager.renderEntityWithPosYaw(player, 0, 0, 0, 0, 1);
        } finally {
            manager.setRenderShadow(true);
            manager.setDebugBoundingBox(hitboxes);
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            GlStateManager.disableDepth();
            player.renderYawOffset = body;
            player.prevRenderYawOffset = previousBody;
            player.rotationYaw = yaw;
            player.rotationPitch = pitch;
            player.rotationYawHead = headYaw;
            player.prevRotationYawHead = previousHead;
        }
    }
}
