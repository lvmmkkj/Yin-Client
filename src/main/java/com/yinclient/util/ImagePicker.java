package com.yinclient.util;

import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;

import javax.swing.Timer;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.util.function.Consumer;

/** A janela do sistema para escolher uma imagem do computador, sem travar o jogo. */
public final class ImagePicker {

    private ImagePicker() {
    }

    /**
     * Precisa ser chamado na thread do jogo. Em tela cheia, o jogo passa para janela enquanto a
     * escolha está aberta, senão ela ficaria escondida atrás dele.
     *
     * @param types  filtro da lista, como {@code "*.png;*.jpg"}
     * @param chosen recebe o arquivo, ou {@code null} se a pessoa cancelar; fora da thread do jogo
     * @param failed roda na thread do jogo se a janela não puder ser aberta
     */
    public static void pick(final String title, final String types, final Consumer<File> chosen,
                            final Runnable failed) {
        final Minecraft mc = Minecraft.getMinecraft();
        final boolean fullscreen = mc.isFullScreen();
        if (fullscreen) {
            mc.toggleFullscreen();
        }
        Thread worker = new Thread(() -> {
            File file = null;
            boolean opened = false;
            try {
                file = show(title, types);
                opened = true;
            } catch (Exception | LinkageError e) {
                LogManager.getLogger("YinClient").warn("A janela de arquivos não abriu", e);
            }
            if (opened) {
                chosen.accept(file);
            }
            final boolean ok = opened;
            mc.addScheduledTask(() -> {
                if (fullscreen && !mc.isFullScreen()) {
                    mc.toggleFullscreen();
                }
                if (!ok) {
                    failed.run();
                }
            });
        }, "YinClient-Arquivo");
        worker.setDaemon(true);
        worker.start();
    }

    /** Puxa a janela para a frente logo depois de aberta, caso o sistema a deixe atrás do jogo. */
    private static void raise(final FileDialog dialog) {
        Timer timer = new Timer(400, event -> dialog.toFront());
        timer.setRepeats(false);
        timer.start();
    }

    /** @return o arquivo escolhido, ou {@code null} */
    private static File show(String title, String types) {
        // Uma dona invisível e sempre à frente traz a escolha para cima do jogo.
        Frame owner = new Frame();
        try {
            owner.setUndecorated(true);
            owner.setAlwaysOnTop(true);
            owner.setLocationRelativeTo(null);
            owner.setVisible(true);
            FileDialog dialog = new FileDialog(owner, title, FileDialog.LOAD);
            // No Windows, este é o filtro da lista.
            dialog.setFile(types);
            dialog.setAlwaysOnTop(true);
            raise(dialog);
            dialog.setVisible(true);
            String name = dialog.getFile();
            File file = name == null ? null : new File(dialog.getDirectory(), name);
            dialog.dispose();
            return file;
        } finally {
            owner.dispose();
        }
    }
}
