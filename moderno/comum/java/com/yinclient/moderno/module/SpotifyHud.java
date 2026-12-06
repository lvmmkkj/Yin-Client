package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.spotify.SpotifyTitle;
import com.yinclient.spotify.SpotifyWatcher;

/** A música tocando no Spotify deste computador (Windows), sem login. */
final class SpotifyHud extends Hud {

    private static final int WIDTH = 140;
    private static final int HEIGHT = 28;
    private static final int ICON = 28;
    private static final int GREEN = 0xFF1ED760;
    private static final long SCROLL_MILLIS = 260;
    private static final String GAP = "     ";
    private static final SpotifyWatcher.State SAMPLE = new SpotifyWatcher.State(true, true,
            new SpotifyTitle.Track("Artista", "Nome da música"), 0);

    private final BooleanSetting whenPaused = register(new BooleanSetting("Mostrar quando pausado", true));
    private final BooleanSetting scrolling = register(new BooleanSetting("Rolar nomes longos", true));
    private final KeySetting previous = register(new KeySetting("Música anterior", KeySetting.NONE));
    private final KeySetting playPause = register(new KeySetting("Tocar ou pausar", KeySetting.NONE));
    private final KeySetting next = register(new KeySetting("Próxima música", KeySetting.NONE));

    private final Platform platform;
    private final SpotifyWatcher watcher = new SpotifyWatcher();
    private final KeyWatch previousKey = new KeyWatch();
    private final KeyWatch playPauseKey = new KeyWatch();
    private final KeyWatch nextKey = new KeyWatch();

    SpotifyHud(Platform platform) {
        super("Spotify Integration", Category.UTILITY, 99, 20);
        this.platform = platform;
    }

    @Override
    public void tick() {
        watcher.request();
        if (previousKey.pressed(platform, previous.get())) {
            watcher.previous();
        }
        if (playPauseKey.pressed(platform, playPause.get())) {
            watcher.playPause();
        }
        if (nextKey.pressed(platform, next.get())) {
            watcher.next();
        }
    }

    private SpotifyWatcher.State shown() {
        SpotifyWatcher.State state = watcher.getState();
        if (state.track != null && state.open && (state.playing || whenPaused.get())) {
            return state;
        }
        return editing() ? SAMPLE : null;
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return shown() == null ? 0 : WIDTH;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return shown() == null ? 0 : HEIGHT;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        SpotifyWatcher.State state = shown();
        if (state == null) {
            return;
        }
        box(canvas, 0, 0, WIDTH, HEIGHT);
        long now = System.currentTimeMillis();
        int badge = state.playing ? GREEN : 0xFF6B7078;
        fill(canvas, 7, 5, 14, 18, badge);
        fill(canvas, 5, 7, 2, 14, badge);
        fill(canvas, 21, 7, 2, 14, badge);
        // Três barras que dançam enquanto a música toca.
        for (int i = 0; i < 3; i++) {
            int tall = state.playing ? 3 + (int) Math.round(3 * (1 + Math.sin(now / 130.0 + i * 2.1))) : 3;
            fill(canvas, ICON / 2 - 5 + i * 4, HEIGHT / 2 + 5 - tall, 2, tall, 0xFF101216);
        }
        int room = WIDTH - ICON - 4;
        long elapsed = now - state.since;
        text(canvas, fit(canvas, state.track.name, room, elapsed), ICON, 5);
        String artist = state.playing ? state.track.artist : "Pausado - " + state.track.artist;
        text(canvas, fit(canvas, artist, room, elapsed), ICON, 16);
    }

    private String fit(Canvas canvas, String value, int room, long elapsed) {
        if (canvas.textWidth(value) <= room) {
            return value;
        }
        if (!scrolling.get()) {
            return trim(canvas, value, room - canvas.textWidth("...")) + "...";
        }
        String loop = value + GAP;
        // Parado por um instante no começo, para dar tempo de ler.
        int start = (int) (Math.max(0, elapsed % (loop.length() * SCROLL_MILLIS + 2000) - 2000) / SCROLL_MILLIS)
                % loop.length();
        return trim(canvas, loop.substring(start) + loop, room);
    }

    private static String trim(Canvas canvas, String value, int room) {
        int end = value.length();
        while (end > 0 && canvas.textWidth(value.substring(0, end)) > room) {
            end--;
        }
        return value.substring(0, end);
    }
}
