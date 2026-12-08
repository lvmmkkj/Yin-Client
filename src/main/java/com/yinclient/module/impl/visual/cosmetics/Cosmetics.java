package com.yinclient.module.impl.visual.cosmetics;

import com.yinclient.render.PlayerPreview;
import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Cosméticos desenhados sobre o modelo do jogador. Fica fora da lista de módulos: tem uma
 * aba própria no menu, e as escolhas são gravadas no perfil ativo.
 */
public class Cosmetics extends Module {

    private final Map<Slot, ModeSetting> choices = new EnumMap<Slot, ModeSetting>(Slot.class);
    private final Map<Slot, ColorSetting> colors = new EnumMap<Slot, ColorSetting>(Slot.class);
    private final ColorSetting capeDetail;
    /** A capa da conta fica escondida mesmo sem capa do client, a não ser que se peça o contrário. */
    private final ModeSetting accountCape;
    private final NumberSetting wingSize;
    private final NumberSetting animation;
    private final Map<Slot, ModeSetting> effects = new EnumMap<Slot, ModeSetting>(Slot.class);
    private final Map<Slot, ModeSetting> styles = new EnumMap<Slot, ModeSetting>(Slot.class);
    private final Map<Slot, ColorSetting> seconds = new EnumMap<Slot, ColorSetting>(Slot.class);
    private final NumberSetting capeFlow;
    private final NumberSetting wingFlap;
    private final NumberSetting wingSpread;
    private final NumberSetting headSize;
    private final NumberSetting headLift;
    private final NumberSetting faceLift;
    private final NumberSetting bodySize;
    private final NumberSetting auraSize;
    private final NumberSetting auraSpeed;
    private final StringSetting capeImage;
    private final Random random = new Random();
    private CosmeticAccess access;
    private CapeImages images;

    private boolean previewing;
    private final Set<RenderPlayer> dressed = new HashSet<RenderPlayer>();

    public Cosmetics() {
        super("Cosmetics", "Capas, asas, acessórios e auras no seu personagem.", Category.VISUAL);
        // Os nomes das configurações antigas continuam, para os perfis salvos valerem.
        add(Slot.CAPE, "Capa", 4, "Cor da capa", 0xFF8B7BFF);
        capeDetail = register(new ColorSetting("Cor do desenho da capa", 0xFFF2F3F7));
        accountCape = register(new ModeSetting("Capa da Mojang", "Escondida", "Escondida", "Visível"));
        add(Slot.WINGS, "Asas", 0, "Cor das asas", 0xFFECEEF4);
        wingSize = register(
                new NumberSetting("Tamanho das asas (%)", 100, Loadout.MIN_WINGS, Loadout.MAX_WINGS, 10));
        add(Slot.HEAD, "Acessório", 0, "Cor do acessório", 0xFFF5C84C);
        add(Slot.FACE, "Rosto", 0, "Cor do rosto", 0xFF23252E);
        add(Slot.BODY, "Corpo", 0, "Cor do corpo", 0xFFC8474F);
        add(Slot.AURA, "Aura", 0, "Cor da aura", 0xFF7CE7FF);
        animation = register(new NumberSetting("Velocidade das animações (%)", 100, 0, 200, 10));
        capeFlow = register(new NumberSetting("Balanço da capa (%)", 100, 0, 150, 10));
        wingFlap = register(new NumberSetting("Batida das asas (%)", 100, 0, 250, 10));
        wingSpread = register(new NumberSetting("Abertura das asas (%)", 100, 50, 150, 10));
        headSize = register(new NumberSetting("Tamanho do acessório (%)", 100, 70, 150, 5));
        headLift = register(new NumberSetting("Altura do acessório", 0, -2, 4, 0.5));
        faceLift = register(new NumberSetting("Altura do item do rosto", 0, -2, 2, 0.5));
        bodySize = register(new NumberSetting("Tamanho do item do corpo (%)", 100, 70, 140, 5));
        auraSize = register(new NumberSetting("Tamanho da aura (%)", 100, 60, 160, 10));
        auraSpeed = register(new NumberSetting("Velocidade da aura (%)", 100, 20, 250, 10));
        for (Slot slot : Slot.values()) {
            String title = slot.title().toLowerCase(Locale.ROOT);
            effects.put(slot, register(new ModeSetting("Efeito da cor: " + title, ColorEffect.FIXED,
                    ColorEffect.FIXED, ColorEffect.PULSE, ColorEffect.TWO)));
            seconds.put(slot, register(new ColorSetting("Segunda cor: " + title, 0xFF4CD3F0)));
            if (slot != Slot.CAPE) {
                styles.put(slot, register(new ModeSetting("Estilo: " + title, Loadout.REAL, Loadout.REAL,
                        Loadout.PIXEL)));
            }
        }
        capeImage = register(new StringSetting("Imagem da capa", "", 120));
    }

