package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.module.Category;
import com.yinclient.module.hud.HudLayout;
import com.yinclient.module.hud.HudPosition;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Módulo com um elemento na tela, com posição, escala e aparência gravadas no perfil. */
public abstract class Hud extends YinModule {

    private static final String FILL = "Fundo";
    private static final String BORDER = "Borda";
    private static final String TEXT = "Texto";

    private boolean editing;
    private final NumberSetting positionX;
    private final NumberSetting positionY;
    private final NumberSetting scale = register(new NumberSetting("Escala", 0.8, 0.5, 3.0, 0.1));
    private final NumberSetting widthPercent = register(new NumberSetting("Largura (%)", 100, 100, 300, 5));
    private final ModeSetting alignment = register(
            new ModeSetting("Alinhamento", "Centro", "Centro", "Esquerda", "Direita"));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade (%)", 100, 10, 100, 5));
    private final ModeSetting style = register(new ModeSetting("Estilo", FILL, FILL, BORDER, TEXT));
    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final ColorSetting background = register(new ColorSetting("Cor do fundo", 0x66000000));
    private final ColorSetting borderColor = register(new ColorSetting("Cor da borda", 0x80FFFFFF));
    private final NumberSetting radius = register(new NumberSetting("Cantos arredondados", 2, 0, 8, 1));
    /** Largura natural do quadro que está sendo desenhado, e quanto a caixa sobra para os lados. */
    private int natural;
    private int extra;
    private final BooleanSetting shadow = register(new BooleanSetting("Sombra no texto", true));

    protected Hud(String name, Category category, double defaultX, double defaultY) {
        super(name, category);
        positionX = register(new NumberSetting("X (%)", defaultX, 0, 100, 0.01));
        positionY = register(new NumberSetting("Y (%)", defaultY, 0, 100, 0.01));
    }

    /** Quem ainda está no lugar de fábrica de uma versão anterior vai para o novo. */
    protected final void leave(double oldX, double oldY) {
        if (positionX.get() == oldX && positionY.get() == oldY) {
            positionX.reset();
            positionY.reset();
        }
    }

    /** No editor, elementos vazios mostram um exemplo. */
    public final void editing(boolean value) {
        editing = value;
    }

    protected final boolean editing() {
        return editing;
    }

    @Override
    public boolean listed(Setting<?> setting) {
        return setting != positionX && setting != positionY;
    }

    /** Largura do conteúdo sem a escala. */
    /** Falso para o elemento não aparecer no jogo, mesmo com o módulo ligado. */
    public boolean visibleInGame() {
        return true;
    }

    protected abstract int contentWidth(Canvas canvas);

    /** Altura do conteúdo sem a escala. */
    protected abstract int contentHeight(Canvas canvas);

    /** Desenha a partir de (0, 0). */
    protected abstract void drawContent(Canvas canvas);

    public final int width(Canvas canvas) {
        return (int) Math.ceil(stretched(contentWidth(canvas)) * drawnScale());
    }

    /** Aplica a largura escolhida a uma medida natural. */
    private int stretched(int width) {
        return Math.round(width * widthPercent.getFloat() / 100.0F);
    }

    public final int height(Canvas canvas) {
        return (int) Math.ceil(contentHeight(canvas) * drawnScale());
    }

    public final int x(Canvas canvas, int screenWidth) {
        return HudPosition.toPixels(positionX.get(), screenWidth, width(canvas));
    }

    public final int y(Canvas canvas, int screenHeight) {
        return HudPosition.toPixels(positionY.get(), screenHeight, height(canvas));
    }

    public final void moveTo(Canvas canvas, int x, int y, int screenWidth, int screenHeight) {
        positionX.set(HudPosition.toPercent(x, screenWidth, width(canvas)));
        positionY.set(HudPosition.toPercent(y, screenHeight, height(canvas)));
    }

    /** A tabela do HudArranger do 1.8.9, com os nomes daqui, na ordem em que os elementos são empilhados. */
    private static final Map<String, HudLayout.Zone> PLACES = new LinkedHashMap<>();

    static {
        put(HudLayout.Zone.LEFT, "Coordinates", "Waypoints", "World Info", "CPS Counter", "ToggleSneak / Sprint",
                "Keystrokes", "Mouse Strokes");
        put(HudLayout.Zone.RIGHT, "FPS Display", "Ping Display", "Session Timer", "Pack Display", "PotionStatus",
                "Spotify Integration", "Janela de chat 1", "Janela de chat 2", "Janela de chat 3",
                "Janela de chat 4", "Janela de chat 5", "Janela de chat 6");
        put(HudLayout.Zone.RIGHT_BOTTOM, "ArmorStatus", "Minimap");
        put(HudLayout.Zone.TOP, "Direction HUD", "Server Address", "Biome Display");
        put(HudLayout.Zone.LOW, "Combo Counter", "Reach Display", "Health Tags", "Cooldowns");
        put(HudLayout.Zone.FIXED, "Bossbar", "Scoreboard");
    }

    private static void put(HudLayout.Zone zone, String... names) {
        for (String name : names) {
            PLACES.put(name, zone);
        }
    }

