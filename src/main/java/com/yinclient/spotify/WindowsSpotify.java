package com.yinclient.spotify;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.util.Locale;

/**
 * Lê os títulos das janelas do Spotify e envia as teclas de mídia, usando a JNA que acompanha
 * o Minecraft. Não há login, chave nem acesso à conta.
 */
final class WindowsSpotify {

    static final int NEXT = 0xB0;
    static final int PREVIOUS = 0xB1;
    static final int PLAY_PAUSE = 0xB3;

    private static final int QUERY_LIMITED = 0x1000;
    private static final int KEY_UP = 2;

    public interface User32 extends StdCallLibrary {
        interface Visitor extends StdCallLibrary.StdCallCallback {
            boolean callback(Pointer window, Pointer data);
        }

        boolean EnumWindows(Visitor visitor, Pointer data);

        int GetWindowTextW(Pointer window, char[] text, int length);

        int GetClassNameW(Pointer window, char[] text, int length);

        int GetWindowThreadProcessId(Pointer window, IntByReference process);

        void keybd_event(byte key, byte scan, int flags, Pointer extra);
    }

    public interface Kernel32 extends StdCallLibrary {
        Pointer OpenProcess(int access, boolean inherit, int process);

        boolean QueryFullProcessImageNameW(Pointer process, int flags, char[] path, IntByReference length);

        boolean CloseHandle(Pointer handle);
    }

    private final User32 user = (User32) Native.loadLibrary("user32", User32.class);
    private final Kernel32 kernel = (Kernel32) Native.loadLibrary("kernel32", Kernel32.class);

    /** @return o título da janela principal do Spotify, ou {@code null} se ele não está aberto. */
    String title() {
        final String[] found = new String[1];
        final char[] buffer = new char[512];
        User32.Visitor visitor = new User32.Visitor() {
            @Override
            public boolean callback(Pointer window, Pointer data) {
                // As janelas do Spotify são do Chromium; o filtro evita consultar todos os programas.
                int length = user.GetClassNameW(window, buffer, buffer.length);
                if (!new String(buffer, 0, Math.max(0, length)).startsWith("Chrome_WidgetWin")) {
                    return true;
                }
                length = user.GetWindowTextW(window, buffer, buffer.length);
                if (length <= 0) {
                    return true;
                }
                String title = new String(buffer, 0, length);
                IntByReference process = new IntByReference();
                user.GetWindowThreadProcessId(window, process);
                if (!isSpotify(process.getValue())) {
                    return true;
                }
                if (SpotifyTitle.parse(title) != null) {
                    found[0] = title;
                    return false;
                }
                if (SpotifyTitle.isIdle(title)) {
                    found[0] = title;
                }
                return true;
            }
        };
        user.EnumWindows(visitor, null);
        return found[0];
    }

    private boolean isSpotify(int process) {
        String path = path(process);
        return path != null && path.toLowerCase(Locale.ROOT).endsWith("\\spotify.exe");
    }

    String path(int process) {
        Pointer handle = kernel.OpenProcess(QUERY_LIMITED, false, process);
        if (handle == null) {
            return null;
        }
        try {
            char[] path = new char[1024];
            IntByReference length = new IntByReference(path.length);
            return kernel.QueryFullProcessImageNameW(handle, 0, path, length)
                    ? new String(path, 0, length.getValue()) : null;
        } finally {
            kernel.CloseHandle(handle);
        }
    }

    void press(int key) {
        user.keybd_event((byte) key, (byte) 0, 0, null);
        user.keybd_event((byte) key, (byte) 0, KEY_UP, null);
    }
}