    /** Liga as regras de uso, que dependem da pasta do jogo. */
    public void restrict(CosmeticAccess access) {
        this.access = access;
    }

    public CosmeticAccess access() {
        return access;
    }

    public boolean isSuspended() {
        return access != null && access.isSuspended();
    }

    public CapeImages images() {
        if (images == null) {
            images = new CapeImages(new File(Minecraft.getMinecraft().mcDataDir, "yinclient/capas"));
        }
        return images;
    }

    /** O arquivo escolhido para a capa, ou vazio para os desenhos do client. */
    public String capeImage() {
        return capeImage.get();
    }

    /** Veste uma imagem da pasta; só depois de as regras serem aceitas. */
    public void useImage(String name) {
        if (isSuspended() || access == null || !access.acceptedRules()) {
            return;
        }
        capeImage.set(name);
        if (selected(Slot.CAPE) == 0) {
            choices.get(Slot.CAPE).set(Slot.CAPE.option(1));
        }
        setEnabled(true);
    }

    /** Veste um conjunto pronto e liga os cosméticos. */
    public void wear(Outfit outfit) {
        if (isSuspended()) {
            return;
        }
        capeImage.set("");
        for (Slot slot : Slot.values()) {
            choices.get(slot).set(slot.option(outfit.item(slot)));
            if (outfit.item(slot) != 0) {
                colors.get(slot).setRainbow(false);
                colors.get(slot).set(outfit.color(slot));
                effects.get(slot).set(ColorEffect.FIXED);
            }
        }
        setEnabled(true);
    }

