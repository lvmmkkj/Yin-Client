package com.yinclient.module.hud;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Screen;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Módulo com um elemento na tela. Posição, escala, opacidade, estilo e cor são
 * configurações comuns, portanto gravadas no perfil ativo.
 */
public abstract class HudModule extends Module {

    private static final String STYLE_FILL = "Fundo";
    private static final String STYLE_BORDER = "Borda";
    private static final String STYLE_TEXT = "Texto";
    private static final String CENTER = "Centro";
    private static final String LEFT = "Esquerda";
    private static final String RIGHT = "Direita";

    private final NumberSetting positionX;
    private final NumberSetting positionY;
    private final NumberSetting scale = register(new NumberSetting("Escala", 0.8, 0.5, 3.0, 0.1));
    private final NumberSetting widthPercent = register(new NumberSetting("Largura (%)", 100, 100, 300, 5));
    private final ModeSetting alignment = register(
            new ModeSetting("Alinhamento", CENTER, CENTER, LEFT, RIGHT));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade (%)", 100, 10, 100, 5));
    private final ModeSetting style = register(
            new ModeSetting("Estilo", STYLE_FILL, STYLE_FILL, STYLE_BORDER, STYLE_TEXT));
    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final ColorSetting background = register(new ColorSetting("Cor do fundo", 0x66000000));
    private final ColorSetting borderColor = register(new ColorSetting("Cor da borda", 0x80FFFFFF));
    private final NumberSetting radius = register(new NumberSetting("Cantos arredondados", 2, 0, 8, 1));
    private final BooleanSetting shadow = register(new BooleanSetting("Sombra no texto", true));
    /** Quantas configurações iniciais são comuns a todo elemento de HUD. */
    private final int commonCount;

    protected HudModule(String name, String description, Category category, double defaultX, double defaultY) {
        this(name, description, category, defaultX, defaultY, KeybindSetting.NONE);
    }

    protected HudModule(String name, String description, Category category, double defaultX, double defaultY,
                        int defaultKey) {
        super(name, description, category, defaultKey);
        positionX = register(new NumberSetting("X (%)", defaultX, 0, 100, 0.01));
        positionY = register(new NumberSetting("Y (%)", defaultY, 0, 100, 0.01));
        commonCount = getSettings().size();
    }

    /** Verdadeiro para aparência e posição, comuns a todos os elementos. */
    public boolean isCommonSetting(com.yinclient.setting.Setting<?> setting) {
        int index = getSettings().indexOf(setting);
        return index >= 0 && index < commonCount;
    }

    /** Largura do conteúdo sem a escala. */
    protected abstract int contentWidth(FontRenderer font);

    /** Altura do conteúdo sem a escala. */
    protected abstract int contentHeight(FontRenderer font);

    /** Desenha a partir de (0, 0); a posição e a escala já estão aplicadas. */
    protected abstract void drawContent(FontRenderer font);

    public int getWidth() {
        return (int) Math.ceil(outerWidth(Minecraft.getMinecraft().fontRendererObj) * drawnScale());
    }

    /**
     * Verdadeiro quando o próprio elemento redistribui o conteúdo na largura escolhida, e
     * {@link #contentWidth} já a inclui. Nos demais, só a caixa alarga.
     */
    protected boolean handlesWidth() {
        return false;
    }

    /** Aplica a largura escolhida a uma medida natural. */
    protected final int stretched(int natural) {
        return Math.round(natural * widthPercent.getFloat() / 100.0F);
    }

    private int outerWidth(FontRenderer font) {
        int content = contentWidth(font);
        return content <= 0 || handlesWidth() ? content : stretched(content);
    }

    /** Espaço à esquerda do conteúdo dentro de uma caixa alargada. */
    private int inset(FontRenderer font) {
        int extra = outerWidth(font) - contentWidth(font);
        return LEFT.equals(alignment.get()) ? 0 : RIGHT.equals(alignment.get()) ? extra : extra / 2;
    }

    public void adjustWidth(int steps) {
        widthPercent.set(widthPercent.get() + steps * widthPercent.getStep());
    }

    /** Ajusta a largura para o elemento ocupar {@code wanted} pixels, mantendo o canto no lugar. */
    public void resizeTo(int wanted, int screenWidth, int screenHeight) {
        int x = getX(screenWidth);
        int y = getY(screenHeight);
        double natural = getWidth() * 100.0 / widthPercent.get();
        if (natural > 0) {
            widthPercent.set(wanted * 100.0 / natural);
            moveTo(x, y, screenWidth, screenHeight);
        }
    }

    public int getHeight() {
        return (int) Math.ceil(contentHeight(Minecraft.getMinecraft().fontRendererObj) * drawnScale());
    }

    public int getX(int screenWidth) {
        return HudPosition.toPixels(positionX.get(), screenWidth, getWidth());
    }

    public int getY(int screenHeight) {
        return HudPosition.toPixels(positionY.get(), screenHeight, getHeight());
    }

    public void moveTo(int x, int y, int screenWidth, int screenHeight) {
        positionX.set(HudPosition.toPercent(x, screenWidth, getWidth()));
        positionY.set(HudPosition.toPercent(y, screenHeight, getHeight()));
    }

    public void setScale(double value) {
        scale.set(value);
    }

    public void adjustScale(int steps) {
        scale.set(scale.get() + steps * scale.getStep());
    }

    public int scalePercent() {
        return (int) Math.round(scale.get() * 100);
    }

    /** Quem ainda está no lugar de fábrica de uma versão anterior vai para o novo. */
    protected final void leave(double oldX, double oldY) {
        if (positionX.get() == oldX && positionY.get() == oldY) {
            resetPosition();
        }
    }

