package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.screenshot.ShotImages;
import com.yinclient.screenshot.ShotLinks;
import com.yinclient.screenshot.ShotTexture;
import com.yinclient.screenshot.ShotUploader;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.screenshot.ScreenshotScreen;
import com.yinclient.util.Desktops;
import com.yinclient.module.hud.HidesHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.function.Consumer;

/**
 * Depois de cada captura, mostra botões no chat e uma prévia, e abre a tela de capturas.
 * Nada é enviado à internet sem a confirmação nessa tela.
 */
public class ScreenshotUploader extends Module {

    private static final String COMMAND = "/yinshot";
    private static final long POPUP_MILLIS = 6000;
    private static final int POPUP_WIDTH = 104;

    private final BooleanSetting chatButtons = register(new BooleanSetting("Botões no chat", true));
    private final BooleanSetting popup = register(new BooleanSetting("Prévia na tela", true));
    private final BooleanSetting autoCopy = register(new BooleanSetting("Copiar a imagem sozinho", false));
    private final KeybindSetting galleryKey = register(new KeybindSetting("Tecla das capturas", Keyboard.KEY_F4));

    /** Só os botões criados nesta sessão conhecem o código; um texto de servidor não o tem. */
    private final String token = UUID.randomUUID().toString().substring(0, 8);
    private final List<File> captured = new ArrayList<File>();
    private final Set<String> uploading = new HashSet<String>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable task) {
            Thread thread = new Thread(task, "Yin capturas");
            thread.setDaemon(true);
            return thread;
        }
    });
    private ShotLinks links;
    private ShotTexture preview;
    private long previewUntil;
    /** Tela pedida por um botão do chat, aberta no tick seguinte. */
    private GuiScreen pending;

    public ScreenshotUploader() {
        super("Screenshot Uploader", "Botões para copiar, abrir e gerar link das suas capturas de tela.",
                Category.UTILITY);
    }

    @Override
    public boolean enabledByDefault() {
        return true;
    }

    public File directory() {
        return new File(Minecraft.getMinecraft().mcDataDir, "screenshots");
    }

    public ShotLinks links() {
        if (links == null) {
            links = new ShotLinks(new File(Minecraft.getMinecraft().mcDataDir, "yinclient/capturas.json"));
        }
        return links;
    }

    public boolean isUploading(File file) {
        return uploading.contains(file.getName());
    }

    /** @return a mensagem que o jogo deve mostrar depois de salvar uma captura. */
    public IChatComponent onSaved(IChatComponent original) {
        File file = fileOf(original);
        if (!isEnabled() || file == null) {
            return original;
        }
        if (popup.get()) {
            load(file, POPUP_WIDTH * 3, texture -> {
                releasePreview();
                preview = texture;
                previewUntil = System.currentTimeMillis() + POPUP_MILLIS;
            }, message -> {
            });
        }
        if (autoCopy.get()) {
            copyImage(file, this::say);
        }
        if (!chatButtons.get()) {
            return original;
        }
        captured.add(file);
        int id = captured.size() - 1;
        IChatComponent line = prefix("Captura salva ");
        line.appendSibling(button("Opções", EnumChatFormatting.AQUA, id, "opcoes", "Ver, excluir e mais"));
        line.appendSibling(button("Copiar", EnumChatFormatting.WHITE, id, "copiar", "Copiar a imagem"));
        line.appendSibling(button("Abrir", EnumChatFormatting.WHITE, id, "abrir", "Abrir a imagem"));
        line.appendSibling(button("Gerar link", EnumChatFormatting.LIGHT_PURPLE, id, "link",
                "Enviar a imagem e criar um link, com confirmação"));
        line.appendSibling(button("Pasta", EnumChatFormatting.GRAY, id, "pasta", "Abrir a pasta de capturas"));
        return line;
    }

    private static File fileOf(IChatComponent message) {
        if (message instanceof ChatComponentTranslation) {
            Object[] arguments = ((ChatComponentTranslation) message).getFormatArgs();
            if (arguments.length > 0 && arguments[0] instanceof IChatComponent) {
                ClickEvent click = ((IChatComponent) arguments[0]).getChatStyle().getChatClickEvent();
                if (click != null && click.getAction() == ClickEvent.Action.OPEN_FILE) {
                    File file = new File(click.getValue());
                    return file.isFile() ? file : null;
                }
            }
        }
        return null;
    }

    private static IChatComponent prefix(String text) {
        return new ChatComponentText("§9[Yin]§r " + text);
    }

    private IChatComponent button(String label, EnumChatFormatting color, int id, String action, String help) {
        IChatComponent button = new ChatComponentText("[" + label + "] ");
        button.getChatStyle().setColor(color)
                .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        COMMAND + " " + token + " " + action + " " + id))
                .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(help)));
        return button;
    }

    /** @return verdadeiro se a mensagem era um botão de captura; ela nunca sai do client. */
    public boolean handleCommand(String message) {
        if (message == null || !message.startsWith(COMMAND)) {
            return false;
        }
        String[] parts = message.split(" ");
        if (parts.length != 4 || !parts[1].equals(token)) {
            return true;
        }
        int id;
        try {
            id = Integer.parseInt(parts[3]);
        } catch (NumberFormatException e) {
            return true;
        }
        if (id < 0 || id >= captured.size()) {
            return true;
        }
        File file = captured.get(id);
        if (!file.isFile()) {
            say("Essa captura não está mais na pasta.");
        } else if (parts[2].equals("copiar")) {
            copyImage(file, this::say);
        } else if (parts[2].equals("abrir")) {
            open(file, this::say);
        } else if (parts[2].equals("pasta")) {
            open(directory(), this::say);
        } else if (parts[2].equals("copiarlink")) {
            copyLink(file, this::say);
        } else if (parts[2].equals("abrirlink")) {
            openLink(file, this::say);
        } else {
            pending = new ScreenshotScreen(this, file, parts[2].equals("link"));
        }
        return true;
    }

    /** Chamado a cada tick, mesmo fora de um mundo. */
    public void clientTick() {
        Minecraft mc = Minecraft.getMinecraft();
        // O chat fecha a tela depois de um comando digitado; esperar evita perder a nova.
        if (pending != null) {
            GuiScreen next = pending;
            pending = null;
            mc.displayGuiScreen(next);
        }
    }

    public void copyImage(File file, Consumer<String> report) {
        run(() -> {
            ShotImages.copy(file);
            main(() -> report.accept("Imagem copiada."));
        }, report);
    }

    public void open(File file, Consumer<String> report) {
        run(() -> {
            if (!Desktops.open(file)) {
                main(() -> report.accept("O sistema não conseguiu abrir: " + file));
            }
        }, report);
    }

    public void copyLink(File file, Consumer<String> report) {
        String link = links().get(file.getName());
        if (link != null) {
            GuiScreen.setClipboardString(link);
            report.accept("Link copiado.");
        }
    }

    public void openLink(File file, Consumer<String> report) {
        String link = links().get(file.getName());
        if (link != null) {
            run(() -> Desktops.browse(URI.create(link)), report);
        }
    }

    /** Envia a captura. O jogador já confirmou na tela. */
    public void upload(File file, Consumer<String> report) {
        if (!uploading.add(file.getName())) {
            return;
        }
        ShotLinks store = links();
        report.accept("Enviando a captura...");
        worker.execute(() -> {
            try {
                String link = new ShotUploader().upload(file);
                store.put(file.getName(), link);
                main(() -> {
                    uploading.remove(file.getName());
                    GuiScreen.setClipboardString(link);
                    report.accept("Link criado e copiado.");
                    announce(file, link);
                });
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("YinClient").warn("Falha ao enviar captura", e);
                main(() -> {
                    uploading.remove(file.getName());
                    String reason = "Não foi possível gerar o link. Veja o log.";
                    report.accept(reason);
                    say(reason);
                });
            }
        });
    }

    private void announce(File file, String link) {
        if (Minecraft.getMinecraft().thePlayer == null) {
            return;
        }
        captured.add(file);
        int id = captured.size() - 1;
        IChatComponent line = prefix("Link copiado: §7" + link + " ");
        line.appendSibling(button("Abrir link", EnumChatFormatting.AQUA, id, "abrirlink", "Abrir no navegador"));
        line.appendSibling(button("Copiar link", EnumChatFormatting.WHITE, id, "copiarlink", "Copiar de novo"));
        Minecraft.getMinecraft().thePlayer.addChatMessage(line);
    }

    private void say(String message) {
        if (Minecraft.getMinecraft().thePlayer != null) {
            Minecraft.getMinecraft().thePlayer.addChatMessage(prefix(message));
        }
    }

    private interface Task {
        void run() throws IOException;
    }

    private void run(Task task, Consumer<String> report) {
        worker.execute(() -> {
            try {
                task.run();
            } catch (IOException e) {
                LogManager.getLogger("YinClient").warn("Falha com uma captura", e);
                main(() -> report.accept(e.getMessage()));
            } catch (RuntimeException e) {
                LogManager.getLogger("YinClient").warn("Falha com uma captura", e);
                main(() -> report.accept("Não foi possível concluir. Veja o log."));
            }
        });
    }

    private static void main(Runnable task) {
        Minecraft.getMinecraft().addScheduledTask(task);
    }

    /** Lê uma miniatura fora da thread do jogo e entrega a textura nela. */
    public void load(File file, int maxWidth, Consumer<ShotTexture> done, Consumer<String> report) {
        run(() -> {
            BufferedImage image = ShotImages.thumbnail(file, maxWidth);
            main(() -> done.accept(new ShotTexture(image)));
        }, report);
    }

    @Override
    protected void onKeyDown(int code) {
        if (code != KeybindSetting.NONE && code == galleryKey.get()) {
            Minecraft.getMinecraft().displayGuiScreen(new ScreenshotScreen(this, null, false));
        }
    }

    @Override
    protected void onRender2D(float partialTicks) {
        if (preview == null) {
            return;
        }
        long left = previewUntil - System.currentTimeMillis();
        if (left <= 0) {
            releasePreview();
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        // A prévia não cobre os menus do client.
        if (mc.currentScreen instanceof HidesHud) {
            return;
        }
        ScaledResolution screen = new ScaledResolution(mc);
        int height = Math.round(POPUP_WIDTH * preview.height / (float) preview.width);
        int width = POPUP_WIDTH + 8;
        float shown = Math.min(1, Math.min(left, POPUP_MILLIS - left) / 220.0F);
        int x = screen.getScaledWidth() - Math.round((width + 4) * Math.max(0, shown));
        int y = 4;
        RenderUtils.roundedRect(x, y, width, height + 20, 6, 0xF0000000 | Theme.PANEL);
        preview.draw(x + 4, y + 4, POPUP_WIDTH, height);
        String key = galleryKey.get() == KeybindSetting.NONE ? null : Keyboard.getKeyName(galleryKey.get());
        String hint = key == null ? "Captura salva" : key + ": opções";
        mc.fontRendererObj.drawString(hint, x + (width - mc.fontRendererObj.getStringWidth(hint)) / 2,
                y + height + 8, Theme.TEXT);
    }

    private void releasePreview() {
        if (preview != null) {
            preview.release();
            preview = null;
        }
    }

    @Override
    protected void onDisable() {
        releasePreview();
    }
}
