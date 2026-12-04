package com.yinclient.staff.server;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Limite de repetições por chave em uma janela de tempo. */
final class Throttle {

    private final int limit;
    private final long window;
    private final Map<String, Deque<Long>> hits = new HashMap<String, Deque<Long>>();

    Throttle(int limit, long windowMillis) {
        this.limit = limit;
        this.window = windowMillis;
    }

    synchronized boolean allow(String key, long now) {
        if (hits.size() > 4096) {
            for (Iterator<Deque<Long>> i = hits.values().iterator(); i.hasNext(); ) {
                if (now - i.next().peekLast() >= window) {
                    i.remove();
                }
            }
        }
        Deque<Long> times = hits.get(key);
        if (times == null) {
            times = new ArrayDeque<Long>();
            hits.put(key, times);
        }
        while (!times.isEmpty() && now - times.peekFirst() >= window) {
            times.removeFirst();
        }
        if (times.size() >= limit) {
            return false;
        }
        times.addLast(now);
        return true;
    }
}