    /** Volta o elemento ao lugar de fábrica, sem mexer na aparência. */
    public void resetPosition() {
        positionX.reset();
        positionY.reset();
    }

    /** Volta aparência e posição ao padrão, sem alterar o atalho nem o estado. */
    public void resetSettings() {
        // As opções do módulo ficam: só o que é comum a todo elemento volta ao padrão.
        for (com.yinclient.setting.Setting<?> setting : getSettings().subList(0, commonCount)) {
            setting.reset();
        }
    }

    /** Copia a aparência (não a posição nem a escala) para outro elemento. */
    public void copyStyleTo(HudModule other) {
        Setting<?>[] from = {opacity, style, color, background, borderColor, radius, shadow};
        Setting<?>[] to = {other.opacity, other.style, other.color, other.background, other.borderColor,
                other.radius, other.shadow};
        for (int i = 0; i < from.length; i++) {
            to[i].fromJson(from[i].toJson());
        }
    }

    private double drawnScale() {
        return HudPosition.crisp(scale.get(), Screen.of(Minecraft.getMinecraft()).getScaleFactor());
    }

    public void draw(int screenWidth, int screenHeight) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        GlStateManager.pushMatrix();
        GlStateManager.translate(getX(screenWidth), getY(screenHeight), 0);
        GlStateManager.scale((float) drawnScale(), (float) drawnScale(), 1);
        GlStateManager.translate(inset(font), 0, 0);
        drawContent(font);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    @Override
    protected void onRender2D(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.showDebugInfo || mc.currentScreen instanceof HudPreview
                || mc.currentScreen instanceof HidesHud) {
            return;
        }
        ScaledResolution resolution = Screen.of(mc);
        int width = resolution.getScaledWidth();
        int height = resolution.getScaledHeight();
        // Com a lista do Tab aberta, os elementos do alto e do meio dão lugar a ela.
        if (mc.gameSettings.keyBindPlayerList.isKeyDown() && underPlayerList(width, height)) {
            return;
        }
        draw(width, height);
    }

    private boolean underPlayerList(int screenWidth, int screenHeight) {
        int left = getX(screenWidth);
        return getY(screenHeight) < screenHeight * 2 / 5 && left < screenWidth * 3 / 4
                && left + getWidth() > screenWidth / 4;
    }

    /** Fundo de uma caixa conforme o estilo escolhido. */
    protected void box(int x, int y, int width, int height) {
        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        // A caixa principal acompanha a largura escolhida.
        if (!handlesWidth() && x == 0 && width == contentWidth(font)) {
            x = -inset(font);
            width = outerWidth(font);
        }
        int corner = radius.get().intValue();
        if (STYLE_FILL.equals(style.get())) {
            RenderUtils.roundedRect(x, y, width, height, corner, faded(background.current()));
        } else if (STYLE_BORDER.equals(style.get())) {
            int soft = background.current();
            RenderUtils.roundedRect(x, y, width, height, corner,
                    faded(soft & 0x00FFFFFF | (soft >>> 24) / 2 << 24));
            RenderUtils.roundedBorder(x, y, width, height, corner, faded(borderColor.current()));
        }
    }

    /** Uma tecla apertada: cheia, com os mesmos cantos do fundo. */
    protected void pressedBox(int x, int y, int width, int height, int argb) {
        RenderUtils.roundedRect(x, y, width, height, radius.get().intValue(), faded(argb));
    }

    /** Fundo redondo conforme o estilo escolhido. */
    protected void disc(float centerX, float centerY, float size) {
        int soft = background.current();
        if (STYLE_FILL.equals(style.get())) {
            RenderUtils.circle(centerX, centerY, size, faded(soft));
        } else if (STYLE_BORDER.equals(style.get())) {
            RenderUtils.circle(centerX, centerY, size, faded(soft & 0x00FFFFFF | (soft >>> 24) / 2 << 24));
            RenderUtils.softRing(centerX, centerY, size - 0.5F, 0.6F, faded(borderColor.current()));
        }
    }

    protected void fill(int x, int y, int width, int height, int argb) {
        RenderUtils.rect(x, y, width, height, faded(argb));
    }

    protected void text(FontRenderer font, String text, int x, int y) {
        text(font, text, x, y, color.current());
    }

    protected void text(FontRenderer font, String text, int x, int y, int argb) {
        // Gui.drawRect desliga o blend, necessário para a transparência do texto.
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        font.drawString(text, x, y, faded(argb), shadow.get());
    }

    /** Cor escolhida nas configurações, já considerando o modo RGB. */
    protected int accentColor() {
        return color.current();
    }

    /** Opacidade escolhida, de 0 a 1, para texturas desenhadas pelo módulo. */
    protected float getAlpha() {
        return opacity.getFloat() / 100.0F;
    }

    private static boolean measuring;

    /** Enquanto verdadeiro, os elementos medem o conteúdo de exemplo. */
    static void setMeasuring(boolean value) {
        measuring = value;
    }

    /** Verdadeiro no editor, onde um elemento sem dados deve mostrar um exemplo. */
    protected static boolean isPreview() {
        return measuring || Minecraft.getMinecraft().currentScreen instanceof HudPreview;
    }

    /** A cor com a opacidade do elemento, para desenhos próprios. */
    protected final int faded(int argb) {
        int alpha = (int) Math.round((argb >>> 24) * opacity.get() / 100.0);
        // Abaixo de 4, o FontRenderer do 1.8 trata o texto como opaco.
        return argb & 0x00FFFFFF | Math.max(4, alpha) << 24;
    }
}
