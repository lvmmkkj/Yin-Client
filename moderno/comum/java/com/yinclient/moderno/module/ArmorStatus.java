package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Gameplay.Equipment;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Mostra a armadura, o item na mão e a durabilidade. */
final class ArmorStatus extends Hud {

    private static final int PADDING = 3;
    private static final int ICON = 16;
    private static final int ROW = 18;
    private static final String VERTICAL = "Vertical";
    private static final String PERCENT = "Percentual";
    private static final String HIDDEN = "Oculta";

    private final ModeSetting layout = register(new ModeSetting("Formato", VERTICAL, VERTICAL, "Horizontal"));
    private final ModeSetting durability = register(
            new ModeSetting("Durabilidade", "Restante", "Restante", PERCENT, HIDDEN));
    private final BooleanSetting held = register(new BooleanSetting("Item na mão", true));

    private final Platform platform;

    ArmorStatus(Platform platform) {
        super("ArmorStatus", Category.PVP, 99, 100);
        this.platform = platform;
    }

    private List<Equipment> pieces() {
        List<Equipment> worn = present(platform.equipment(held.get()));
        if (editing() && worn.isEmpty()) {
            return present(platform.sampleEquipment(held.get()));
        }
        return worn;
    }

    /** Só as posições ocupadas, para não sobrar buraco entre as peças. */
    private static List<Equipment> present(List<Equipment> pieces) {
        return pieces.stream().filter(Objects::nonNull).collect(Collectors.toList());
    }

    private int slots() {
        return Math.max(1, pieces().size());
    }

    private int textWidth(Canvas canvas) {
        return HIDDEN.equals(durability.get()) ? 0 : canvas.textWidth("0000");
    }

    private int cellWidth(Canvas canvas) {
        return Math.max(ICON, textWidth(canvas)) + 2;
    }

    private String label(Equipment piece) {
        if (HIDDEN.equals(durability.get())) {
            return "";
        }
        if (piece.max > 0) {
            return PERCENT.equals(durability.get()) ? Math.round(piece.left * 100.0F / piece.max) + "%"
                    : Integer.toString(piece.left);
        }
        return piece.count > 1 ? Integer.toString(piece.count) : "";
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        if (VERTICAL.equals(layout.get())) {
            int text = textWidth(canvas);
            return 2 * PADDING + ICON + (text > 0 ? PADDING + text : 0);
        }
        return 2 * PADDING + slots() * cellWidth(canvas);
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        if (VERTICAL.equals(layout.get())) {
            return 2 * PADDING + slots() * ROW;
        }
        return 2 * PADDING + ICON + (textWidth(canvas) > 0 ? Canvas.FONT_HEIGHT + 1 : 0);
    }

    @Override
    protected void drawContent(Canvas canvas) {
        List<Equipment> pieces = pieces();
        if (pieces.isEmpty()) {
            // No editor, fora de um mundo, não há itens de exemplo: mostra o nome para o quadro não ficar vazio.
            if (editing()) {
                box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
                centered(canvas, "Armadura", 0, (contentHeight(canvas) - Canvas.FONT_HEIGHT) / 2,
                        contentWidth(canvas));
            }
            return;
        }
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        for (int i = 0; i < pieces.size(); i++) {
            Equipment piece = pieces.get(i);
            String label = label(piece);
            if (VERTICAL.equals(layout.get())) {
                int y = PADDING + i * ROW;
                canvas.item(piece.stack, PADDING, y + 1);
                text(canvas, label, 2 * PADDING + ICON, y + 5);
            } else {
                int cell = cellWidth(canvas);
                int x = PADDING + i * cell;
                canvas.item(piece.stack, x + (cell - ICON) / 2, PADDING);
                text(canvas, label, x + (cell - canvas.textWidth(label)) / 2, PADDING + ICON + 1);
            }
        }
    }
}
