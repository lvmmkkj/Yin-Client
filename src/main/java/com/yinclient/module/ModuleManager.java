package com.yinclient.module;

import com.yinclient.setting.KeybindSetting;
import net.minecraft.entity.Entity;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/** Registro dos módulos e distribuição dos eventos para os que estão ativos. */
public class ModuleManager {

    private static final Logger LOGGER = LogManager.getLogger("YinClient");

    private final List<Module> modules = new ArrayList<Module>();
    private final List<Module> textModules = new ArrayList<Module>();
    private Runnable changeListener;
    private Consumer<Module> keyListener;

    /** Avisado quando um módulo é alternado pelo atalho. */
    public void setKeyListener(Consumer<Module> listener) {
        this.keyListener = listener;
    }

    public void register(Module module) {
        if (getByName(module.getName()) != null) {
            throw new IllegalArgumentException("Módulo duplicado: " + module.getName());
        }
        modules.add(module);
        if (module.changesText()) {
            textModules.add(module);
        }
        module.setChangeListener(changeListener);
    }

    public void setChangeListener(Runnable listener) {
        this.changeListener = listener;
        for (Module module : modules) {
            module.setChangeListener(listener);
        }
    }

    public List<Module> getModules() {
        return Collections.unmodifiableList(modules);
    }

    public List<Module> getByCategory(Category category) {
        List<Module> result = new ArrayList<Module>();
        for (Module module : modules) {
            if (module.getCategory() == category) {
                result.add(module);
            }
        }
        return result;
    }

    public Module getByName(String name) {
        for (Module module : modules) {
            if (module.getName().equalsIgnoreCase(name)) {
                return module;
            }
        }
        return null;
    }

    public void handleKey(int key) {
        if (key == KeybindSetting.NONE) {
            return;
        }
        for (Module module : modules) {
            if (module.getKeybind().get() == key) {
                module.toggle();
                LOGGER.info(module.getName() + (module.isEnabled() ? " ativado" : " desativado"));
                if (keyListener != null) {
                    keyListener.accept(module);
                }
            }
        }
    }

    public void tick() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onTick();
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void render2D(float partialTicks) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onRender2D(partialTicks);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void render3D(float partialTicks) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onRender3D(partialTicks);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void frame(boolean start) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onFrame(start);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void renderSelf(boolean start) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onRenderSelf(start);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    /** Chamado a cada texto desenhado ou medido, inclusive antes de os módulos serem registrados. */
    public String modifyText(String text) {
        String result = text;
        // Percurso por índice sobre os poucos módulos de texto: este é um caminho muito quente.
        for (int i = 0; i < textModules.size(); i++) {
            Module module = textModules.get(i);
            if (module.isEnabled()) {
                try {
                    result = module.modifyText(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public boolean showsOwnName() {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).isEnabled() && modules.get(i).showsOwnName()) {
                return true;
            }
        }
        return false;
    }

    public int chatBackground(int original) {
        int result = original;
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).isEnabled()) {
                result = modules.get(i).chatBackground(result);
            }
        }
        return result;
    }

    /** Chamado para cada entidade em cada quadro: percurso por índice, sem alocar. */
    public boolean rendersEntity(Entity entity, double distanceSq) {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).isEnabled() && !modules.get(i).rendersEntity(entity, distanceSq)) {
                return false;
            }
        }
        return true;
    }

    public boolean rendersTileEntity(TileEntity tile, double distanceSq) {
        for (int i = 0; i < modules.size(); i++) {
            if (modules.get(i).isEnabled() && !modules.get(i).rendersTileEntity(tile, distanceSq)) {
                return false;
            }
        }
        return true;
    }

    /** Para no primeiro módulo que usar a rolagem. */
    public boolean scroll(int direction) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.onScroll(direction)) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public void mouseClick(int button) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onMouseClick(button);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public float modifyFov(float fov) {
        float result = fov;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyFov(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public float modifyBaseFov(float fov) {
        float result = fov;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyBaseFov(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public float modifyFovEffects(EntityPlayer player, float fov) {
        float result = fov;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyFovEffects(player, result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    /** Chamado pelo desenho da lista do Tab. */
    public String tabSuffix(NetworkPlayerInfo info) {
        String result = "";
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result += module.tabSuffix(info);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public boolean tabPing(NetworkPlayerInfo info, String shownName, int columnWidth, int x, int y) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.onTabPing(info, shownName, columnWidth, x, y)) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public long modifySkyTime(long time) {
        long result = time;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifySkyTime(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public float modifyRainStrength(float strength) {
        float result = strength;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyRainStrength(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public float modifyThunderStrength(float strength) {
        float result = strength;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyThunderStrength(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public float modifyHurtShake(float degrees) {
        float result = degrees;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.modifyHurtShake(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    /** Para no primeiro módulo que substituir o contorno. */
    public boolean blockHighlight(MovingObjectPosition target, float partialTicks) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.onBlockHighlight(target, partialTicks)) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public boolean allowTextureAnimation() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (!module.allowTextureAnimation()) {
                        return false;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return true;
    }

    public boolean allowParticle(int visible) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (!module.allowParticle(visible)) {
                        return false;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return true;
    }

    public void beforeOptionsSave() {
        // Sem desativar em caso de falha: isso gravaria as opções de novo, no meio da gravação.
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onBeforeOptionsSave();
                } catch (RuntimeException e) {
                    LOGGER.error("Falha antes de salvar as opções: " + module.getName(), e);
                }
            }
        }
    }

    public void afterOptionsSave() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onAfterOptionsSave();
                } catch (RuntimeException e) {
                    LOGGER.error("Falha depois de salvar as opções: " + module.getName(), e);
                }
            }
        }
    }

    public void attack(Entity target) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onAttack(target);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public boolean crosshair(int screenWidth, int screenHeight) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.onCrosshair(screenWidth, screenHeight)) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public boolean hidesBossBar() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.hidesBossBar()) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public boolean hidesScoreboard() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.hidesScoreboard()) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public boolean hidesCameraBobbing() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.hidesCameraBobbing()) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    public boolean hidesWaterOverlay() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    if (module.hidesWaterOverlay()) {
                        return true;
                    }
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return false;
    }

    /** Negativo significa manter a névoa original. */
    public float waterFogDensity() {
        float result = -1;
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    result = module.waterFogDensity(result);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
        return result;
    }

    public void texturesReloaded() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onTexturesReloaded();
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void chat(String line) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onChat(line);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void keyDown(int code) {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onKeyDown(code);
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void input() {
        for (Module module : modules) {
            if (module.isEnabled()) {
                try {
                    module.onInput();
                } catch (RuntimeException e) {
                    disableAfterFailure(module, e);
                }
            }
        }
    }

    public void shutdown() {
        for (Module module : modules) {
            try {
                module.onShutdown();
            } catch (RuntimeException e) {
                LOGGER.error("Falha ao encerrar o módulo " + module.getName(), e);
            }
        }
    }

    private void disableAfterFailure(Module module, RuntimeException e) {
        LOGGER.error("Módulo " + module.getName() + " desativado após erro", e);
        module.setEnabled(false);
    }
}
