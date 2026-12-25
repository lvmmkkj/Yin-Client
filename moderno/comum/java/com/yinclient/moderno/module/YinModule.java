package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.WorldPainter;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Base dos módulos das versões novas. */
public abstract class YinModule {

    private final String name;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();
    private Runnable changeListener;
    private boolean enabled;
    private final KeyWatch toggleEdge = new KeyWatch();
    private KeySetting shortcut;

    protected YinModule(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    /** Todo módulo do menu ganha uma tecla para ligar e desligar, como no 1.8.9. */
    final void addShortcut() {
        if (shortcut == null && !hidden()) {
            shortcut = register(new KeySetting("Atalho para ligar", KeySetting.NONE));
        }
    }

    /** A tecla que o módulo já traz, como na 1.8.9; "Restaurar" volta a ela. */
    final void defaultShortcut(int code) {
        int at = settings.indexOf(shortcut);
        shortcut = new KeySetting("Atalho para ligar", code);
        settings.set(at, shortcut);
    }

    /** A tecla de ligar e desligar, ou {@link KeySetting#NONE}. */
    public final int shortcutCode() {
        return shortcut == null ? KeySetting.NONE : shortcut.get();
    }

    /** Verdadeiro quando o atalho acabou de ligar ou desligar o módulo. */
    public final boolean pollShortcut(Platform platform) {
        if (shortcut == null || shortcut.get() == KeySetting.NONE || !toggleEdge.pressed(platform, shortcut.get())) {
            return false;
        }
        setEnabled(!enabled);
        return true;
    }

    protected final <S extends Setting<?>> S register(S setting) {
        settings.add(setting);
        return setting;
    }

    public final String name() {
        return name;
    }

    public final Category category() {
        return category;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    /** Verdadeiro para opções mostradas no menu; posições ficam só no editor. */
    public boolean listed(Setting<?> setting) {
        return true;
    }

    /** Verdadeiro para um módulo que não aparece nas listas, como a Aparência. */
    public boolean hidden() {
        return false;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /** Verdadeiro para um módulo que fica sempre ligado. */
    public boolean locked() {
        return false;
    }

    public final void setEnabled(boolean wanted) {
        boolean value = wanted || locked();
        if (enabled == value) {
            return;
        }
        enabled = value;
        if (!value) {
            disable();
        }
        if (changeListener != null) {
            changeListener.run();
        }
    }

    public final void onChange(Runnable listener) {
        changeListener = listener;
    }

    public final void resetSettings() {
        for (Setting<?> setting : settings) {
            setting.reset();
        }
    }

    protected void disable() {
    }

    /** @return falso para não desenhar este bloco com desenho próprio (baú, placa, cabeça). */
    public boolean rendersBlock(Object block, double[] box, double cameraX, double cameraY, double cameraZ) {
        return true;
    }

    /** Falso para não desenhar a entidade, vista de uma câmera no ponto dado. */
    public boolean rendersEntity(Object entity, double cameraX, double cameraY, double cameraZ) {
        return true;
    }

    /** @return falso para descartar o clique; 0 é o esquerdo, 1 o direito. */
    public boolean allowsClick(int button) {
        return true;
    }

    /** Falso para descartar uma partícula antes de ela entrar na tela. */
    public boolean allowsParticle() {
        return true;
    }

    /** O jogo vai gravar as opções: devolver as escolhas do jogador. */
    public void beforeOptionsSave() {
    }

    public void afterOptionsSave() {
    }

    /** Divisor do campo de visão neste quadro; 1 não muda nada. */
    public float fovDivisor() {
        return 1.0F;
    }

    /** Verdadeiro se o módulo usou a roda do mouse, que então não chega ao jogo. */
    public boolean scroll(int direction) {
        return false;
    }

    /** Verdadeiro se o movimento do mouse foi usado no lugar de virar o jogador. */
    public boolean turn(double x, double y) {
        return false;
    }

    /** Giro e inclinação da câmera, ou {@code null} para a do jogo. */
    public float[] cameraAngles() {
        return null;
    }

    /** Chamado quando o jogador golpeia uma entidade. */
    public void attack(Object target) {
    }

    /** Texto, com códigos de cor, que vai antes do nome do jogador sobre a cabeça; {@code null} sem nada. */
    public String nameTag(String name, java.util.UUID id) {
        return null;
    }

    /** Falso para as texturas animadas do jogo não avançarem neste tick. */
    public boolean allowsTextureAnimation() {
        return true;
    }

    /** Mensagem do chat do servidor, com as cores; verdadeiro para tirá-la do chat principal. */
    public boolean highlighted() {
        return false;
    }

    public boolean takes(String plain, String formatted) {
        return false;
    }

    /** A cor do fundo de uma linha do chat; {@code original} traz a transparência do jogo. */
    public int chatBackground(int original) {
        return original;
    }

    /** 0 deixa o vidro como está, 1 limpa o vidro comum e 2 também o colorido. */
    public int glassMode() {
        return 0;
    }

    /** Verdadeiro para a câmera não balançar ao andar (a mão continua balançando). */
    public boolean hidesCameraBobbing() {
        return false;
    }

    /** Verdadeiro para a textura sobre a tela debaixo d'água não ser desenhada. */
    public boolean hidesWaterOverlay() {
        return false;
    }

    /** Verdadeiro para o nome do próprio jogador aparecer em terceira pessoa. */
    public boolean showsOwnName() {
        return false;
    }

    /** Verdadeiro para a mira do jogo não ser desenhada. */
    public boolean hidesCrosshair() {
        return false;
    }

    /** Desenho sobre a tela que não é um elemento móvel. */
    public void overlay(Canvas canvas, int width, int height) {
    }

    /** Desenho dentro do mundo, uma vez por quadro. */
    public void world(WorldPainter painter, boolean outlineWanted) {
    }

    /** Verdadeiro para o contorno do jogo no bloco mirado não ser desenhado. */
    public boolean hidesBlockOutline() {
        return false;
    }

    /** Multiplicador do campo de visão no lugar do calculado pelo jogo. */
    public float fovModifier(float original) {
        return original;
    }

    /** Horário do dia que a tela mostra. */
    public long skyTime(long time) {
        return time;
    }

    public float rain(float strength) {
        return strength;
    }

    public float thunder(float strength) {
        return strength;
    }

    public boolean hidesScoreboard() {
        return false;
    }

    /** Verdadeiro quando o módulo substitui a lista de efeitos de poção do jogo. */
    public boolean hidesEffects() {
        return false;
    }

    public boolean hidesBossBar() {
        return false;
    }

    /** Verdadeiro quando o módulo mostra a tela inicial dele no lugar da do jogo. */
    public boolean replacesTitle() {
        return false;
    }

    /** Um aviso do servidor no chat, sem as cores. */
    public void chat(String line) {
    }

    /** Verdadeiro quando o módulo troca textos desenhados na tela. */
    public boolean changesText() {
        return false;
    }

    public String mask(String text) {
        return text;
    }

    /**
     * O jogador digitou no chat; chamado mesmo com o módulo desligado.
     *
     * @param message o texto, com a barra quando é um comando
     * @param own     verdadeiro quando foi o próprio client que enviou (AutoGG, AutoText)
     * @return verdadeiro para o texto não ir ao servidor de jogo
     */
    public boolean typed(String message, boolean own) {
        return false;
    }

    /** @return verdadeiro para um comando do próprio client, que não vai ao servidor. */
    public boolean command(String command) {
        return false;
    }

    /** O jogo está fechando. */
    public void shutdown() {
    }

    /** As peças que este módulo desenha sobre o jogador, ou {@code null}. */
    public com.yinclient.module.impl.visual.cosmetics.Recorder dress(boolean sneaking, float swing, float headYaw,
                                                                      float headPitch, float age) {
        return null;
    }

    /** Verdadeiro quando a capa da conta do próprio jogador deve sumir. */
    public boolean hidesCape() {
        return false;
    }

    /** A skin que este módulo veste no jogador, ou {@code null}. */
    public com.yinclient.skin.SkinLibrary.Look skin(String name, java.util.UUID id) {
        return null;
    }

    /** Verdadeiro quando o jogador tem um ícone ao lado do nome no Tab. */
    /** Texto a escrever depois do nome sobre a cabeça do ser vivo com esse número, ou {@code null}. */
    public String nameSuffix(int id) {
        return null;
    }

    /** Verdadeiro para trocar as barrinhas de ping do Tab pelo número em milissegundos. */
    public boolean tabPingNumbers() {
        return false;
    }

    public boolean hasTabIcon(String name, java.util.UUID id) {
        return false;
    }

    /** Desenha o ícone do jogador, 8x8, a partir de (x, y). */
    public void tabIcon(Canvas canvas, String name, java.util.UUID id, int x, int y) {
    }

    public void tick() {
    }

    /** Chamado a cada quadro, antes do desenho. */
    public void frame() {
    }
}
