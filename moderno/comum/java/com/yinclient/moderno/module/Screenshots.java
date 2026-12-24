package com.yinclient.moderno.module;

import com.mojang.blaze3d.platform.InputConstants;
import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.ChatButton;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.ui.ShotsView;
import com.yinclient.module.Category;
import com.yinclient.render.Theme;
import com.yinclient.screenshot.ShotImages;
import com.yinclient.screenshot.ShotLibrary;
import com.yinclient.screenshot.ShotLinks;
import com.yinclient.screenshot.ShotUploader;
import com.yinclient.setting.BooleanSetting;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Depois de cada captura, mostra botões no chat e uma prévia, e abre a tela de capturas.
 * Nada é enviado à internet sem a confirmação nessa tela.
 */
public final class Screenshots extends YinModule {

    private static final String COMMAND = "yinshot";
    private static final long POPUP_MILLIS = 6000;
    private static final int POPUP_WIDTH = 104;

    private final BooleanSetting chatButtons = register(new BooleanSetting("Botões no chat", true));
    private final BooleanSetting popup = register(new BooleanSetting("Prévia na tela", true));
    private final BooleanSetting autoCopy = register(new BooleanSetting("Copiar a imagem sozinho", false));
    private final KeySetting galleryKey = register(new KeySetting("Tecla das capturas", InputConstants.KEY_F4));