    /** Sorteia um item e uma cor para cada lugar; alguns ficam vazios. */
    public void shuffle() {
        if (isSuspended()) {
            return;
        }
        capeImage.set("");
        for (Slot slot : Slot.values()) {
            boolean empty = slot != Slot.CAPE && random.nextInt(100) < 35;
            choices.get(slot).set(slot.option(empty ? 0 : 1 + random.nextInt(slot.count() - 1)));
            colors.get(slot).setRainbow(false);
            colors.get(slot).set(0xFF000000 | java.awt.Color.HSBtoRGB(random.nextFloat(),
                    0.35F + 0.5F * random.nextFloat(), 0.75F + 0.25F * random.nextFloat()));
        }
        setEnabled(true);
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
        if (isSuspended()) {
            return;
        }
        if (slot == Slot.CAPE) {
            capeImage.set("");
        }
        choices.get(slot).set(slot.option(index));
        // Tirar a capa também precisa dos cosméticos ligados, para a da conta não voltar.
        if (index != 0 || slot == Slot.CAPE && hidesAccountCape()) {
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
        if (styles.containsKey(slot)) {
            result.add(styles.get(slot));
        }
        result.add(effects.get(slot));
        if (ColorEffect.TWO.equals(effects.get(slot).get())) {
            result.add(seconds.get(slot));
        }
        switch (slot) {
            case CAPE:
                result.add(accountCape);
                result.add(capeDetail);
                result.add(capeFlow);
                break;
            case WINGS:
                result.add(wingSize);
                result.add(wingSpread);
                result.add(wingFlap);
                break;
            case HEAD:
                result.add(headSize);
                result.add(headLift);
                break;
            case FACE:
                result.add(faceLift);
                break;
            case BODY:
                result.add(bodySize);
                break;
            default:
                result.add(auraSize);
                result.add(auraSpeed);
                break;
        }
        result.add(animation);
        return result;
    }

    /** Cor de um lugar neste instante, com o efeito escolhido. */
    private int tone(Slot slot) {
        return ColorEffect.apply(effects.get(slot).get(), colors.get(slot).current(), seconds.get(slot).current(),
                System.currentTimeMillis());
    }

    /** O estilo escolhido para o lugar; a capa não tem escolha. */
    private String style(Slot slot) {
        ModeSetting chosen = styles.get(slot);
        return chosen == null ? Loadout.REAL : chosen.get();
    }

    private Loadout own() {
        Loadout loadout = new Loadout();
        for (Slot slot : Slot.values()) {
            loadout.wear(slot, selected(slot), tone(slot)).style(slot, style(slot));
        }
        if (!capeImage.get().isEmpty() && access != null && access.acceptedRules()) {
            // Sem o arquivo, a capa volta ao desenho escolhido.
            loadout.capeTexture = images().texture(capeImage.get());
        }
        return tune(loadout.capeDetail(capeDetail.current()).wingSize(wingSize.get().intValue()));
    }

    private Loadout tune(Loadout loadout) {
        loadout.capeFlow = capeFlow.get().intValue();
        loadout.wingFlap = wingFlap.get().intValue();
        loadout.wingSpread = wingSpread.get().intValue();
        loadout.headSize = headSize.get().intValue();
        loadout.headLift = headLift.getFloat();
        loadout.faceLift = faceLift.getFloat();
        loadout.bodySize = bodySize.get().intValue();
        loadout.auraSize = auraSize.get().intValue();
        loadout.auraSpeed = auraSpeed.get().intValue();
        return loadout;
    }

    private float animated(float age) {
        return age * animation.getFloat() / 100.0F;
    }

    private boolean wears(AbstractClientPlayer player) {
        // A prévia do menu mostra as escolhas mesmo com os cosméticos desligados.
        return !isSuspended() && player == Minecraft.getMinecraft().thePlayer && (previewing || isEnabled() && !player.isInvisible());
    }

    /** Verdadeiro quando a capa da conta não deve aparecer: há uma do client, ou ela foi escondida. */
    public boolean replacesCape(AbstractClientPlayer player) {
        return wears(player) && (selected(Slot.CAPE) != 0 || hidesAccountCape());
    }

    private boolean hidesAccountCape() {
        return "Escondida".equals(accountCape.get());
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
        if (index <= 0 || isSuspended()) {
            return;
        }
        Loadout loadout = new Loadout().wear(slot, index, tone(slot)).style(slot, style(slot))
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
     * Desenha o próprio personagem com os cosméticos, com os pés em (x, bottom). Fora de um
     * mundo não há jogador, e o modelo com a skin dada ocupa o lugar.
     */
    public void drawModel(int x, int bottom, int size, float turn, ResourceLocation skin, boolean thin) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            final Loadout loadout = isSuspended() ? new Loadout() : own();
            final float age = animated(System.currentTimeMillis() % 3600000 / 50.0F);
            PlayerPreview.draw(skin, thin, x, bottom, size, turn, loadout.isEmpty() ? null
                    : () -> CosmeticRenderer.draw(loadout, false, 0, 0, 0, age));
            return;
        }
        attach();
        previewing = true;
        try {
            model(mc, x, bottom, size, turn);
        } finally {
            previewing = false;
        }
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
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.pushMatrix();
        // Longe o bastante do painel: asas e capa ficam atrás do corpo e eram cortadas por ele.
        GlStateManager.translate(x, y, 400);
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
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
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
