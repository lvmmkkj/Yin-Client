package com.yinclient.module;

import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.Setting;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Base de todos os módulos. Os hooks podem ser chamados fora de um mundo
 * (por exemplo, ao carregar um perfil), então valide as referências do jogo.
 */
public abstract class Module {

    private static final Logger LOGGER = LogManager.getLogger("YinClient");

    private final String name;
    private final String description;
    private final Category category;
    private final KeybindSetting keybind;
    private final List<Setting<?>> settings = new ArrayList<Setting<?>>();
    private Runnable changeListener;
    private boolean enabled;

    protected Module(String name, String description, Category category) {
        this(name, description, category, KeybindSetting.NONE);
    }

    protected Module(String name, String description, Category category, int defaultKey) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.keybind = new KeybindSetting("Atalho", defaultKey);
        watch(keybind);
    }

    protected <S extends Setting<?>> S register(S setting) {
        settings.add(setting);
        Setting<?> any = setting;
        watch(any);
        return setting;
    }

    private <T> void watch(Setting<T> setting) {
        setting.addListener(new Consumer<T>() {
            @Override
            public void accept(T value) {
                notifyChanged();
            }
        });
    }

    /** Verdadeiro para um módulo que fica sempre ligado. */
    public boolean locked() {
        return false;
    }

    /** Falso para quem não ganha cartão no menu, mesmo visível no editor de HUD. */
    public boolean inMenu() {
        return true;
    }

    public final void setEnabled(boolean wanted) {
        boolean value = wanted || locked();
        if (enabled == value) {
            return;
        }
        enabled = value;
        try {
            if (value) {
                onEnable();
            } else {
                onDisable();
            }
        } catch (RuntimeException e) {
            enabled = false;
            LOGGER.error("Falha ao alterar o módulo " + name, e);
        }
        notifyChanged();
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    private void notifyChanged() {
        if (changeListener != null) {
            changeListener.run();
        }
    }

    void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    public String getName() {
        return name;
    }

    /** Nome usado em perfis antigos, ou {@code null}. */
    public String getLegacyName() {
        return null;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public KeybindSetting getKeybind() {
        return keybind;
    }

    /** Configurações próprias do módulo (o atalho fica em {@link #getKeybind()}). */
    /** Falso para uma opção guardada no perfil, mas que se muda em outra tela. */
    public boolean listed(Setting<?> setting) {
        return true;
    }

    public List<Setting<?>> getSettings() {
        return Collections.unmodifiableList(settings);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isVisible() {
        return true;
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    protected void onTick() {
    }

    protected void onRender2D(float partialTicks) {
    }

    protected void onRender3D(float partialTicks) {
    }

    /** Chamado a cada quadro; devolva o campo de visão desejado. */
    protected float modifyFov(float fov) {
        return fov;
    }

    /** Campo de visão escolhido pelo jogador, usado só na visão do mundo. */
    protected float modifyBaseFov(float fov) {
        return fov;
    }

    /** Multiplicador do jogo por correr, voar, usar o arco ou estar sob poções. */
    protected float modifyFovEffects(EntityPlayer player, float fov) {
        return fov;
    }

    /** Verdadeiro para o módulo vir ligado em perfis que ainda não o conhecem. */
    public boolean enabledByDefault() {
        return false;
    }

    /** Horário usado para desenhar o céu do mundo do cliente. */
    protected long modifySkyTime(long time) {
        return time;
    }

    /** Intensidade visual da chuva, de 0 a 1. */
    protected float modifyRainStrength(float strength) {
        return strength;
    }

    /** Intensidade visual da tempestade, de 0 a 1. */
    protected float modifyThunderStrength(float strength) {
        return strength;
    }

    /** Giro máximo, em graus, da câmera ao levar dano. */
    protected float modifyHurtShake(float degrees) {
        return degrees;
    }

    /** Contorno do bloco mirado; devolva true se desenhou o seu no lugar do original. */
    protected boolean onBlockHighlight(MovingObjectPosition target, float partialTicks) {
        return false;
    }

    /** Chamado antes de uma partícula nova entrar na tela, com a quantidade atual. */
    protected boolean allowParticle(int visible) {
        return true;
    }

    /** Chamado a cada tick de textura; falso pula a troca de quadro de água, lava e fogo. */
    protected boolean allowTextureAnimation() {
        return true;
    }

    /** O jogo vai gravar o options.txt. */
    protected void onBeforeOptionsSave() {
    }

    protected void onAfterOptionsSave() {
    }

    /** O jogador local golpeou uma entidade. */
    protected void onAttack(Entity target) {
    }

    /** Desenho da mira; devolva true se desenhou a sua no lugar da original. */
    protected boolean onCrosshair(int screenWidth, int screenHeight) {
        return false;
    }

    /** Verdadeiro para o jogo não desenhar a barra de chefe original. */
    protected boolean hidesBossBar() {
        return false;
    }

    /** Verdadeiro para o jogo não desenhar o placar lateral original. */
    protected boolean hidesScoreboard() {
        return false;
    }

    /** Verdadeiro para a câmera não balançar ao andar; a mão continua. */
    protected boolean hidesCameraBobbing() {
        return false;
    }

    /** Densidade da névoa debaixo d'água; negativa mantém a original. */
    protected float waterFogDensity(float density) {
        return density;
    }

    protected boolean hidesWaterOverlay() {
        return false;
    }

    /** O jogo montou um novo atlas de texturas. */
    protected void onTexturesReloaded() {
    }

    /** Linha recebida no chat, sem códigos de cor. */
    protected void onChat(String line) {
    }

    /** Tecla ou botão pressionado no jogo; botões do mouse chegam como {@code botão - 100}. */
    protected void onKeyDown(int code) {
    }

    /** Alguma tecla ou botão mudou de estado no jogo. */
    protected void onInput() {
    }

    /** Antes ({@code start}) e depois de cada quadro ser desenhado, com um mundo carregado. */
    protected void onFrame(boolean start) {
    }

    /** Antes ({@code start}) e depois de o próprio jogador ser desenhado no mundo. */
    protected void onRenderSelf(boolean start) {
    }

    /** Verdadeiro nos módulos que usam {@link #modifyText}, para os demais não pesarem em cada texto. */
    protected boolean changesText() {
        return false;
    }

    /** Verdadeiro para o jogo desenhar o seu próprio nome em terceira pessoa. */
    protected boolean showsOwnName() {
        return false;
    }

    /** Cor ARGB do fundo de uma linha do chat; 0 não desenha. */
    protected int chatBackground(int original) {
        return original;
    }

    /** Falso para não desenhar uma entidade decorativa distante. Nunca afeta colisão. */
    protected boolean rendersEntity(Entity entity, double distanceSq) {
        return true;
    }

    /** Falso para não desenhar um bloco decorativo distante. */
    protected boolean rendersTileEntity(TileEntity tile, double distanceSq) {
        return true;
    }

    /** Texto prestes a ser desenhado ou medido; devolva o mesmo objeto se não mudar. */
    protected String modifyText(String text) {
        return text;
    }

    /** Roda do mouse no jogo (1 para cima, -1 para baixo); devolva true para não trocar de item. */
    protected boolean onScroll(int direction) {
        return false;
    }

    /** Botão do mouse pressionado no jogo, sem nenhuma tela aberta. */
    protected void onMouseClick(int button) {
    }

    /** Espaço extra depois de um nome na lista do Tab, para desenhos próprios. */
    protected String tabSuffix(NetworkPlayerInfo info) {
        return "";
    }

    /**
     * Antes das barras de ping de uma linha do Tab; devolva true se desenhou outra coisa no lugar.
     *
     * @param shownName   nome como o jogo o desenha, já com os espaços extras
     * @param columnWidth largura da coluna que começa em {@code x}
     */
    protected boolean onTabPing(NetworkPlayerInfo info, String shownName, int columnWidth, int x, int y) {
        return false;
    }

    /** Limpeza ao fechar o jogo. Não altera o estado salvo no perfil. */
    protected void onShutdown() {
    }
}
