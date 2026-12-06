package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Scene.Sidebar;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;

/** Lê o placar lateral do mesmo jeito que o jogo monta o dele. */
final class Sidebars {

    private static final int MAX_LINES = 15;
    private static final int SIDEBAR = 1;
    private static final int TEAM_SIDEBARS = 3;

    private Sidebars() {
    }

    private static Objective objective(Minecraft mc) {
        Scoreboard board = mc.level.getScoreboard();
        PlayerTeam team = board.getPlayersTeam(mc.player.getScoreboardName());
        Objective objective = null;
        // Times coloridos podem ter uma barra lateral própria.
        if (team != null && team.getColor().getId() >= 0) {
            objective = board.getDisplayObjective(TEAM_SIDEBARS + team.getColor().getId());
        }
        return objective != null ? objective : board.getDisplayObjective(SIDEBAR);
    }

    static Sidebar read() {
        Minecraft mc = Minecraft.getInstance();
        Objective objective = mc.level == null || mc.player == null ? null : objective(mc);
        if (objective == null) {
            return null;
        }
        Scoreboard board = objective.getScoreboard();
        List<Score> scores = new ArrayList<>(board.getPlayerScores(objective));
        scores.removeIf(score -> score.getOwner() == null || score.getOwner().startsWith("#"));
        List<Object> names = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        // A lista vem em ordem crescente; a maior pontuação fica no topo.
        for (int i = scores.size() - 1; i >= Math.max(0, scores.size() - MAX_LINES); i--) {
            Score score = scores.get(i);
            names.add(PlayerTeam.formatNameForTeam(board.getPlayersTeam(score.getOwner()),
                    Component.literal(score.getOwner())));
            values.add(Component.literal(Integer.toString(score.getScore())).withStyle(ChatFormatting.RED));
        }
        return new Sidebar(objective.getDisplayName(), names, values);
    }
}
