package com.yinclient.moderno.core;

import com.yinclient.moderno.module.YinModule;

/** Ponte entre os mixins e os módulos. Antes de o client iniciar, o jogo segue igual. */
public final class Hooks {

    private static YinCore core;
    private static boolean saving;
    /** Letras com filtro suave (a fonte do Yin é reduzida nos menus); vale para as texturas criadas depois. */

    private Hooks() {
    }

    /**
     * Fora de um mundo o jogo prende os menus em 60 quadros por segundo, e em monitores rápidos eles
     * pareciam travados: vale o limite escolhido nas opções.
     */
    public static int menuFps(int limit) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (limit != 60 || mc == null || mc.level != null || mc.options == null) {
            return limit;
        }
        return Math.max(limit, mc.options.framerateLimit().get());
    }

    /** Só baús, placas e cabeças entram na conta, como no 1.8.9. */
    public static boolean drawsBlock(net.minecraft.world.level.block.entity.BlockEntity block) {
        net.minecraft.world.entity.player.Player player = net.minecraft.client.Minecraft.getInstance().player;
        if (core == null || player == null || !(block instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                || block instanceof net.minecraft.world.level.block.entity.EnderChestBlockEntity
                || block instanceof net.minecraft.world.level.block.entity.SignBlockEntity
                || block instanceof net.minecraft.world.level.block.entity.SkullBlockEntity)) {
            return true;
        }
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
        net.minecraft.core.BlockPos at = block.getBlockPos();
        double[] box = {at.getX(), at.getY(), at.getZ(), at.getX() + 1, at.getY() + 1, at.getZ() + 1};
        for (YinModule module : core.modules()) {
            if (module.isEnabled() && !module.rendersBlock(block, box, eye.x, eye.y, eye.z)) {
                return false;
            }
        }
        return true;
    }

    public static void openMenu() {
        if (core != null) {
            core.openMenu();
        }
    }

    public static String[] pauseLabels() {
        return core == null ? new String[0] : core.pauseLabels();
    }

    public static void openPause(int button) {
        if (core != null) {
            core.openPause(button);
        }
    }

    /** Telas do client que escondem o HUD avisam a cada quadro. */
    public static void menuDrawn() {
        if (core != null) {
            core.menuDrawn();
        }
    }

    static void attach(YinCore attached) {
        core = attached;
        entityDeciders = null;
        particleDeciders = null;
    }

    /**
     * Fundo animado do client no lugar do panorama (ou da terra) nas telas do jogo fora de um mundo, como a de
     * mundos e a de servidores. Falso antes de o client iniciar: o jogo desenha o dele.
     */
    public static boolean menuBackground(Canvas canvas, int width, int height) {
        if (core == null) {
            return false;
        }
        com.yinclient.moderno.ui.MenuBackground.draw(core.platform(), canvas, width, height, -9999, -9999);
        return true;
    }

    public static boolean menuBackgroundOn() {
        return core != null;
    }

    /** Verdadeiro enquanto o jogo grava as opções. */
    public static boolean saving() {
        return saving;
    }

    /** Só os módulos que mudam essa escolha, para o laço por entidade e por partícula ficar curto. */
    private static YinModule[] entityDeciders;
    private static YinModule[] particleDeciders;

    private static YinModule[] overriding(String method, Class<?>... parameters) {
        java.util.List<YinModule> found = new java.util.ArrayList<>();
        for (YinModule module : core.modules()) {
            try {
                if (module.getClass().getMethod(method, parameters).getDeclaringClass() != YinModule.class) {
                    found.add(module);
                }
            } catch (NoSuchMethodException e) {
                found.add(module);
            }
        }
        return found.toArray(new YinModule[0]);
    }

    public static boolean draws(Object entity, double cameraX, double cameraY, double cameraZ) {
        if (core != null) {
            if (entityDeciders == null) {
                entityDeciders = overriding("rendersEntity", Object.class, double.class, double.class, double.class);
            }
            for (YinModule module : entityDeciders) {
                if (module.isEnabled() && !module.rendersEntity(entity, cameraX, cameraY, cameraZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Verdadeiro quando o nome do jogador no Tab precisa abrir espaço para um ícone. */
    public static boolean tabRoom(Object info) {
        if (core != null) {
            String name = core.platform().profileName(info);
            java.util.UUID id = core.platform().profileId(info);
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hasTabIcon(name, id)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Verdadeiro quando o Tab mostra o ping em números no lugar das barrinhas. */
    public static boolean tabPingNumbers() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.tabPingNumbers()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Desenha o ping em números alinhado à direita da coluna; verdadeiro se desenhou. */
    public static boolean tabPing(Canvas canvas, int latency, int width, int x, int y) {
        if (!tabPingNumbers()) {
            return false;
        }
        String text = latency < 0 || latency > 9999 ? "?" : Integer.toString(latency);
        int color = latency < 0 ? 0xFFA0A0B0 : latency < 100 ? 0xFF5CE08A : latency < 200 ? 0xFFF5C84C : 0xFFE5484D;
        canvas.text(text, x + width - 1 - canvas.textWidth(text), y, color, true);
        return true;
    }

    public static void tabIcon(Canvas canvas, Object info, int x, int y) {
        if (core != null) {
            String name = core.platform().profileName(info);
            java.util.UUID id = core.platform().profileId(info);
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hasTabIcon(name, id)) {
                    module.tabIcon(canvas, name, id, x, y);
                    return;
                }
            }
        }
    }

    /** As peças de cosméticos a desenhar no jogador, ou {@code null} se não há. */
    public static com.yinclient.module.impl.visual.cosmetics.Recorder dress(boolean sneaking, float swing,
                                                                             float headYaw, float headPitch,
                                                                             float age) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    com.yinclient.module.impl.visual.cosmetics.Recorder pieces =
                            module.dress(sneaking, swing, headYaw, headPitch, age);
                    if (pieces != null && !pieces.isEmpty()) {
                        return pieces;
                    }
                }
            }
        }
        return null;
    }

    /** Verdadeiro quando este é o próprio jogador e a capa da conta está escondida. */
    public static boolean hidesCape(Object info) {
        if (core != null) {
            String name = core.platform().profileName(info);
            if (name != null && name.equals(core.platform().nickname())) {
                for (YinModule module : core.modules()) {
                    if (module.isEnabled() && module.hidesCape()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A skin que o client veste neste jogador, ou {@code null} para a do jogo. */
    public static com.yinclient.skin.SkinLibrary.Look skin(Object info) {
        if (rawSkin) {
            return null;
        }
        if (core != null) {
            String name = core.platform().profileName(info);
            java.util.UUID id = core.platform().profileId(info);
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    com.yinclient.skin.SkinLibrary.Look look = module.skin(name, id);
                    if (look != null) {
                        return look;
                    }
                }
            }
        }
        return null;
    }

    public static boolean allowsParticle() {
        if (core != null) {
            if (particleDeciders == null) {
                particleDeciders = overriding("allowsParticle");
            }
            for (YinModule module : particleDeciders) {
                if (module.isEnabled() && !module.allowsParticle()) {
                    return false;
                }
            }
        }
        return true;
    }

    public static float fovDivisor() {
        float divisor = 1.0F;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    divisor *= module.fovDivisor();
                }
            }
        }
        return divisor;
    }

    /** Ligado enquanto se lê a skin do próprio jogo, para a escolhida no client não entrar no lugar. */
    public static boolean rawSkin;

    /** Ligado ao carregar uma skin: ela é ampliada no corpo e, com o filtro suave, fica borrada. */
    public static boolean sharpPicture;

    /** O PNG da skin escolhida pela conta offline, ou {@code null}. */
    public static byte[] chosenSkin() {
        if (core != null && core.platform().offlineAccount()) {
            for (YinModule module : core.modules()) {
                if (module instanceof com.yinclient.moderno.module.Skins) {
                    return ((com.yinclient.moderno.module.Skins) module).library()
                            .chosenPng(core.platform().nickname());
                }
            }
        }
        return null;
    }

    public static boolean scroll(double amount) {
        if (core != null && amount != 0) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.scroll(amount > 0 ? 1 : -1)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean turn(Object entity, double x, double y) {
        if (core != null && core.platform().isSelf(entity)) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.turn(x, y)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static float[] cameraAngles() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                float[] angles = module.isEnabled() ? module.cameraAngles() : null;
                if (angles != null) {
                    return angles;
                }
            }
        }
        return null;
    }

    public static void attack(Object target) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.attack(target);
                }
            }
        }
    }

    /** Verdadeiro enquanto o jogo desenha um ser vivo, que é quando o nome sobre a cabeça é montado. */
    public static volatile boolean drawing;

    /** O cargo da equipe a escrever antes do nome sobre a cabeça, ou {@code null}. */
    public static String nameTag(String name, java.util.UUID id) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    String text = module.nameTag(name, id);
                    if (text != null) {
                        return text;
                    }
                }
            }
        }
        return null;
    }

    /** O texto depois do nome sobre a cabeça, como a vida do Health Tags, ou {@code null}. */
    public static String nameSuffix(int id) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    String text = module.nameSuffix(id);
                    if (text != null) {
                        return text;
                    }
                }
            }
        }
        return null;
    }

    public static boolean allowsTextureAnimation() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && !module.allowsTextureAnimation()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Quantas vezes o desenho do chat está aberto neste momento. */
    public static volatile int chatDepth;
    /** Aba do Yin aberta: o chat do servidor não é desenhado, para as conversas não se sobreporem. */
    public static volatile boolean yinChatOpen;
    /** Só o menu ou o assistente dos chats: o chat do servidor continua aparecendo atrás. */
    public static volatile boolean chatStudio;

    /** A cor do fundo de uma linha do chat, no lugar da do jogo. */
    public static int chatBackground(int original) {
        int color = original;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    color = module.chatBackground(color);
                }
            }
        }
        return color;
    }

    /** O modo de vidro que as texturas carregadas têm: 0 original, 1 limpo, 2 limpo com o colorido. */
    public static volatile int glassApplied;

    public static int glassMode() {
        int mode = 0;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    mode = Math.max(mode, module.glassMode());
                }
            }
        }
        return mode;
    }

    public static boolean minimalBobbing() {
        return any(YinModule::hidesCameraBobbing);
    }

    public static boolean hidesWaterOverlay() {
        return any(YinModule::hidesWaterOverlay);
    }

    public static boolean showsOwnName() {
        return any(YinModule::showsOwnName);
    }

    private static boolean any(java.util.function.Predicate<YinModule> test) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && test.test(module)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean hidesCrosshair() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesCrosshair()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** O jogo ia desenhar o contorno do bloco e um módulo ficou no lugar dele. */
    private static boolean outlineWanted;

    public static boolean replacesBlockOutline() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesBlockOutline()) {
                    outlineWanted = true;
                    return true;
                }
            }
        }
        return false;
    }

    public static void world(WorldPainter painter) {
        if (core != null && core.platform().inWorld()) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.world(painter, outlineWanted);
                }
            }
        }
        outlineWanted = false;
    }

    public static float fovModifier(Object entity, float original) {
        float result = original;
        if (core != null && core.platform().isSelf(entity)) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    result = module.fovModifier(result);
                }
            }
        }
        return result;
    }

    public static long skyTime(long time) {
        long result = time;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    result = module.skyTime(result);
                }
            }
        }
        return result;
    }

    public static float rain(float strength) {
        float result = strength;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    result = module.rain(result);
                }
            }
        }
        return result;
    }

    public static float thunder(float strength) {
        float result = strength;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    result = module.thunder(result);
                }
            }
        }
        return result;
    }

    public static boolean hidesScoreboard() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesScoreboard()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean hidesEffects() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesEffects()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean hidesBossBar() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.hidesBossBar()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** @return verdadeiro quando a tela inicial do client ocupou o lugar da do jogo. */
    public static boolean replacesTitle() {
        return core != null && core.openTitle();
    }

    public static void chat(String line) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.chat(line);
                }
            }
        }
    }

    /** @return verdadeiro se alguma janela de chat pede a mensagem fora do chat principal. */
    public static boolean takes(String plain, String formatted) {
        boolean hide = false;
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    hide |= module.takes(plain, formatted);
                }
            }
        }
        return hide;
    }

    /** Verdadeiro uma vez quando a mensagem que acabou de chegar cita o jogador. */
    public static boolean highlighted() {
        boolean marked = false;
        if (core != null) {
            for (YinModule module : core.modules()) {
                marked |= module.isEnabled() && module.highlighted();
            }
        }
        return marked;
    }

    /** Se o Yin avisa no chat sobre capturas salvas, no lugar do jogo. */
    public static boolean announcesScreenshots() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module instanceof com.yinclient.moderno.module.Screenshots) {
                    return module.isEnabled() && ((com.yinclient.moderno.module.Screenshots) module).chatButtons();
                }
            }
        }
        return false;
    }

    public static boolean masking() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.changesText()) {
                    return true;
                }
            }
        }
        return false;
    }

    public static String mask(String text) {
        String result = text;
        if (core != null && text != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.changesText()) {
                    result = module.mask(result);
                }
            }
        }
        return result;
    }

    /** Verdadeiro enquanto o próprio client envia uma mensagem (AutoGG, AutoText). */
    public static volatile boolean ownMessage;

    /** O que foi digitado no chat; verdadeiro se um módulo ficou com ele e nada vai ao servidor. */
    public static boolean chatCommand(String message) {
        if (core != null && message != null) {
            for (YinModule module : core.modules()) {
                if (module.typed(message, ownMessage)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean allowsClick(int button) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && !module.allowsClick(button)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Se um módulo sem opções próprias está ligado. */
    public static boolean enabled(String name) {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.name().equals(name)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean command(String command) {
        if (core != null && command != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled() && module.command(command)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void beforeOptionsSave() {
        if (core != null) {
            saving = true;
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.beforeOptionsSave();
                }
            }
        }
    }

    public static void afterOptionsSave() {
        if (core != null) {
            for (YinModule module : core.modules()) {
                if (module.isEnabled()) {
                    module.afterOptionsSave();
                }
            }
            saving = false;
        }
    }
}