    /**
     * Distribui os elementos ligados sem um cobrir o outro, com as mesmas regras e a mesma conta do 1.8.9
     * ({@link HudLayout}). O placar e a barra de chefe ficam onde estão.
     */
    public static void arrange(List<Hud> huds, Canvas canvas, int width, int height) {
        List<Hud> moved = new ArrayList<>();
        List<HudLayout.Item> items = new ArrayList<>();
        List<HudLayout.Item> fixed = new ArrayList<>();
        for (Map.Entry<String, HudLayout.Zone> place : PLACES.entrySet()) {
            for (Hud hud : huds) {
                if (!hud.isEnabled() || !hud.name().equals(place.getKey())) {
                    continue;
                }
                // Mede com o conteúdo de exemplo, para reservar lugar ao que ainda não apareceu.
                hud.editing(true);
                if (place.getValue() != HudLayout.Zone.FIXED) {
                    hud.scaleTo(1);
                }
                int wide = hud.width(canvas);
                int tall = hud.height(canvas);
                if (place.getValue() == HudLayout.Zone.FIXED) {
                    fixed.add(HudLayout.Item.fixed(hud.x(canvas, width), hud.y(canvas, height), wide, tall));
                } else if (wide > 0 && tall > 0) {
                    moved.add(hud);
                    items.add(new HudLayout.Item(place.getValue(), wide, tall));
                }
                hud.editing(false);
            }
        }
        List<HudLayout.Item> all = new ArrayList<>(items);
        all.addAll(fixed);
        HudLayout.gui = gui;
        double scale = HudLayout.arrange(all, width, height);
        for (int i = 0; i < moved.size(); i++) {
            Hud hud = moved.get(i);
            hud.editing(true);
            hud.scaleTo(scale);
            hud.moveTo(canvas, items.get(i).x, items.get(i).y, width, height);
            hud.editing(false);
        }
    }

    public final int scalePercent() {
        return (int) Math.round(scale.get() * 100);
    }

    /** Escala livre, para a alça de canto do editor; fica dentro dos limites da opção. */
    public final void scaleTo(double value) {
        scale.set(value);
    }

    /** A escala da interface do jogo, informada a cada quadro. */
    public static float gui;

    private double drawnScale() {
        return com.yinclient.module.hud.HudPosition.crisp(scale.get(), gui);
    }

    public final double scale() {
        return scale.get();
    }

    public final void adjustScale(int steps) {
        scale.set(scale.get() + steps * scale.getStep());
    }

    /** Chamado a cada quadro antes de desenhar, para quem se mexe sozinho. */
    protected void beforeDraw(Canvas canvas, int screenWidth, int screenHeight) {
    }

    public final void draw(Canvas canvas, int screenWidth, int screenHeight) {
        beforeDraw(canvas, screenWidth, screenHeight);
        natural = contentWidth(canvas);
        extra = stretched(natural) - natural;
        // Espaço à esquerda do conteúdo dentro da caixa alargada, como na 1.8.9.
        int inset = "Esquerda".equals(alignment.get()) ? 0 : "Direita".equals(alignment.get()) ? extra : extra / 2;
        canvas.push(x(canvas, screenWidth) + Math.round(inset * (float) drawnScale()), y(canvas, screenHeight),
                (float) drawnScale());
        try {
            drawContent(canvas);
        } finally {
            canvas.pop();
        }
    }

    protected final void box(Canvas canvas, int x, int y, int width, int height) {
        // A caixa principal acompanha a largura escolhida.
        if (x == 0 && width == natural && extra > 0) {
            x = -("Esquerda".equals(alignment.get()) ? 0 : "Direita".equals(alignment.get()) ? extra : extra / 2);
            width += extra;
        }
        if (FILL.equals(style.get())) {
            com.yinclient.moderno.ui.Shapes.rounded(canvas, x, y, width, height, radius.get().intValue(),
                    faded(background.current()));
        } else if (BORDER.equals(style.get())) {
            int line = faded(borderColor.current());
            canvas.fill(x + 1, y, width - 2, 1, line);
            canvas.fill(x + 1, y + height - 1, width - 2, 1, line);
            canvas.fill(x, y + 1, 1, height - 2, line);
            canvas.fill(x + width - 1, y + 1, 1, height - 2, line);
        }
    }

    /** Uma tecla apertada: cheia, com os mesmos cantos do fundo. */
    protected final void pressedBox(Canvas canvas, int x, int y, int width, int height, int argb) {
        int fill = faded(argb);
        canvas.fill(x + 1, y, width - 2, 1, fill);
        canvas.fill(x, y + 1, width, height - 2, fill);
        canvas.fill(x + 1, y + height - 1, width - 2, 1, fill);
    }

    protected final void fill(Canvas canvas, int x, int y, int width, int height, int argb) {
        canvas.fill(x, y, width, height, faded(argb));
    }

    protected final void text(Canvas canvas, String text, int x, int y) {
        canvas.text(text, x, y, faded(color.current()), shadow.get());
    }

    /** Texto do jogo, que mantém as próprias cores; a escolhida vale para o que não tem cor. */
    protected final void rich(Canvas canvas, Object text, int x, int y) {
        canvas.rich(text, x, y, faded(color.current()), shadow.get());
    }

    /** Texto centrado, reduzido quando não couber, para nunca ser cortado. */
    protected final void centered(Canvas canvas, String text, int x, int y, int width) {
        int wide = Math.max(1, canvas.textWidth(text));
        float shrink = Math.min(1.0F, (width - 2) / (float) wide);
        canvas.push(x + (width - wide * shrink) / 2.0F, y, shrink);
        text(canvas, text, 0, 0);
        canvas.pop();
    }

    protected final void centered(Canvas canvas, String text, int x, int y, int width, int argb) {
        int wide = Math.max(1, canvas.textWidth(text));
        float shrink = Math.min(1.0F, (width - 2) / (float) wide);
        canvas.push(x + (width - wide * shrink) / 2.0F, y, shrink);
        canvas.text(text, 0, 0, faded(argb), shadow.get());
        canvas.pop();
    }

    protected final int faded(int argb) {
        int alpha = (int) Math.round((argb >>> 24) * opacity.get() / 100.0);
        return argb & 0x00FFFFFF | Math.max(4, alpha) << 24;
    }
}
