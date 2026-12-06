package com.yinclient.moderno.core;

import com.yinclient.module.impl.performance.OptionOverride;

import java.util.List;
import java.util.function.UnaryOperator;

/** O que os módulos de desempenho precisam do jogo. */
public interface Performance {

    /** Ajustes gráficos que o FPS Boost troca enquanto está ligado. */
    enum Tweak {
        CLOUDS, ENTITY_SHADOWS, FAST_GRAPHICS, SMOOTH_LIGHT, PARTICLES, BIOME_BLEND, VSYNC
    }

    /** Papel de uma entidade na hora de decidir se ela pode deixar de ser desenhada. */
    enum EntityKind {
        /** Itens soltos e orbes de experiência. */
        DROP,
        /** Quadros e molduras. */
        DECOR,
        /** Nunca escondida: jogadores, chefes e tudo o que o jogo mostra através das paredes. */
        PROTECTED,
        OTHER
    }

    /** Trocas que formam o ajuste. */
    List<OptionOverride<?>> tweak(Tweak tweak);

    OptionOverride<Integer> frameLimit(UnaryOperator<Integer> target);

    OptionOverride<Integer> renderDistance(UnaryOperator<Integer> target);

    OptionOverride<Integer> simulationDistance(UnaryOperator<Integer> target);

    boolean windowActive();

    boolean firstPerson();

    /** O mundo atual, ou {@code null}; serve só para notar a troca. */
    Object world();

    EntityKind kind(Object entity);

    /** Caixa da entidade: mínimos x, y, z e máximos x, y, z. */
    double[] bounds(Object entity);

    /** Verdadeiro para um bloco que esconde tudo o que está atrás. */
    boolean opaque(int x, int y, int z);

    /** Partículas ativas agora. */
    int particles();
}
