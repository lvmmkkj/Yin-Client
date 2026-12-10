package com.yinclient.moderno.ui;

import java.util.List;

/** Alinhamento magnético em um eixo: bordas e centro da tela e dos outros elementos. */
final class Snap {

    static final int NONE = -1;

    /** Posição ajustada e a linha em que o elemento encaixou, ou {@link #NONE}. */
    static final class Result {
        final int position;
        final int line;
        private final int distance;

        private Result(int position, int line, int distance) {
            this.position = position;
            this.line = line;
            this.distance = distance;
        }

        /** Mantém o encaixe mais próximo entre este e o candidato. */
        private Result closer(int moved, int target, int delta) {
            return Math.abs(delta) < distance ? new Result(moved, target, Math.abs(delta)) : this;
        }
    }

    private Snap() {
    }

    /**
     * @param others pares {início, tamanho} dos demais elementos neste eixo
     * @param reach  distância máxima em que o encaixe acontece; zero não alinha
     */
    static Result axis(int position, int size, int screen, List<int[]> others, int reach) {
        Result best = new Result(position, NONE, reach + 1);
        if (reach <= 0) {
            return best;
        }
        best = edge(best, position, 0, 0);
        best = edge(best, position, size, screen);
        best = edge(best, position, size / 2, screen / 2);
        for (int[] other : others) {
            int start = other[0];
            int end = other[0] + other[1];
            // Alinhar bordas iguais ou encostar nas opostas.
            best = edge(best, position, 0, start);
            best = edge(best, position, 0, end);
            best = edge(best, position, size, end);
            best = edge(best, position, size, start);
            best = edge(best, position, size / 2, start + other[1] / 2);
        }
        return best;
    }

    /** @param anchor ponto do elemento, a partir do início, que deve cair na linha. */
    private static Result edge(Result best, int position, int anchor, int line) {
        return best.closer(line - anchor, line, position + anchor - line);
    }
}
