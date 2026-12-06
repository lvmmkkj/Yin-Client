package com.yinclient.module.impl.pvp;

/**
 * Conta golpes seguidos. Um golpe só vale quando o alvo passa a mostrar dano, e o
 * combo acaba quando o jogador é ferido, troca de alvo ou fica sem acertar.
 */
public final class ComboTracker {

    /** Prazo para o servidor confirmar o dano no alvo, em ticks. */
    static final int CONFIRM_TICKS = 20;

    private static final int NONE = -1;

    private int combo;
    private int comboTarget = NONE;
    private int pendingTarget = NONE;
    private int pendingHurt;
    private int pendingAge;
    private int idle;
    private int selfHurt;

    public int getCombo() {
        return combo;
    }

    /** @param targetHurt tempo de dano que o alvo mostrava no momento do golpe. */
    public void attack(int target, int targetHurt) {
        // Cliques repetidos antes da confirmação não renovam o prazo nem a referência.
        if (pendingTarget != target) {
            pendingTarget = target;
            pendingHurt = targetHurt;
            pendingAge = 0;
        }
    }

    /** Alvo aguardando confirmação, ou -1. */
    public int getPendingTarget() {
        return pendingTarget;
    }

    /**
     * @param ownHurt    tempo de dano do jogador neste tick.
     * @param targetHurt tempo de dano do alvo pendente, ou -1 se ele sumiu.
     * @param timeout    ticks sem acertar até o combo acabar.
     */
    public void tick(int ownHurt, int targetHurt, int timeout) {
        boolean wasHit = ownHurt > selfHurt;
        selfHurt = ownHurt;
        if (wasHit) {
            reset();
            return;
        }
        if (combo > 0 && ++idle >= timeout) {
            combo = 0;
            comboTarget = NONE;
        }
        if (pendingTarget == NONE) {
            return;
        }
        if (targetHurt > pendingHurt) {
            combo = pendingTarget == comboTarget ? combo + 1 : 1;
            comboTarget = pendingTarget;
            idle = 0;
            pendingTarget = NONE;
        } else if (targetHurt < 0 || ++pendingAge >= CONFIRM_TICKS) {
            pendingTarget = NONE;
        } else {
            pendingHurt = targetHurt;
        }
    }

    public void reset() {
        combo = 0;
        comboTarget = NONE;
        pendingTarget = NONE;
        idle = 0;
    }
}
