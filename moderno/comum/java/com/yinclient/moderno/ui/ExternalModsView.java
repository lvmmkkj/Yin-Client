package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.render.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.util.ArrayList;
import java.util.List;

/** Os mods que o jogador pôs na pasta mods/, separados dos módulos do Yin. */
public final class ExternalModsView implements View {

    private static final int ROW = 14;

    private final Platform platform;
    private final List<String> mods = installed();
    private final List<Hit> hits = new ArrayList<>();
    private int offset;

    private final Runnable back;

    public ExternalModsView(Platform platform, Runnable back) {
        this.platform = platform;
        this.back = back;
    }

    /** "Nome versão" de cada mod de fora: sem o jogo, o carregador, a Fabric API, o Yin e os embutidos. */
    public static List<String> installed() {
        List<String> names = new ArrayList<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            String id = mod.getMetadata().getId();
            if (mod.getContainingMod().isPresent() || "builtin".equals(mod.getMetadata().getType())
                    || id.startsWith("fabric") || id.equals("yinclient") || id.equals("mixinextras")) {
                continue;
            }
            names.add(mod.getMetadata().getName() + "  " + mod.getMetadata().getVersion().getFriendlyString());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int wide = Math.min(260, width - 16);
        int tall = Math.min(220, height - 16);
        int left = (width - wide) / 2;
        int top = (height - tall) / 2;
        if (!platform.inWorld()) {
            MenuBackground.draw(platform, canvas, width, height, mouseX, mouseY);
        }
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, wide, tall, Theme.PANEL_RADIUS, Theme.PANEL);
        canvas.text("Mods externos (" + mods.size() + ")", left + 10, top + 10, Theme.TEXT, false);
        int rows = Math.max(1, (tall - 56) / ROW);
        offset = Math.max(0, Math.min(offset, mods.size() - rows));
        for (int i = offset; i < mods.size() && i < offset + rows; i++) {
            canvas.text(MenuView.fit(canvas, mods.get(i), wide - 20), left + 10, top + 28 + (i - offset) * ROW,
                    Theme.TEXT, false);
        }
        if (mods.isEmpty()) {
            canvas.text("Nenhum mod na pasta mods/.", left + 10, top + 28, Theme.TEXT_MUTED, false);
        }
        int half = (wide - 24) / 2;
        Hit.button(hits, canvas, left + 10, top + tall - 24, half, "Abrir pasta mods", mouseX, mouseY,
                () -> platform.openFile(FabricLoader.getInstance().getGameDir().resolve("mods")));
        Hit.button(hits, canvas, left + 14 + half, top + tall - 24, half, "Voltar", mouseX, mouseY, back);
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        Hit.click(hits, mouseX, mouseY, button);
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset -= direction;
    }
}
