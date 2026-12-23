package com.yinclient.moderno.core;

import com.yinclient.module.impl.performance.OptionOverride;

import java.util.List;
import java.util.function.UnaryOperator;

/** O que os módulos que mexem no mundo, na câmera e nas barras do jogo precisam saber. */
public interface Scene {

    /** Uma entidade visível, já posicionada para o quadro atual. */
    final class Target {
        public final boolean player;
        public final boolean living;
        public final double[] box;
        public final double[] eye;
        public final double[] look;

        public Target(boolean player, boolean living, double[] box, double[] eye, double[] look) {
            this.player = player;
            this.living = living;
            this.box = box;
            this.eye = eye;
            this.look = look;
        }
    }

    /** Vida de um ser vivo, para o Health Tags. */
    final class Health {
        public final String name;
        public final boolean player;
        public final float current;
        public final float max;
        public final float absorption;
        /** Distância do próprio jogador, em blocos. */
        public float distance;

        public Health(String name, boolean player, float current, float max, float absorption) {
            this.name = name;
            this.player = player;
            this.current = current;
            this.max = max;
            this.absorption = absorption;
        }
    }

    /** A vida do ser vivo com esse número, ou {@code null} se ele não está mais no mundo ou está invisível. */
    Health health(int id);

    /** O que decide as variações do campo de visão. */
    final class Motion {
        public boolean flying;
        public double speed;
        public float walkSpeed;
        public boolean sprinting;
        public boolean sneaking;
        /** Há quantos ticks o arco está puxado, ou negativo sem arco. */
        public int bowTicks;
        public boolean scoping;
        /** A opção "Efeitos do campo de visão" do jogo, de 0 a 1. */
        public float effectScale;
    }

    /** A barra lateral do placar; os textos são os do jogo, com as cores deles. */
    final class Sidebar {
        public final Object title;
        public final List<Object> names;
        public final List<Object> values;

        public Sidebar(Object title, List<Object> names, List<Object> values) {
            this.title = title;
            this.names = names;
            this.values = values;
        }
    }

    final class Boss {
        public final Object name;
        public final float progress;
        public final int color;

        public Boss(Object name, float progress, int color) {
            this.name = name;
            this.progress = progress;
            this.color = color;
        }
    }

    /** Falso nas versões em que as linhas têm a espessura fixa do jogo. */
    boolean lineWidth();

    /** Entidades visíveis; invisíveis, suportes de armadura e o próprio jogador em 1ª pessoa ficam fora. */
    List<Target> targets();

    /** A caixa do bloco mirado, ou {@code null}. */
    double[] targetBlock();

    Motion motion();

    /** Campo de visão das opções, podendo passar dos limites do menu do jogo. */
    OptionOverride<Integer> fieldOfView(UnaryOperator<Integer> target);

    /** A opção "Agachar: alternar" do jogo, trocada sem ser salva. */
    OptionOverride<Boolean> toggleSneak(UnaryOperator<Boolean> target);

    /** Intensidade do tremor ao levar dano, de 0 a 1. */
    OptionOverride<Double> damageTilt(UnaryOperator<Double> target);

    /** O placar lateral, ou {@code null} quando o jogo não mostra nenhum. */
    Sidebar sidebar();

    List<Boss> bossBars();
}
