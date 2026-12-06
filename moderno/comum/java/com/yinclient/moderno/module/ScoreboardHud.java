package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Scene.Sidebar;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;

/** Redesenha a barra lateral do placar como um elemento de HUD. */
final class ScoreboardHud extends Hud {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final BooleanSetting hidden = register(new BooleanSetting("Ocultar", false));
    private final BooleanSetting numbers = register(new BooleanSetting("Números", true));

    private final Platform platform;

    ScoreboardHud(Platform platform) {
        super("Scoreboard", Category.PVP, 99, 52);
        this.platform = platform;
    }

    @Override
    public boolean hidesScoreboard() {
        return true;
    }

    /** O placar a desenhar, ou {@code null}; no editor, sem placar, vale o exemplo. */
    private Sidebar board() {
        Sidebar board = platform.sidebar();
        return board != null && hidden.get() && !editing() ? null : board;
    }

    private int rows(Sidebar board) {
        return board == null ? 2 : board.names.size();
    }

    private int measure(Canvas canvas, Sidebar board) {
        if (board == null) {
            return Math.max(canvas.textWidth("Placar de exemplo"), canvas.textWidth("Outro jogador")) + 2 * PADDING;
        }
        int widest = canvas.richWidth(board.title);
        for (int i = 0; i < board.names.size(); i++) {
            int line = canvas.richWidth(board.names.get(i));
            if (numbers.get()) {
                line += canvas.textWidth("  ") + canvas.richWidth(board.values.get(i));
            }
            widest = Math.max(widest, line);
        }
        return widest + 2 * PADDING;
    }

    private boolean empty(Sidebar board) {
        return board == null && !editing();
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        Sidebar board = board();
        return empty(board) ? 0 : measure(canvas, board);
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        Sidebar board = board();
        return empty(board) ? 0 : (rows(board) + 1) * LINE + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        Sidebar board = board();
        if (empty(board)) {
            return;
        }
        int width = measure(canvas, board);
        box(canvas, 0, 0, width, (rows(board) + 1) * LINE + 2 * PADDING);
        if (board == null) {
            centered(canvas, "Placar de exemplo", 0, PADDING, width);
            text(canvas, "Jogador", PADDING, PADDING + LINE + 1);
            text(canvas, "Outro jogador", PADDING, PADDING + 2 * LINE + 1);
            return;
        }
        rich(canvas, board.title, (width - canvas.richWidth(board.title)) / 2, PADDING);
        for (int i = 0; i < board.names.size(); i++) {
            int y = PADDING + (i + 1) * LINE + 1;
            rich(canvas, board.names.get(i), PADDING, y);
            if (numbers.get()) {
                Object value = board.values.get(i);
                rich(canvas, value, width - PADDING - canvas.richWidth(value), y);
            }
        }
    }
}
