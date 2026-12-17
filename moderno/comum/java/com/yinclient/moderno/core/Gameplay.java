package com.yinclient.moderno.core;

import com.yinclient.module.impl.performance.OptionOverride;

import java.util.List;
import java.util.function.UnaryOperator;

/** O que os módulos de PvP e visuais precisam do jogo. */
public interface Gameplay {

    /** Teclas oferecidas para os atalhos dos módulos. */
    enum Hotkey {
        C("C"), Z("Z"), X("X"), V("V"), R("R"), G("G"), LEFT_ALT("Alt esquerdo"), Y("Y"), U("U"), J("J");

        private final String label;

        Hotkey(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public static String[] labels() {
            Hotkey[] all = values();
            String[] labels = new String[all.length];
            for (int i = 0; i < all.length; i++) {
                labels[i] = all[i].label;
            }
            return labels;
        }

        public static Hotkey of(String label) {
            for (Hotkey key : values()) {
                if (key.label.equals(label)) {
                    return key;
                }
            }
            return C;
        }
    }

    /** Uma peça equipada. */
    final class Equipment {
        /** O item do jogo, para desenhar o ícone. */
        public final Object stack;
        /** Usos restantes e máximos; máximo zero para o que não gasta. */
        public final int left;
        public final int max;
        public final int count;

        public Equipment(Object stack, int left, int max, int count) {
            this.stack = stack;
            this.left = left;
            this.max = max;
            this.count = count;
        }
    }

    boolean hotkeyDown(Hotkey key);

    /** Do capacete às botas, seguidos do item na mão quando pedido; posições vazias são nulas. */
    List<Equipment> equipment(boolean held);

    /** Uma armadura de diamante, para posicionar o elemento sem estar equipado. */
    List<Equipment> sampleEquipment(boolean held);

    /** Nome, tempo restante e nome de tradução (para o ícone) dos efeitos ativos, em ordem de nome. */
    List<String[]> effects();

    /** O jogador atual, ou {@code null}; serve para notar renascimento e troca de mundo. */
    Object player();

    boolean isSelf(Object entity);

    int ownHurtTime();

    /** Número da entidade se ela é um ser vivo, ou -1. */
    int livingId(Object entity);

    /** Tempo de dano do ser vivo com o número dado, ou -1 se ele não está no mundo. */
    int hurtTime(int id);

    /** Distância do olho ao ponto mirado na entidade, ou um valor negativo. */
    double reachTo(Object entity);

    boolean aimingAtLiving();

    boolean spectator();

    /** Tamanho de uma unidade da interface em pixels da tela. */
    float guiScale();

    float pitch();

    boolean smoothCamera();

    void smoothCamera(boolean smooth);

    /** Põe a câmera atrás do jogador e devolve o que é preciso para voltar à anterior. */
    Runnable thirdPerson();

    /** Brilho acima do máximo das opções, escrito sem passar pela validação do jogo. */
    OptionOverride<Double> gamma(UnaryOperator<Double> target);
}
