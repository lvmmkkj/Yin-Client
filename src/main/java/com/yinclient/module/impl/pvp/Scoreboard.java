package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;

import java.util.ArrayList;
import java.util.List;

/** Redesenha a barra lateral do placar como um elemento de HUD. */
public class Scoreboard extends HudModule {

    /** Limite de linhas da barra original. */
    private static final int MAX_LINES = 15;
    private static final int PADDING = 4;
    private static final int LINE = 10;
    private static final int NUMBER_COLOR = 0xFFFF5555;

    private static final class Board {
        private final String title;
        private final List<String> names = new ArrayList<String>();
        private final List<String> values = new ArrayList<String>();

        private Board(String title) {
            this.title = title;
        }
    }

    private final BooleanSetting hidden = register(new BooleanSetting("Ocultar", false));
    private final BooleanSetting numbers = register(new BooleanSetting("Números", true));

    public Scoreboard() {
        super("Scoreboard", "Move, ajusta ou oculta o placar lateral.", Category.PVP, 99, 52);
    }

    @Override
    protected boolean hidesScoreboard() {
        return true;
    }

    private static ScoreObjective objective() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            return null;
        }
        net.minecraft.scoreboard.Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScorePlayerTeam team = scoreboard.getPlayersTeam(mc.thePlayer.getName());
        ScoreObjective objective = null;
        // Times coloridos podem ter uma barra lateral própria.
        if (team != null && team.getChatFormat().getColorIndex() >= 0) {
            objective = scoreboard.getObjectiveInDisplaySlot(3 + team.getChatFormat().getColorIndex());
        }
        return objective != null ? objective : scoreboard.getObjectiveInDisplaySlot(1);
    }

    /** Conteúdo a desenhar, ou {@code null} quando não há nada para mostrar. */
    private Board board() {
        ScoreObjective objective = objective();
        if (objective == null) {
            if (!isPreview()) {
                return null;
            }
            Board sample = new Board("Placar de exemplo");
            sample.names.add("Jogador");
            sample.values.add("12");
            sample.names.add("Outro jogador");
            sample.values.add("7");
            return sample;
        }
        if (hidden.get() && !isPreview()) {
            return null;
        }
        net.minecraft.scoreboard.Scoreboard scoreboard = objective.getScoreboard();
        List<Score> scores = new ArrayList<Score>();
        for (Score score : scoreboard.getSortedScores(objective)) {
            if (score.getPlayerName() != null && !score.getPlayerName().startsWith("#")) {
                scores.add(score);
            }
        }
        Board board = new Board(objective.getDisplayName());
        // A lista vem em ordem crescente; a maior pontuação fica no topo.
        for (int i = scores.size() - 1; i >= Math.max(0, scores.size() - MAX_LINES); i--) {
            Score score = scores.get(i);
            board.names.add(ScorePlayerTeam.formatPlayerName(
                    scoreboard.getPlayersTeam(score.getPlayerName()), score.getPlayerName()));
            board.values.add(Integer.toString(score.getScorePoints()));
        }
        return board;
    }

    private int width(FontRenderer font, Board board) {
        int widest = font.getStringWidth(board.title);
        for (int i = 0; i < board.names.size(); i++) {
            int line = font.getStringWidth(board.names.get(i));
            if (numbers.get()) {
                line += font.getStringWidth("  " + board.values.get(i));
            }
            widest = Math.max(widest, line);
        }
        return stretched(widest + 2 * PADDING);
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        Board board = board();
        return board == null ? 0 : width(font, board);
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        Board board = board();
        return board == null ? 0 : (board.names.size() + 1) * LINE + 2 * PADDING;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        Board board = board();
        if (board == null) {
            return;
        }
        int width = width(font, board);
        box(0, 0, width, (board.names.size() + 1) * LINE + 2 * PADDING);
        text(font, board.title, (width - font.getStringWidth(board.title)) / 2, PADDING);
        for (int i = 0; i < board.names.size(); i++) {
            int y = PADDING + (i + 1) * LINE + 1;
            text(font, board.names.get(i), PADDING, y);
            if (numbers.get()) {
                String value = board.values.get(i);
                text(font, value, width - PADDING - font.getStringWidth(value), y, NUMBER_COLOR);
            }
        }
    }
}
