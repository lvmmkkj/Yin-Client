package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.ClickTracker;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

/** Teclas de movimento e botões do mouse, destacados enquanto pressionados. */
public class Keystrokes extends HudModule {

    private static final int KEY = 20;
    private static final int GAP = 2;
    private static final int WIDTH = 3 * KEY + 2 * GAP;
    private static final int MOUSE_HEIGHT = 22;
    private static final int SPACE_HEIGHT = 10;

    private final BooleanSetting showMouse = register(new BooleanSetting("Mouse", true));
    private final BooleanSetting showCps = register(new BooleanSetting("CPS no mouse", true));
    private final BooleanSetting showSpace = register(new BooleanSetting("Espaço", true));
    private final ColorSetting pressedColor = register(new ColorSetting("Cor ao pressionar", 0xB06C8CFF));
    private final StringSetting textLeft = register(new StringSetting("Texto botão esquerdo", "LMB", 16));
    private final StringSetting textRight = register(new StringSetting("Texto botão direito", "RMB", 16));
    private final StringSetting textCps = register(new StringSetting("Texto do CPS", "CPS", 16));
    private final StringSetting textSpace = register(new StringSetting("Texto do espaço", "", 16));
    private final ClickTracker left = new ClickTracker();
    private final ClickTracker right = new ClickTracker();

    public Keystrokes() {
        super("Keystrokes", "Mostra as teclas e os botões pressionados.", Category.PVP, 1, 47);
    }

    @Override
    protected void onMouseClick(int button) {
        if (button == 0) {
            left.click();
        } else if (button == 1) {
            right.click();
        }
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return 3 * keyWidth() + 2 * GAP;
    }

    private int keyWidth() {
        return (stretched(WIDTH) - 2 * GAP) / 3;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        int height = 2 * KEY + GAP;
        if (showMouse.get()) {
            height += GAP + MOUSE_HEIGHT;
        }
        if (showSpace.get()) {
            height += GAP + SPACE_HEIGHT;
        }
        return height;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        GameSettings keys = Minecraft.getMinecraft().gameSettings;
        int step = KEY + GAP;
        int column = keyWidth() + GAP;
        int width = contentWidth(font);
        int mouseWidth = (width - GAP) / 2;
        key(font, keys.keyBindForward, column, 0);
        key(font, keys.keyBindLeft, 0, step);
        key(font, keys.keyBindBack, column, step);
        key(font, keys.keyBindRight, 2 * column, step);

        int y = 2 * step;
        if (showMouse.get()) {
            mouse(font, TextFormat.colorize(textLeft.get()), left, keys.keyBindAttack, 0, y, mouseWidth);
            mouse(font, TextFormat.colorize(textRight.get()), right, keys.keyBindUseItem, mouseWidth + GAP, y, mouseWidth);
            y += MOUSE_HEIGHT + GAP;
        }
        if (showSpace.get()) {
            cell(0, y, width, SPACE_HEIGHT, keys.keyBindJump.isKeyDown());
            if (textSpace.get().isEmpty()) {
                fill(width / 4, y + SPACE_HEIGHT / 2, width / 2, 1, 0xFFFFFFFF);
            } else {
                centered(font, TextFormat.colorize(textSpace.get()), 0, y + 1, width);
            }
        }
    }

    private void key(FontRenderer font, KeyBinding binding, int x, int y) {
        cell(x, y, keyWidth(), KEY, binding.isKeyDown());
        centered(font, GameSettings.getKeyDisplayString(binding.getKeyCode()), x, y + 6, keyWidth());
    }

    private void mouse(FontRenderer font, String label, ClickTracker clicks, KeyBinding binding, int x, int y,
                       int width) {
        cell(x, y, width, MOUSE_HEIGHT, binding.isKeyDown());
        if (showCps.get()) {
            centered(font, label, x, y + 3, width);
            centered(font, rate(textCps.get(), clicks.perSecond()), x, y + 12, width);
        } else {
            centered(font, label, x, y + 7, width);
        }
    }

    private static String rate(String text, int perSecond) {
        String shown = TextFormat.colorize(text);
        if (shown.contains(TextFormat.PLACEHOLDER)) {
            return shown.replace(TextFormat.PLACEHOLDER, Integer.toString(perSecond));
        }
        return shown.isEmpty() ? Integer.toString(perSecond) : perSecond + " " + shown;
    }

    private void cell(int x, int y, int width, int height, boolean pressed) {
        if (pressed) {
            pressedBox(x, y, width, height, pressedColor.current());
        } else {
            box(x, y, width, height);
        }
    }

    /** Nomes longos de teclas remapeadas são reduzidos para caber, sem cortes. */
    private void centered(FontRenderer font, String label, int x, int y, int width) {
        int textWidth = Math.max(1, font.getStringWidth(label));
        float shrink = Math.min(1.0F, (width - 2) / (float) textWidth);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + (width - textWidth * shrink) / 2.0F, y, 0);
        GlStateManager.scale(shrink, shrink, 1);
        text(font, label, 0, 0);
        GlStateManager.popMatrix();
    }
}
