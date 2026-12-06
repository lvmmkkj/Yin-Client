package com.yinclient.moderno.game;

import net.minecraft.ChatFormatting;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerTeam;

/** A barra lateral própria da cor de um time, ou {@code null}. */
final class TeamSlots {

    private TeamSlots() {
    }

    static DisplaySlot of(PlayerTeam team) {
        ChatFormatting color = team.getColor();
        if (color == null || !color.isColor()) {
            return null;
        }
        try {
            return DisplaySlot.valueOf("TEAM_" + color.name());
        } catch (IllegalArgumentException missing) {
            return null;
        }
    }
}
