package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;

import java.util.concurrent.TimeUnit;

/** Tempo desde a abertura do jogo, contado mesmo com o módulo desligado. */
public class SessionTimer extends TextHudModule {

    private final long startedAt = System.nanoTime();
    /** O texto só muda uma vez por segundo, e é pedido várias vezes por quadro. */
    private long shownSecond = -1;
    private String shown;

    public SessionTimer() {
        super("Session Timer", "Mostra há quanto tempo o jogo está aberto.", Category.UTILITY, 99, 10, "Sessão");
    }

    @Override
    protected String value() {
        long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAt);
        if (seconds != shownSecond) {
            shownSecond = seconds;
            shown = String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }
        return shown;
    }

    @Override
    protected String widestValue() {
        return "0:00:00";
    }
}
