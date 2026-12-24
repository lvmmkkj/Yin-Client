package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;

/** Corrida automática e agachar em alternância, com o estado escrito na tela. */
public class ToggleSneakSprint extends HudModule {

    private static final String BRACKETS = "[Texto]";
    private static final String PLAIN = "Só texto";
    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final BooleanSetting sprint = register(new BooleanSetting("Correr automaticamente", true));
    private final BooleanSetting sneak = register(new BooleanSetting("Agachar com um toque", false));
    private final BooleanSetting showText = register(new BooleanSetting("Mostrar texto na tela", true));
    private final ModeSetting format = register(new ModeSetting("Formato", BRACKETS, BRACKETS, PLAIN));
    private final StringSetting sprintText = register(
            new StringSetting("Texto correndo", "Correndo (alternado)", 40));
    private final StringSetting sneakText = register(
            new StringSetting("Texto agachado", "Agachado (alternado)", 40));
    private final StringSetting flyText = register(new StringSetting("Texto voando", "Voando", 40));

    private boolean sneaking;
    private boolean sprintForced;
    /** Muda ao renascer ou trocar de mundo. */
    private Entity player;

    public ToggleSneakSprint() {
        super("ToggleSneak / Sprint", "Corre e agacha sem segurar as teclas.", Category.PVP, 24, 54,
                Keyboard.KEY_V);
    }

    @Override
    public String getLegacyName() {
        return "ToggleSprint";
    }

    @Override
    protected void onKeyDown(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        if (sneak.get() && code == mc.gameSettings.keyBindSneak.getKeyCode()) {
            sneaking = !sneaking;
        }
    }

    @Override
    protected void onInput() {
        // O jogo solta a tecla quando o dedo sai dela; a alternância a mantém.
        holdSneak();
    }

    @Override
    protected void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (player != mc.thePlayer) {
            player = mc.thePlayer;
            releaseSneak();
        }
        if (!sneak.get()) {
            releaseSneak();
        }
        holdSneak();
        if (sprint.get() && mc.currentScreen == null) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), true);
            sprintForced = true;
        } else if (!sprint.get()) {
            releaseSprint();
        }
    }

    @Override
    protected void onDisable() {
        releaseSneak();
        releaseSprint();
    }

    private void holdSneak() {
        Minecraft mc = Minecraft.getMinecraft();
        if (sneaking && mc.currentScreen == null) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
        }
    }

    private void releaseSneak() {
        if (sneaking) {
            sneaking = false;
            restore(Minecraft.getMinecraft().gameSettings.keyBindSneak);
        }
    }

    private void releaseSprint() {
        if (sprintForced) {
            sprintForced = false;
            restore(Minecraft.getMinecraft().gameSettings.keyBindSprint);
        }
    }

    /** Devolve a tecla ao estado físico. Códigos negativos são botões do mouse. */
    private static void restore(KeyBinding binding) {
        int code = binding.getKeyCode();
        boolean held = false;
        if (code > 0 && Keyboard.isCreated()) {
            held = Keyboard.isKeyDown(code);
        } else if (code < 0 && Mouse.isCreated()) {
            held = Mouse.isButtonDown(code + 100);
        }
        KeyBinding.setKeyBindState(code, held);
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<String>();
        Minecraft mc = Minecraft.getMinecraft();
        if (isPreview()) {
            add(lines, sprintText);
            add(lines, sneakText);
            return lines;
        }
        if (!showText.get() || mc.thePlayer == null) {
            return lines;
        }
        if (mc.thePlayer.capabilities.isFlying) {
            add(lines, flyText);
        } else if (sneaking) {
            add(lines, sneakText);
        } else if (sprint.get()) {
            add(lines, sprintText);
        }
        return lines;
    }

    private void add(List<String> lines, StringSetting text) {
        if (!text.get().isEmpty()) {
            String value = TextFormat.colorize(text.get());
            lines.add(BRACKETS.equals(format.get()) ? "[" + value + "]" : value);
        }
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = 0;
        for (String line : lines()) {
            widest = Math.max(widest, font.getStringWidth(line));
        }
        return widest == 0 ? 0 : widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        int count = lines().size();
        return count == 0 ? 0 : count * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        List<String> lines = lines();
        if (lines.isEmpty()) {
            return;
        }
        box(0, 0, contentWidth(font), contentHeight(font));
        for (int i = 0; i < lines.size(); i++) {
            text(font, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }
}
