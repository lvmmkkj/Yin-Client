package com.yinclient.moderno.core;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.util.function.Consumer;

/** A janela do sistema para escolher um PNG, sem travar o jogo. */
public final class FilePicker {

    private FilePicker() {
    }

    /** @param done recebe o caminho, "" se a pessoa cancelar ou "?" se a janela não abrir; pode vir de outra thread */
    public static void png(String title, Consumer<String> done) {
        Thread worker = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filter = stack.mallocPointer(1);
                filter.put(stack.UTF8("*.png")).flip();
                String path = TinyFileDialogs.tinyfd_openFileDialog(title, "", filter, "Imagem PNG",
                        false);
                done.accept(path == null ? "" : path);
            } catch (RuntimeException | LinkageError e) {
                done.accept("?");
            }
        }, "YinClient-Arquivo");
        worker.setDaemon(true);
        worker.start();
    }
}
