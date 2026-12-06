package com.yinclient.moderno.game;

import com.yinclient.moderno.core.Scene.Sidebar;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.network.chat.numbers.StyledFormat;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lê o placar lateral do mesmo jeito que o jogo monta o dele. */
final class Sidebars {

    private static final int MAX_LINES = 15;

    private Sidebars() {
    }

    private static Objective objective(Minecraft mc) {
        Scoreboard board = mc.level.getScoreboard();
        PlayerTeam team = board.getPlayersTeam(mc.player.getScoreboardName());
        Objective objective = null;
        // Times coloridos podem ter uma barra lateral própria.
        if (team != null) {
            DisplaySlot slot = TeamSlots.of(team);
            if (slot != null) {
                objective = board.getDisplayObjective(slot);
            }
        }
        return objective != null ? objective : board.getDisplayObjective(DisplaySlot.SIDEBAR);
    }

    static Sidebar read() {
        Minecraft mc = Minecraft.getInstance();
        Objective objective = mc.level == null || mc.player == null ? null : objective(mc);
        if (objective == null) {
            return null;
        }
        Scoreboard board = objective.getScoreboard();
        NumberFormat format = objective.numberFormatOrDefault(StyledFormat.SIDEBAR_DEFAULT);
        List<PlayerScoreEntry> scores = new ArrayList<>(board.listPlayerScores(objective));
        scores.removeIf(PlayerScoreEntry::isHidden);
        scores.sort(Comparator.comparingInt((PlayerScoreEntry entry) -> entry.value()).reversed()
                .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER));
        List<Object> names = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        for (PlayerScoreEntry score : scores.subList(0, Math.min(MAX_LINES, scores.size()))) {
            names.add(PlayerTeam.formatNameForTeam(board.getPlayersTeam(score.owner()), score.ownerName()));
            values.add(score.formatValue(format));
        }
        return new Sidebar(objective.getDisplayName(), names, values);
    }
}
