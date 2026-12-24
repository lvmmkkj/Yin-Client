package com.yinclient.moderno.core;

import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import java.util.function.Consumer;

/** A janela do sistema para escolher um PNG; a 26.4 usa a do SDL. Chamar na thread do jogo. */
public final class FilePicker {

    private static Consumer<String> waiting;
    // Ficam vivos enquanto o jogo roda: o SDL só lê o filtro e chama de volta depois.
    private static SDL_DialogFileFilter.Buffer filter;
    private static SDL_DialogFileCallback callback;

    private FilePicker() {
    }

    /** @param done recebe o caminho, "" se a pessoa cancelar ou "?" se a janela não abrir */
    public static void png(String title, Consumer<String> done) {
        try {
            if (callback == null) {
                filter = SDL_DialogFileFilter.calloc(1);
                filter.get(0).set(MemoryUtil.memUTF8("Imagem PNG"), MemoryUtil.memUTF8("png"));
                callback = SDL_DialogFileCallback.create((data, files, chosen) -> {
                    String path = "?";
                    if (files != 0) {
                        long first = MemoryUtil.memGetAddress(files);
                        path = first == 0 ? "" : MemoryUtil.memUTF8(first);
                    }
                    waiting.accept(path);
                });
            }
            waiting = done;
            SDLDialog.SDL_ShowOpenFileDialog(callback, 0L, 0L, filter, (CharSequence) null, false);
        } catch (RuntimeException | LinkageError e) {
            done.accept("?");
        }
    }
}
