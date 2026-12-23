package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Performance.EntityKind;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.module.impl.performance.Occlusion;
import com.yinclient.setting.BooleanSetting;

import java.util.HashMap;
import java.util.Map;

/**
 * Não desenha o que está totalmente escondido atrás de blocos inteiros. Jogadores, chefes e
 * tudo o que o jogo mostra através das paredes ficam de fora.
 */
final class EntityCulling extends YinModule {

    /** Validade de uma resposta antes de olhar de novo. */
    private static final long FRESH = 150_000_000L;
    /** Uma resposta mais velha que isto não esconde nada. */
    private static final long EXPIRED = 600_000_000L;
    /** Quantas verificações cabem em um tick, para o próprio módulo não pesar. */
    private static final int BUDGET = 60;
    private static final double NEAR = 6 * 6;
    private static final double FAR = 64 * 64;

    private static final class Seen {
        private long checkedAt;
        private boolean hidden;
    }

    private final BooleanSetting entities = register(new BooleanSetting("Mobs, itens e objetos", true));
    private final BooleanSetting blocks = register(new BooleanSetting("Baús, placas e cabeças", true));
    private final Platform platform;
    private final Occlusion.Opaque opaque;
    private final Map<Object, Seen> answers = new HashMap<>();
    private int left = BUDGET;
    private int sweep;
    private Object world;

    EntityCulling(Platform platform) {
        super("Entity Culling", Category.PERFORMANCE);
        this.platform = platform;
        opaque = platform::opaque;
    }

    @Override
    public void tick() {
        left = BUDGET;
        if (world != platform.world()) {
            world = platform.world();
            answers.clear();
        }
        if (++sweep >= 100) {
            sweep = 0;
            long now = System.nanoTime();
            answers.values().removeIf(seen -> now - seen.checkedAt > EXPIRED);
        }
    }

    @Override
    protected void disable() {
        answers.clear();
        world = null;
    }

    @Override
    public boolean rendersEntity(Object entity, double cameraX, double cameraY, double cameraZ) {
        // Na terceira pessoa a câmera está fora do olho; nada é escondido.
        if (!entities.get() || world == null || world != platform.world() || !platform.firstPerson()
                || platform.kind(entity) == EntityKind.PROTECTED) {
            return true;
        }
        return !hidden(entity, platform.bounds(entity), cameraX, cameraY, cameraZ);
    }

    @Override
    public boolean rendersBlock(Object block, double[] box, double cameraX, double cameraY, double cameraZ) {
        return !blocks.get() || world == null || world != platform.world() || !platform.firstPerson()
                || !hidden(block, box, cameraX, cameraY, cameraZ);
    }

    private boolean hidden(Object key, double[] box, double cameraX, double cameraY, double cameraZ) {
        double x = (box[0] + box[3]) / 2 - cameraX;
        double y = (box[1] + box[4]) / 2 - cameraY;
        double z = (box[2] + box[5]) / 2 - cameraZ;
        double distance = x * x + y * y + z * z;
        if (distance < NEAR || distance > FAR) {
            return false;
        }
        long now = System.nanoTime();
        Seen seen = answers.get(key);
        if (seen != null && now - seen.checkedAt < FRESH) {
            return seen.hidden;
        }
        if (left <= 0) {
            return seen != null && now - seen.checkedAt < EXPIRED && seen.hidden;
        }
        left--;
        if (seen == null) {
            seen = new Seen();
            answers.put(key, seen);
        }
        seen.hidden = !Occlusion.visible(opaque, cameraX, cameraY, cameraZ,
                box[0] - 0.2, box[1] - 0.1, box[2] - 0.2, box[3] + 0.2, box[4] + 0.4, box[5] + 0.2);
        seen.checkedAt = now;
        return seen.hidden;
    }
}
