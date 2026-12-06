package com.yinclient.moderno.game;

import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;

/** A barra lateral própria da cor de um time, ou {@code null}. */
final class TeamSlots {

    private TeamSlots() {
    }

    static DisplaySlot of(PlayerTeam team) {
        return team.getColor().map(TeamColor::displaySlot).orElse(null);
    }
}