    private final Platform platform;
    private final KeyWatch key = new KeyWatch();
    /** Só os botões criados nesta sessão conhecem o código; um texto de servidor não o tem. */
    private final String token = UUID.randomUUID().toString().substring(0, 8);
    private final List<File> captured = new ArrayList<>();
    private final Set<String> uploading = new HashSet<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Yin capturas");
        thread.setDaemon(true);
        return thread;
    });
    /** Arquivos já vistos na pasta; nulo até a primeira leitura. */
    private Set<String> known;
    /** Capturas novas com o tamanho da última leitura, esperando o jogo terminar de gravar. */
    private final Map<String, Long> growing = new HashMap<>();
    private long listed;
    private ShotLinks links;
    private Picture preview;
    private long previewUntil;
    /** Tela pedida por um botão do chat, aberta no tick seguinte. */
    private File pending;
    private boolean pendingUpload;
    private int wait;

    Screenshots(Platform platform) {
        super("Screenshot Uploader", Category.UTILITY);
        this.platform = platform;
        setEnabled(true);
    }

    public File directory() {
        return platform.gameDirectory().resolve("screenshots").toFile();
    }

    public ShotLinks links() {
        if (links == null) {
            links = new ShotLinks(platform.configDirectory().resolve("yinclient/capturas.json").toFile());
        }
        return links;
    }

    public boolean isUploading(File file) {
        return uploading.contains(file.getName());
    }

    @Override
    public void tick() {
        if (pending != null) {
            File file = pending;
            pending = null;
            platform.open(new ShotsView(platform, this, file, pendingUpload));
        } else if (key.pressed(platform, galleryKey.get())) {
            platform.open(new ShotsView(platform, this, null, false));
        }
        if (--wait <= 0) {
            wait = 10;
            scan();
        }
    }

    /** A pasta só é relida quando muda ou quando há uma captura sendo gravada. */
    private void scan() {
        File directory = directory();
        long changed = directory.lastModified();
        if (known != null && growing.isEmpty() && changed == listed) {
            return;
        }
        listed = changed;
        String[] names = directory.list();
        Set<String> present = new HashSet<>();
        if (names != null) {
            for (String name : names) {
                if (name.endsWith(".png")) {
                    present.add(name);
                }
            }
        }
        if (known == null) {
            known = present;
            return;
        }
        growing.keySet().retainAll(present);
        for (String name : present) {
            if (known.contains(name)) {
                continue;
            }
            File file = new File(directory, name);
            long size = file.length();
            Long before = growing.put(name, size);
            if (before != null && before == size && size > 0) {
                growing.remove(name);
                known.add(name);
                // Um arquivo antigo copiado para a pasta não é uma captura de agora.
                if (System.currentTimeMillis() - file.lastModified() < 60000) {
                    saved(file);
                }
            }
        }
        known.retainAll(present);
    }

    public boolean chatButtons() {
        return chatButtons.get() && platform.inWorld();
    }

    private void saved(File file) {
        if (popup.get()) {
            load(file, POPUP_WIDTH * 3, picture -> {
                releasePreview();
                preview = picture;
                previewUntil = System.currentTimeMillis() + POPUP_MILLIS;
            }, message -> {
            });
        }
        if (autoCopy.get()) {
            copyImage(file, this::say);
        }
        if (chatButtons.get() && platform.inWorld()) {
            captured.add(file);
            int id = captured.size() - 1;
            platform.tell(platform.line("Captura salva ",
                    button("Opções", 0x55FFFF, id, "opcoes", "Ver, excluir e mais"),
                    button("Copiar", 0xFFFFFF, id, "copiar", "Copiar a imagem"),
                    button("Abrir", 0xFFFFFF, id, "abrir", "Abrir a imagem"),
                    button("Gerar link", 0xFF55FF, id, "link", "Enviar a imagem e criar um link, com confirmação"),
                    button("Pasta", 0xAAAAAA, id, "pasta", "Abrir a pasta de capturas")));
        }
    }

    private ChatButton button(String label, int color, int id, String action, String help) {
        return new ChatButton(label, color, COMMAND + " " + token + " " + action + " " + id, help);
    }

    @Override
    public boolean command(String command) {
        String[] parts = command.split(" ");
        if (!parts[0].equals(COMMAND) && !parts[0].equals("/" + COMMAND)) {
            return false;
        }
        if (parts.length != 4 || !parts[1].equals(token) || !parts[3].matches("\\d{1,6}")) {
            return true;
        }
        int id = Integer.parseInt(parts[3]);
        if (id >= captured.size()) {
            return true;
        }
        File file = captured.get(id);
        if (!file.isFile()) {
            say("Essa captura não está mais na pasta.");
        } else if (parts[2].equals("copiar")) {
            copyImage(file, this::say);
        } else if (parts[2].equals("abrir")) {
            platform.openFile(file.toPath());
        } else if (parts[2].equals("pasta")) {
            platform.openFile(directory().toPath());
        } else if (parts[2].equals("copiarlink")) {
            copyLink(file, this::say);
        } else if (parts[2].equals("abrirlink")) {
            openLink(file);
        } else {
            pending = file;
            pendingUpload = parts[2].equals("link");
        }
        return true;
    }

    public void copyImage(File file, Consumer<String> report) {
        run(() -> {
            ShotImages.copy(file);
            platform.runLater(() -> report.accept("Imagem copiada."));
        }, report);
    }

    public void copyLink(File file, Consumer<String> report) {
        String link = links().get(file.getName());
        if (link != null) {
            platform.clipboard(link);
            report.accept("Link copiado.");
        }
    }

    public void openLink(File file) {
        String link = links().get(file.getName());
        if (link != null) {
            platform.openLink(link);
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
                platform.runLater(() -> {
                    uploading.remove(file.getName());
                    platform.clipboard(link);
                    report.accept("Link criado e copiado.");
                    announce(file, link);
                });
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Falha ao enviar captura: " + e);
                platform.runLater(() -> {
                    uploading.remove(file.getName());
                    String reason = "Não foi possível gerar o link. Veja o log.";
                    report.accept(reason);
                    say(reason);
                });
            }
        });
    }

    private void announce(File file, String link) {
        if (platform.inWorld()) {
            captured.add(file);
            int id = captured.size() - 1;
            platform.tell(platform.line("Link copiado: " + link + " ",
                    button("Abrir link", 0x55FFFF, id, "abrirlink", "Abrir no navegador"),
                    button("Copiar link", 0xFFFFFF, id, "copiarlink", "Copiar de novo")));
        }
    }

    private void say(String message) {
        if (platform.inWorld()) {
            platform.tell(platform.line(message));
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
                System.err.println("[Yin Client] Falha com uma captura: " + e);
                platform.runLater(() -> report.accept(e.getMessage()));
            } catch (RuntimeException | LinkageError e) {
                System.err.println("[Yin Client] Falha com uma captura: " + e);
                platform.runLater(() -> report.accept("Não foi possível concluir. Veja o log."));
            }
        });
    }

    /** Lê uma miniatura fora da thread do jogo e entrega a imagem nela. */
    public void load(File file, int maxWidth, Consumer<Picture> done, Consumer<String> report) {
        run(() -> {
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(ShotImages.thumbnail(file, maxWidth), "png", png);
            platform.runLater(() -> {
                try {
                    done.accept(platform.picture(png.toByteArray()));
                } catch (IOException e) {
                    report.accept("Não foi possível mostrar a imagem.");
                }
            });
        }, report);
    }

    /** As capturas da pasta, das mais novas para as mais antigas. */
    public List<File> recent() {
        return ShotLibrary.recent(directory(), 100);
    }

    public String galleryKeyName() {
        return galleryKey.get() == KeySetting.NONE ? null : platform.codeName(galleryKey.get());
    }

    @Override
    public void overlay(Canvas canvas, int width, int height) {
        if (preview == null) {
            return;
        }
        long left = previewUntil - System.currentTimeMillis();
        if (left <= 0) {
            releasePreview();
            return;
        }
        // A prévia não cobre os menus.
        if (platform.screenOpen()) {
            return;
        }
        int tall = Math.round(POPUP_WIDTH * preview.height() / (float) preview.width());
        int wide = POPUP_WIDTH + 8;
        float shown = Math.min(1, Math.min(left, POPUP_MILLIS - left) / 220.0F);
        int x = width - Math.round((wide + 4) * Math.max(0, shown));
        canvas.fill(x, 4, wide, tall + 20, 0xF0000000 | Theme.PANEL);
        canvas.picture(preview, x + 4, 8, POPUP_WIDTH, tall);
        String name = galleryKeyName();
        String hint = name == null ? "Captura salva" : name + ": opções";
        canvas.text(hint, x + (wide - canvas.textWidth(hint)) / 2, tall + 12, Theme.TEXT, false);
    }

    private void releasePreview() {
        if (preview != null) {
            preview.release();
            preview = null;
        }
    }

    @Override
    protected void disable() {
        releasePreview();
        growing.clear();
        known = null;
        pending = null;
    }
}
