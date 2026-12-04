package com.yinclient.spotify;

import org.apache.logging.log4j.LogManager;

import java.util.Locale;

/**
 * Consulta o Spotify em segundo plano, só enquanto alguém pede. A thread encerra sozinha
 * pouco depois do último pedido.
 */
public final class SpotifyWatcher {

    public static final class State {
        /** Falso quando o Spotify não está aberto. */
        public final boolean open;
        public final boolean playing;
        /** Música atual ou a última ouvida; pode ser {@code null}. */
        public final SpotifyTitle.Track track;
        /** Quando essa música apareceu. */
        public final long since;

        public State(boolean open, boolean playing, SpotifyTitle.Track track, long since) {
            this.open = open;
            this.playing = playing;
            this.track = track;
            this.since = since;
        }

        /** O estado seguinte, dado o título atual da janela. */
        public State next(String title, long now) {
            if (title == null) {
                return CLOSED;
            }
            SpotifyTitle.Track found = SpotifyTitle.parse(title);
            if (found == null) {
                return new State(true, false, track, since);
            }
            return new State(true, true, found, found.equals(track) ? since : now);
        }
    }

    public static final State CLOSED = new State(false, false, null, 0);

    private static final long POLL_MILLIS = 1500;
    private static final long UNUSED_MILLIS = 5000;

    private volatile State state = CLOSED;
    private volatile long wantedUntil;
    private volatile boolean broken;
    private Thread thread;
    private WindowsSpotify windows;

    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    public State getState() {
        return state;
    }

    public synchronized void request() {
        wantedUntil = System.currentTimeMillis() + UNUSED_MILLIS;
        if (!broken && supported() && (thread == null || !thread.isAlive())) {
            thread = new Thread(this::run, "Yin Client - Spotify");
            thread.setDaemon(true);
            thread.start();
        }
    }

    public void previous() {
        press(WindowsSpotify.PREVIOUS);
    }

    public void playPause() {
        press(WindowsSpotify.PLAY_PAUSE);
    }

    public void next() {
        press(WindowsSpotify.NEXT);
    }

    private synchronized WindowsSpotify windows() {
        if (windows == null) {
            windows = new WindowsSpotify();
        }
        return windows;
    }

    private void press(int key) {
        if (!broken && supported()) {
            try {
                windows().press(key);
            } catch (Throwable e) {
                fail(e);
            }
        }
    }

    private void run() {
        try {
            while (System.currentTimeMillis() < wantedUntil) {
                state = state.next(windows().title(), System.currentTimeMillis());
                Thread.sleep(POLL_MILLIS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Throwable e) {
            // Inclui erros de carregamento da biblioteca nativa.
            fail(e);
        }
    }

    private void fail(Throwable problem) {
        broken = true;
        state = CLOSED;
        LogManager.getLogger("YinClient").warn("Spotify indisponível neste computador", problem);
    }
}
