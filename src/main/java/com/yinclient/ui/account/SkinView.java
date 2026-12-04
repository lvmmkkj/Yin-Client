package com.yinclient.ui.account;

import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.skin.OfflineSkins;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.TextInput;
import com.yinclient.ui.widget.View;
import com.yinclient.util.Desktops;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** As opções de skin de uma conta offline. */
final class SkinView implements View {

    private interface Operation {
        void run() throws IOException;
    }

    private static final int MIN_CARD = 56;
    private static final int FACE = 24;
    private static final int CARD_HEIGHT = FACE + 22;

    private final OfflineSkins skins;
    private final String name;
    private final Consumer<String> report;
    private final TextInput nick = new TextInput("", 16, value -> {
    });

    SkinView(OfflineSkins skins, String name, Consumer<String> report) {
        this.skins = skins;
        this.name = name;
        this.report = report;
    }

    /** Pede a skin do nick digitado. */
    void submit() {
        String wanted = nick.get().trim();
        if (!wanted.isEmpty()) {
            report.accept("");
            skins.copy(wanted, name);
        }
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        if (skins.isBlocked()) {
            return paragraph(canvas, "O acesso aos cosméticos desta instalação foi suspenso, e a troca de skin"
                    + " faz parte dele.", x, y, width, Theme.TEXT_MUTED);
        }
        int offset = canvas.text("COPIAR DE UM NICK ORIGINAL", x, y, width, Theme.ACCENT) + Theme.GAP;
        int button = canvas.buttonWidth("Copiar");
        canvas.textBox(x, y + offset, width - button - Theme.GAP, nick, nick.get(), "Nick da conta",
                (mx, b) -> canvas.focus.input = nick);
        if (skins.isDownloading()) {
            canvas.disabledButton(x + width - button, y + offset, button, "Copiar");
        } else {
            canvas.button(x + width - button, y + offset, button, "Copiar", false, (mx, b) -> submit());
        }
        offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        if (!skins.status().isEmpty()) {
            offset += paragraph(canvas, skins.status(), x, y + offset, width, Theme.TEXT);
        }
        offset += Theme.PADDING;

        offset += canvas.text("SUAS SKINS", x, y + offset, width, Theme.ACCENT) + Theme.GAP;
        offset += cards(canvas, x, y + offset, width) + Theme.GAP;
        canvas.button(x, y + offset, canvas.buttonWidth("Abrir pasta das skins"), "Abrir pasta das skins", false,
                (mx, b) -> {
                    if (!Desktops.open(skins.folder())) {
                        report.accept("Abra a pasta yinclient/skins manualmente.");
                    }
                });
        offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        offset += paragraph(canvas, "Coloque ali um PNG de skin (64x64 ou 64x32).", x, y + offset, width,
                Theme.TEXT_MUTED) + Theme.PADDING;

        if (!skins.fileOf(name).isEmpty()) {
            offset += canvas.text("BRAÇOS", x, y + offset, width, Theme.ACCENT) + Theme.GAP;
            int wide = canvas.buttonWidth("Largos (Steve)");
            boolean thin = skins.isThin(name);
            canvas.button(x, y + offset, wide, "Largos (Steve)", !thin,
                    (mx, b) -> attempt(() -> skins.setThin(name, false)));
            canvas.button(x + wide + Theme.GAP, y + offset, canvas.buttonWidth("Finos (Alex)"), "Finos (Alex)",
                    thin, (mx, b) -> attempt(() -> skins.setThin(name, true)));
            offset += Theme.CONTROL_HEIGHT + Theme.PADDING;
        }

        offset += paragraph(canvas, "A skin aparece só na sua tela. Para os outros verem, o servidor precisa"
                + " oferecer isso; muitos têm o comando /skin.", x, y + offset, width, Theme.TEXT_MUTED);
        return offset;
    }

    /** A grade: a skin padrão e um cartão por arquivo da pasta. */
    private int cards(Canvas canvas, int x, int y, int width) {
        List<String> files = new ArrayList<String>();
        files.add("");
        files.addAll(skins.files());
        int columns = Math.max(1, (width + Theme.GAP) / (MIN_CARD + Theme.GAP));
        int card = (width - (columns - 1) * Theme.GAP) / columns;
        String selected = skins.fileOf(name);
        for (int i = 0; i < files.size(); i++) {
            String file = files.get(i);
            int cardX = x + i % columns * (card + Theme.GAP);
            int cardY = y + i / columns * (CARD_HEIGHT + Theme.GAP);
            boolean active = file.equals(selected);
            RenderUtils.roundedRect(cardX, cardY, card, CARD_HEIGHT, Theme.RADIUS,
                    active ? Theme.ACCENT_SOFT
                            : canvas.hovered(cardX, cardY, card, CARD_HEIGHT) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            if (active) {
                RenderUtils.roundedBorder(cardX, cardY, card, CARD_HEIGHT, Theme.RADIUS, Theme.ACCENT);
            }
            ResourceLocation texture = file.isEmpty()
                    ? skins.standard(name).texture : skins.texture(file);
            if (texture != null) {
                PlayerPreview.face(texture, cardX + (card - FACE) / 2, cardY + 5, FACE);
            }
            String label = file.isEmpty() ? "Padrão" : texture == null ? "Inválida"
                    : file.substring(0, file.length() - 4).replace("mojang_", "");
            label = canvas.font.trimStringToWidth(label, card - 4);
            canvas.font.drawString(label, cardX + (card - canvas.font.getStringWidth(label)) / 2,
                    cardY + FACE + 10, active ? Theme.TEXT : Theme.TEXT_MUTED);
            canvas.area(cardX, cardY, card, CARD_HEIGHT, (mx, b) -> attempt(() -> {
                if (file.isEmpty()) {
                    skins.clear(name);
                } else {
                    skins.choose(name, file);
                }
                report.accept("");
            }));
        }
        int rows = (files.size() + columns - 1) / columns;
        return rows * (CARD_HEIGHT + Theme.GAP) - Theme.GAP;
    }

    private static int paragraph(Canvas canvas, String text, int x, int y, int width, int color) {
        int offset = 0;
        for (String line : canvas.wrap(text, width)) {
            offset += canvas.text(line, x, y + offset, width, color);
        }
        return offset;
    }

    private void attempt(Operation operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException e) {
            report.accept(e.getMessage());
        } catch (IOException e) {
            LogManager.getLogger("YinClient").error("Falha ao salvar a skin", e);
            report.accept("Falha ao salvar a skin. Veja o log.");
        }
    }
}
