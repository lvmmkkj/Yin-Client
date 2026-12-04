package com.yinclient.module.impl.visual;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;

import java.util.Locale;

/**
 * De onde vem a vida mostrada. Muitos servidores não enviam a vida real de outros jogadores
 * e publicam o valor no placar abaixo do nome; quando ele existe, é o mais confiável.
 */
final class HealthSource {

    private static final int BELOW_NAME = 2;

    private HealthSource() {
    }

    static float health(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && entity.worldObj != null) {
            Scoreboard board = entity.worldObj.getScoreboard();
            ScoreObjective objective = board.getObjectiveInDisplaySlot(BELOW_NAME);
            String name = ((EntityPlayer) entity).getName();
            if (objective != null && isHealth(objective.getDisplayName()) && board.entityHasObjective(name, objective)) {
                Score score = board.getValueFromObjective(name, objective);
                if (score.getScorePoints() > 0) {
                    return score.getScorePoints();
                }
            }
        }
        return entity.getHealth();
    }

    static boolean isHealth(String title) {
        String text = title.replaceAll("\u00a7.", "").trim().toLowerCase(Locale.ROOT);
        return text.contains("\u2764") || text.contains("\u2665") || text.equals("hp") || text.contains("health")
                || text.contains("vida");
    }

    /** Arredonda para cima em meios corações, sem casas decimais desnecessárias. */
    static String number(float value) {
        double halves = Math.ceil(value * 2) / 2;
        return halves == Math.rint(halves) ? Long.toString((long) halves) : Double.toString(halves);
    }
}
