package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.WorldPainter;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.NumberSetting;

/** Substitui o contorno do bloco mirado, com cor e preenchimento. */
final class BlockOverlay extends YinModule {

    /** Folga que evita a disputa de profundidade com as faces do bloco. */
    private static final double MARGIN = 0.002;

    private final ColorSetting outline = register(new ColorSetting("Cor do contorno", 0xFF7C6CFF));
    private final NumberSetting thickness = new NumberSetting("Espessura", 2.0, 1.0, 6.0, 0.5);
    private final BooleanSetting filled = register(new BooleanSetting("Preenchimento", false));
    private final ColorSetting fill = register(new ColorSetting("Cor do preenchimento", 0x337C6CFF));

    private final Platform platform;

    BlockOverlay(Platform platform) {
        super("Block Overlay", Category.PVP);
        this.platform = platform;
        if (platform.lineWidth()) {
            register(thickness);
        }
    }

    @Override
    public boolean hidesBlockOutline() {
        return true;
    }

    @Override
    public void world(WorldPainter painter, boolean outlineWanted) {
        // Só onde o jogo desenharia o dele: nem com F1, nem no modo aventura.
        double[] block = outlineWanted ? platform.targetBlock() : null;
        if (block == null) {
            return;
        }
        double[] box = {block[0] - MARGIN, block[1] - MARGIN, block[2] - MARGIN,
                block[3] + MARGIN, block[4] + MARGIN, block[5] + MARGIN};
        if (filled.get()) {
            painter.fill(box, fill.current());
        }
        painter.box(box, outline.current(), thickness.getFloat());
    }
}
