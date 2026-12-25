package com.yinclient.module.impl.performance;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.NumberSetting;

import java.util.HashMap;
import java.util.Map;

/** Pedaços novos sobem do chão em vez de aparecer de uma vez. */
public class ChunkAnimator extends Module {

    private static ChunkAnimator instance;
    private static final double DEPTH = 24;

    private final NumberSetting seconds = register(new NumberSetting("Duração (s)", 0.6, 0.2, 2, 0.1));
    private final Map<Long, Long> seen = new HashMap<Long, Long>();

    public ChunkAnimator() {
        super("Chunk Animator", "Pedaços novos sobem em vez de piscar na tela.", Category.PERFORMANCE);
        instance = this;
    }

    /** Quantos blocos o pedaço ainda está abaixo do lugar. */
    public static float offset(long position) {
        if (instance == null || !instance.isEnabled()) {
            return 0;
        }
        long now = System.currentTimeMillis();
        Long first = instance.seen.get(position);
        if (first == null) {
            instance.seen.put(position, now);
            first = now;
        }
        double left = 1 - (now - first) / (instance.seconds.get() * 1000);
        return left <= 0 ? 0 : (float) (DEPTH * left * left);
    }

    @Override
    protected void onTick() {
        if (net.minecraft.client.Minecraft.getMinecraft().theWorld == null || seen.size() > 60000) {
            seen.clear();
        }
    }

    @Override
    protected void onDisable() {
        seen.clear();
    }
}
