package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/**
 * Vida de jogadores e mobs: corações ao lado do nome sobre a cabeça e um aviso com o nome ao golpear,
 * como o Health Tags do 1.8.9. O nome sobre a cabeça já some atrás de paredes como no jogo.
 */
final class HealthTags extends Hud {

    private static final String HEARTS = "Corações";
    private static final String HIT = "Aviso ao bater";
    private static final String BOTH = "Ambos";
    private static final int PADDING = 4;
    private static final int BAR_MIN_WIDTH = 90;
    private static final int MAX_HEARTS = 10;
    /** Caracteres da fonte do client com os corações: cheio, meio, vazio e os dourados da absorção. */
    private static final char HEART_FULL = '\ue010';
    private static final char HEART_HALF = '\ue011';
    private static final char HEART_EMPTY = '\ue012';
    private static final char HEART_GOLD = '\ue013';
    private static final char HEART_GOLD_HALF = '\ue014';
    private static final Scene.Health SAMPLE = new Scene.Health("Jogador de exemplo", true, 14, 20, 4);

    private final ModeSetting display = register(new ModeSetting("Exibir", BOTH, BOTH, HEARTS, HIT));
    private final BooleanSetting mobs = register(new BooleanSetting("Incluir mobs", true));
    private final NumberSetting hold = register(new NumberSetting("Duração do aviso (s)", 3, 1, 10, 1));
    private final BooleanSetting numbers = register(new BooleanSetting("Número de vida", true));
    private final BooleanSetting absorption = register(new BooleanSetting("Mostrar absorção", true));

    private final NumberSetting range = register(new NumberSetting("Alcance dos corações", 24, 8, 48, 4));
    private final Platform platform;
    private int targetId = -1;
    private long hitAt;

    HealthTags(Platform platform) {
        super("Health Tags", Category.VISUAL, 50, 36);
        this.platform = platform;
    }

    @Override
    public void attack(Object target) {
        int id = platform.livingId(target);
        Scene.Health health = id < 0 ? null : platform.health(id);
        if (health != null && (mobs.get() || health.player)) {
            targetId = id;
            hitAt = System.currentTimeMillis();
        }
    }

    @Override
    protected void disable() {
        targetId = -1;
    }

    @Override
    public String nameSuffix(int id) {
        if (HIT.equals(display.get())) {
            return null;
        }
        Scene.Health health = platform.health(id);
        if (health == null || health.distance > range.get().floatValue()) {
            return null;
        }
        // Corações próprios do Yin (fonte do client), como os desenhados sobre a cabeça no 1.8.9.
        StringBuilder text = new StringBuilder(" ");
        float max = Math.max(1, health.max);
        int hearts = Math.min(MAX_HEARTS, Math.max(1, (int) Math.ceil(max / 2)));
        int halves = Math.round(health.current / max * hearts * 2);
        for (int i = 0; i < hearts; i++) {
            int left = halves - 2 * i;
            text.append(left >= 2 ? HEART_FULL : left == 1 ? HEART_HALF : HEART_EMPTY);
        }
        if (absorption.get() && health.absorption > 0) {
            int gold = Math.min(MAX_HEARTS * 2, Math.round(health.absorption));
            for (int i = 0; i < gold / 2; i++) {
                text.append(HEART_GOLD);
            }
            if (gold % 2 == 1) {
                text.append(HEART_GOLD_HALF);
            }
        }
        if (numbers.get()) {
            text.append(" §c").append(number(health.current));
            if (absorption.get() && health.absorption > 0) {
                text.append(" §6+").append(number(health.absorption));
            }
        }
        return text.toString();
    }

    /** O alvo do último golpe, enquanto o aviso ainda vale. */
    private Scene.Health target() {
        if (HEARTS.equals(display.get()) || targetId < 0
                || System.currentTimeMillis() - hitAt > hold.get().longValue() * 1000) {
            return null;
        }
        return platform.health(targetId);
    }

    private Scene.Health shown() {
        Scene.Health target = target();
        return target == null && editing() ? SAMPLE : target;
    }

    private static String number(float value) {
        float rounded = Math.round(value * 10) / 10F;
        return rounded == (int) rounded ? Integer.toString((int) rounded) : Float.toString(rounded);
    }

    private String detail(Scene.Health health) {
        String text = number(health.current) + " / " + number(health.max) + " de vida";
        float extra = absorption.get() ? health.absorption : 0;
        return extra > 0 ? text + " (+" + number(extra) + ")" : text;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        Scene.Health health = shown();
        if (health == null) {
            return 0;
        }
        return Math.max(BAR_MIN_WIDTH, Math.max(canvas.textWidth(health.name), canvas.textWidth(detail(health))))
                + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return shown() == null ? 0 : 2 * Canvas.FONT_HEIGHT + 7 + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        Scene.Health health = shown();
        if (health == null) {
            return;
        }
        float fraction = Math.max(0, Math.min(1, health.current / Math.max(1, health.max)));
        int width = contentWidth(canvas);
        box(canvas, 0, 0, width, contentHeight(canvas));
        text(canvas, health.name, PADDING, PADDING);
        text(canvas, detail(health), PADDING, PADDING + Canvas.FONT_HEIGHT + 1);
        int y = PADDING + 2 * Canvas.FONT_HEIGHT + 4;
        int bar = width - 2 * PADDING;
        fill(canvas, PADDING, y, bar, 3, 0x80000000);
        int color = fraction > 0.5F ? 0xFFE5636B : fraction > 0.25F ? 0xFFF2A65A : 0xFFF2D35C;
        fill(canvas, PADDING, y, Math.round(bar * fraction), 3, color);
    }
}
