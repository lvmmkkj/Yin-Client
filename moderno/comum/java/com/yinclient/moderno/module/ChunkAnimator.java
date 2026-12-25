package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;

import java.util.HashMap;
import java.util.Map;

/** Pedaços novos sobem em vez de piscar na tela. */
public final class ChunkAnimator extends YinModule {

    private static final double DEPTH = 24;
    private static ChunkAnimator instance;

    private final NumberSetting seconds = register(new NumberSetting("Duração (s)", 0.6, 0.2, 2, 0.1));
    private final Map<Long, Long> seen = new HashMap<>();
    private int world;

    ChunkAnimator() {
        super("Chunk Animator", Category.PERFORMANCE);
        instance = this;
    }

    /** @return quantos blocos o pedaço ainda está abaixo do lugar; {@code level} identifica o mundo. */
    public static int offset(long position, Object level) {
        ChunkAnimator module = instance;
        if (module == null || !module.isEnabled()) {
            return 0;
        }
        // As posições se repetem em outro mundo: lá os pedaços são novos.
        int world = System.identityHashCode(level);
        if (world != module.world || module.seen.size() > 60000) {
            module.world = world;
            module.seen.clear();
        }
        long now = System.currentTimeMillis();
        long first = module.seen.computeIfAbsent(position, key -> now);
        double left = 1 - (now - first) / (module.seconds.get() * 1000);
        return left <= 0 ? 0 : (int) Math.round(DEPTH * left * left);
    }

    @Override
    protected void disable() {
        seen.clear();
    }
}
