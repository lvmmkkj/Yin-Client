package com.yinclient.module.hud;

import java.util.ArrayDeque;
import java.util.Deque;

/** Cliques de um botão no último segundo. */
public final class ClickTracker {

    private static final long WINDOW_NANOS = 1000000000L;

    private final Deque<Long> clicks = new ArrayDeque<Long>();

    public void click() {
        click(System.nanoTime());
    }

    public int perSecond() {
        return perSecond(System.nanoTime());
    }

    void click(long now) {
        clicks.addLast(now);
        perSecond(now);
    }

    int perSecond(long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() >= WINDOW_NANOS) {
            clicks.removeFirst();
        }
        return clicks.size();
    }
}
