package com.yinclient.ui.account;

import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.skin.OfflineSkins;
import com.yinclient.staff.client.SkinShare;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.TextInput;
import com.yinclient.ui.widget.View;
import com.yinclient.util.Desktops;
import com.yinclient.util.ImagePicker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

import java.io.File;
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

    private boolean choosing;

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
        int send = canvas.buttonWidth("Escolher imagem...") + 8;
        if (choosing) {
            canvas.disabledButton(x, y + offset, send, "Escolhendo...");
        } else {
            canvas.button(x, y + offset, send, "Escolher imagem...", false, Theme.ACCENT, (mx, b) -> chooseImage());
        }
        int open = canvas.buttonWidth("Abrir pasta") + 8;
        int openX = x + send + Theme.GAP;
        if (send + Theme.GAP + open > width) {
            openX = x;
            offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        }
        canvas.button(openX, y + offset, open, "Abrir pasta", false, (mx, b) -> {
            if (!Desktops.open(skins.folder())) {
                report.accept("Abra a pasta yinclient/skins manualmente.");
            }
        });
        offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        offset += paragraph(canvas, "Escolha um PNG de skin (64x64 ou 64x32) do computador.", x, y + offset, width,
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

        offset += sharing(canvas, x, y + offset, width);
        return offset;
    }

    /** As duas escolhas de compartilhamento, desligadas até a pessoa querer. */
    private int sharing(Canvas canvas, int x, int y, int width) {
        SkinShare share = skins.share();
        int offset = canvas.text("ENTRE USUÁRIOS DO CLIENT", x, y, width, Theme.ACCENT) + Theme.GAP;
        offset += option(canvas, x, y + offset, width, "Mostrar minha skin", share.isSharing(),
                () -> share.setSharing(!share.isSharing()));
        if (!share.status().isEmpty()) {
            offset += paragraph(canvas, share.status(), x, y + offset, width, Theme.TEXT) + Theme.GAP;
        }
        offset += option(canvas, x, y + offset, width, "Ver skins dos outros", share.isViewing(),
                () -> share.setViewing(!share.isViewing()));
        offset += paragraph(canvas, "Vale em servidores offline, só entre quem usa o client. Ao mostrar a sua,"
                + " o servidor do client guarda o seu nick e a imagem, e o nick fica preso a este computador."
                + " Ao ver as dos outros, os nicks da partida são consultados nele."
                + " No chat: /skinocultar nick e /skindenunciar nick.", x, y + offset, width, Theme.TEXT_MUTED);
        return offset;
    }

    private static int option(Canvas canvas, int x, int y, int width, String label, boolean on, Runnable toggle) {
        String state = on ? "ON" : "OFF";
        int button = canvas.buttonWidth("OFF") + 8;
        canvas.text(label, x, y + 3, width - button - Theme.GAP, Theme.TEXT);
        canvas.button(x + width - button, y, button, state, on, (mx, b) -> toggle.run());
        return Theme.CONTROL_HEIGHT + Theme.GAP;
    }

    /** Abre a janela de arquivos; a skin escolhida é guardada e já vestida. */
    private void chooseImage() {
        Minecraft mc = Minecraft.getMinecraft();
        choosing = true;
        report.accept("Escolha a skin na janela que abriu.");
        ImagePicker.pick("Escolha a skin", "*.png", file -> importSkin(mc, file), () -> {
            choosing = false;
            report.accept("A janela não abriu. Use \"Abrir pasta\".");
        });
    }

    /** Roda fora da thread do jogo: só o resultado volta para ela. */
    private void importSkin(Minecraft mc, File file) {
        String added = null;
        String problem = "";
        if (file != null) {
            try {
                added = skins.add(file);
            } catch (IllegalArgumentException e) {
                problem = e.getMessage();
            } catch (IOException e) {
                LogManager.getLogger("YinClient").warn("Skin não guardada", e);
                problem = "Falha ao guardar a skin. Veja o log.";
            }
        }
        String copy = added;
        String message = problem;
        mc.addScheduledTask(() -> {
            choosing = false;
            report.accept(message);
            if (copy != null) {
                attempt(() -> {
                    skins.choose(name, copy);
                    report.accept("Skin aplicada.");
                });
            }
        });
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
