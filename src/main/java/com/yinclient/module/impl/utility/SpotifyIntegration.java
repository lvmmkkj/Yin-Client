package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.render.RenderUtils;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.spotify.SpotifyTitle;
import com.yinclient.spotify.SpotifyWatcher;
import net.minecraft.client.gui.FontRenderer;

/** Spotify Tracker: a música que está tocando, na tela, com atalhos de mídia. */
public class SpotifyIntegration extends HudModule {

    private static final int WIDTH = 140;
    private static final int HEIGHT = 28;
    private static final int ICON = 28;
    private static final int GREEN = 0xFF1ED760;
    private static final long SCROLL_MILLIS = 260;
    private static final String GAP = "     ";

    private final BooleanSetting whenPaused = register(new BooleanSetting("Mostrar quando pausado", true));
    private final BooleanSetting scrolling = register(new BooleanSetting("Rolar nomes longos", true));
    private final KeybindSetting previous = register(new KeybindSetting("Música anterior", KeybindSetting.NONE));
    private final KeybindSetting playPause = register(new KeybindSetting("Tocar ou pausar", KeybindSetting.NONE));
    private final KeybindSetting next = register(new KeybindSetting("Próxima música", KeybindSetting.NONE));

    private final SpotifyWatcher watcher = new SpotifyWatcher();
    private static final SpotifyWatcher.State SAMPLE = new SpotifyWatcher.State(true, true,
            new SpotifyTitle.Track("Artista", "Nome da música"), 0);

    public SpotifyIntegration() {
        super("Spotify Integration", "Spotify Tracker: mostra a música tocando no Spotify deste computador "
                + "(Windows), sem login.", Category.UTILITY, 99, 20);
    }

    @Override
    protected void onTick() {
        watcher.request();
    }

    @Override
    protected void onKeyDown(int code) {
        if (code == KeybindSetting.NONE) {
            return;
        }
        if (code == previous.get()) {
            watcher.previous();
        } else if (code == playPause.get()) {
            watcher.playPause();
        } else if (code == next.get()) {
            watcher.next();
        }
    }

    private SpotifyWatcher.State shown() {
        SpotifyWatcher.State state = watcher.getState();
        boolean visible = state.track != null && state.open && (state.playing || whenPaused.get());
        if (visible) {
            return state;
        }
        return isPreview() ? SAMPLE : null;
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return shown() == null ? 0 : stretched(WIDTH);
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return shown() == null ? 0 : HEIGHT;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        SpotifyWatcher.State state = shown();
        if (state == null) {
            return;
        }
        int width = stretched(WIDTH);
        box(0, 0, width, HEIGHT);
        long now = System.currentTimeMillis();
        RenderUtils.circle(ICON / 2.0F, HEIGHT / 2.0F, 9, faded(state.playing ? GREEN : 0xFF6B7078));
        // Três barras que dançam enquanto a música toca.
        for (int i = 0; i < 3; i++) {
            int height = state.playing
                    ? 3 + (int) Math.round(3 * (1 + Math.sin(now / 130.0 + i * 2.1))) : 3;
            fill(ICON / 2 - 5 + i * 4, HEIGHT / 2 + 5 - height, 2, height, 0xFF101216);
        }
        int room = width - ICON - 4;
        long elapsed = now - state.since;
        text(font, fit(font, state.track.name, room, elapsed), ICON, 5);
        String artist = state.playing ? state.track.artist : "Pausado - " + state.track.artist;
        text(font, fit(font, artist, room, elapsed), ICON, 16,
                accentColor() & 0x00FFFFFF | 0xA0000000);
    }

    private String fit(FontRenderer font, String value, int room, long elapsed) {
        if (font.getStringWidth(value) <= room) {
            return value;
        }
        if (!scrolling.get()) {
            return font.trimStringToWidth(value, room - font.getStringWidth("...")) + "...";
        }
        String loop = value + GAP;
        // Parado por um instante no começo, para dar tempo de ler.
        int start = (int) (Math.max(0, elapsed % (loop.length() * SCROLL_MILLIS + 2000) - 2000) / SCROLL_MILLIS)
                % loop.length();
        return font.trimStringToWidth(loop.substring(start) + loop, room);
    }
}
