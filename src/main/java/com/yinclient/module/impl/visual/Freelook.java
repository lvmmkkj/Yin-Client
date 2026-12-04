package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

/**
 * Olha ao redor em terceira pessoa sem mudar a direção do jogador. Durante o desenho do
 * quadro a rotação do jogador é a da câmera; antes de qualquer tick ela volta ao normal,
 * então movimento, mira e o que vai ao servidor não mudam.
 */
public class Freelook extends Module {

    private static final String HOLD = "Segurar";
    private static final String TOGGLE = "Alternar";
    private static final int THIRD_PERSON = 1;

    private final KeybindSetting key = register(new KeybindSetting("Tecla de freelook", Keyboard.KEY_LMENU));
    private final ModeSetting mode = register(new ModeSetting("Modo", HOLD, HOLD, TOGGLE));
    private final BooleanSetting invert = register(new BooleanSetting("Inverter vertical", false));

    private final LookAngles camera = new LookAngles();
    private final LookAngles real = new LookAngles();
    /** Câmera deste quadro, já com o giro do mouse, enquanto o modelo do jogador é desenhado. */
    private final LookAngles view = new LookAngles();
    private boolean active;
    private boolean toggled;
    private boolean swapped;
    private int previousView;

    public Freelook() {
        super("Freelook", "Olha ao redor sem virar o jogador. Alguns servidores proíbem.", Category.VISUAL);
    }

    @Override
    protected void onKeyDown(int code) {
        if (TOGGLE.equals(mode.get()) && code != KeybindSetting.NONE && code == key.get()) {
            toggled = !toggled;
        }
    }

    private boolean wanted() {
        Minecraft mc = Minecraft.getMinecraft();
        // Com uma tela aberta o recurso pausa: o inventário também desenha o jogador.
        if (mc.thePlayer == null || mc.getRenderViewEntity() != mc.thePlayer || mc.currentScreen != null) {
            return false;
        }
        if (TOGGLE.equals(mode.get())) {
            return toggled;
        }
        int code = key.get();
        return code != KeybindSetting.NONE && Keyboard.isCreated() && Display.isActive()
                && Keyboard.isKeyDown(code);
    }

    @Override
    protected void onFrame(boolean start) {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (player == null) {
            return;
        }
        if (start) {
            update(player);
            if (active) {
                real.read(player);
                camera.write(player);
                swapped = true;
            }
        } else if (swapped) {
            // O giro do mouse deste quadro caiu sobre os ângulos da câmera.
            float pitch = camera.pitch;
            camera.read(player);
            if (invert.get()) {
                camera.pitch = LookAngles.clamp(2 * pitch - camera.pitch);
            }
            camera.settle();
            real.write(player);
            swapped = false;
        }
    }

    /** O modelo do próprio jogador continua olhando para onde ele realmente olha. */
    @Override
    protected void onRenderSelf(boolean start) {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (!swapped || player == null) {
            return;
        }
        if (start) {
            view.read(player);
            real.write(player);
        } else {
            view.write(player);
        }
    }

    private void update(EntityPlayerSP player) {
        boolean wanted = wanted();
        if (wanted == active) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (wanted) {
            previousView = mc.gameSettings.thirdPersonView;
            mc.gameSettings.thirdPersonView = THIRD_PERSON;
            camera.read(player);
            camera.settle();
            active = true;
        } else {
            stop();
        }
    }

    private void stop() {
        Minecraft mc = Minecraft.getMinecraft();
        if (swapped && mc.thePlayer != null) {
            real.write(mc.thePlayer);
        }
        swapped = false;
        if (active) {
            active = false;
            mc.gameSettings.thirdPersonView = previousView;
            // Os pedaços visíveis foram calculados para a direção da câmera.
            if (mc.renderGlobal != null) {
                mc.renderGlobal.setDisplayListEntitiesDirty();
            }
        }
    }

    @Override
    protected void onDisable() {
        toggled = false;
        stop();
    }

    @Override
    protected void onShutdown() {
        stop();
    }
}
