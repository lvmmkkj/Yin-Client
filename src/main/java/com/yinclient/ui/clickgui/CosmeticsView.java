package com.yinclient.ui.clickgui;

import com.yinclient.module.impl.visual.cosmetics.CapeImages;
import com.yinclient.module.impl.visual.cosmetics.CosmeticAccess;
import com.yinclient.module.impl.visual.cosmetics.Cosmetics;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.RoleBadge;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.Setting;
import com.yinclient.ui.Motion;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.SettingsView;
import com.yinclient.ui.widget.View;
import com.yinclient.util.Desktops;
import com.yinclient.util.ImagePicker;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Catálogo de cosméticos: lugares, cores e a grade de itens. */
final class CosmeticsView implements View {

    private static final int MIN_CARD = 62;
    private static final int THUMB = 48;
    private static final int[] SWATCHES = {0xFFECEEF4, 0xFF23252E, 0xFF8B7BFF, 0xFF4F8BFF, 0xFF4CD3F0,
            0xFFF272B6, 0xFFE5484D, 0xFFF29A4B, 0xFFF5C84C, 0xFF9B6B4A};

    private final Cosmetics cosmetics;
    private final SettingsView rows;
    /** Uma chave estável por item, para animar a seleção. */
    private final Object[][] keys = new Object[Slot.values().length][];
    /** Uma chave por arquivo da pasta de capas. */
    private final Map<String, Object> imageKeys = new HashMap<String, Object>();
    private Slot slot = Slot.CAPE;
    /** Filtro da lista: 0 tudo, 1 só os normais, 2 só os Pixel. */
    private int filter;
    /** O resultado do último envio de imagem. */
    private String imageStatus = "";
    private boolean choosing;
    private Runnable resetScroll = () -> {
    };

    CosmeticsView(Cosmetics cosmetics, Runnable back) {
        this.cosmetics = cosmetics;
        this.rows = new SettingsView(cosmetics, back);
        for (Slot each : Slot.values()) {
            Object[] row = new Object[each.count()];
            for (int i = 0; i < row.length; i++) {
                row[i] = new Object();
            }
            keys[each.ordinal()] = row;
        }
    }

    void onCategoryChange(Runnable action) {
        this.resetScroll = action;
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        if (cosmetics.isSuspended()) {
            return drawSuspended(canvas, x, y, width);
        }
        int offset = drawOutfits(canvas, x, y, width) + Theme.PADDING;
        offset += drawTabs(canvas, x, y + offset, width) + Theme.PADDING;
        if (cosmetics.selected(slot) != 0 || slot == Slot.CAPE) {
            offset += drawSwatches(canvas, x, y + offset, width) + Theme.PADDING;
        }
        if (slot == Slot.CAPE) {
            offset += drawImages(canvas, x, y + offset, width) + Theme.PADDING;
        }

        int columns = Math.max(1, (width + Theme.GAP) / (MIN_CARD + Theme.GAP));
        int card = (width - (columns - 1) * Theme.GAP) / columns;
        List<Integer> shown = new ArrayList<Integer>();
        for (int i = 0; i < slot.count(); i++) {
            if (i == 0 || slot == Slot.CAPE || filter == 0 || slot.pixel(i) == (filter == 2)) {
                shown.add(i);
            }
        }
        if (slot != Slot.CAPE) {
            String[] filters = {"Todos", "Normais", "Pixel"};
            int left = x;
            for (int i = 0; i < filters.length; i++) {
                final int chosen = i;
                int button = canvas.buttonWidth(filters[i]) + 8;
                canvas.button(left, y + offset, button, filters[i], filter == i, (mx, b) -> {
                    filter = chosen;
                    resetScroll.run();
                });
                left += button + Theme.GAP;
            }
            offset += Theme.CONTROL_HEIGHT + Theme.PADDING;
        }
        for (int first = 0; first < shown.size(); first += columns) {
            int last = Math.min(shown.size(), first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, canvas.wrap(slot.option(shown.get(i)), card - 4).size());
            }
            int height = THUMB + lines * Canvas.LINE + 6;
            for (int i = first; i < last; i++) {
                drawCard(canvas, shown.get(i), x + (i - first) * (card + Theme.GAP), y + offset, card, height);
            }
            offset += height + Theme.GAP;
        }
        offset += Theme.PADDING - Theme.GAP;

        offset += rows.setting(canvas, cosmetics.color(slot), x, y + offset, width) + Theme.GAP;
        for (Setting<?> setting : cosmetics.extras(slot)) {
            offset += rows.setting(canvas, setting, x, y + offset, width) + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    /** No lugar do catálogo, para quem perdeu o acesso. */
    private int drawSuspended(Canvas canvas, int x, int y, int width) {
        RoleBadge.drawSuspended(x + 1, y);
        canvas.font.drawString("Cosméticos suspensos", x + RoleBadge.SIZE + 5, y, Theme.TEXT);
        int offset = Canvas.LINE + Theme.PADDING;
        return offset + paragraph(canvas, "Esta instalação perdeu o acesso aos cosméticos por mau uso. "
                + "A decisão é definitiva.", x + 1, y + offset, width - 2);
    }

    private static int paragraph(Canvas canvas, String text, int x, int y, int width) {
        int offset = 0;
        for (String line : canvas.wrap(text, width)) {
            canvas.font.drawString(line, x, y + offset, Theme.TEXT_MUTED);
            offset += Canvas.LINE;
        }
        return offset;
    }

    /** As imagens do próprio usuário, liberadas depois do aceite das regras. */
    private int drawImages(Canvas canvas, int x, int y, int width) {
        CosmeticAccess access = cosmetics.access();
        if (access == null) {
            return 0;
        }
        canvas.font.drawString("Sua própria imagem", x + 1, y, Theme.TEXT_MUTED);
        int offset = Canvas.LINE + Theme.GAP;
        if (!access.acceptedRules()) {
            offset += paragraph(canvas, CosmeticAccess.RULES, x + 1, y + offset, width - 2) + Theme.GAP;
            String accept = "Li e aceito as regras";
            canvas.button(x, y + offset, canvas.buttonWidth(accept) + 8, accept, false, Theme.ACCENT,
                    (mx, b) -> access.acceptRules());
            return offset + Theme.CONTROL_HEIGHT;
        }
        CapeImages images = cosmetics.images();
        String send = choosing ? "Escolhendo..." : "Escolher imagem...";
        int sendWidth = canvas.buttonWidth("Escolher imagem...") + 8;
        if (choosing) {
            canvas.disabledButton(x, y + offset, sendWidth, send);
        } else {
            canvas.button(x, y + offset, sendWidth, send, false, Theme.ACCENT, (mx, b) -> chooseImage(images));
        }
        String open = "Abrir pasta";
        int openWidth = canvas.buttonWidth(open) + 8;
        int openX = x + sendWidth + Theme.GAP;
        if (sendWidth + Theme.GAP + openWidth > width) {
            openX = x;
            offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        }
        canvas.button(openX, y + offset, openWidth, open, false, (mx, b) -> {
            if (!Desktops.open(images.folder())) {
                imageStatus = "Abra a pasta yinclient/capas manualmente.";
            }
        });
        offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        if (!imageStatus.isEmpty()) {
            offset += paragraph(canvas, imageStatus, x + 1, y + offset, width - 2) + Theme.GAP;
        }
        List<String> names = images.names();
        if (names.isEmpty()) {
            return offset + paragraph(canvas, "Escolha uma imagem do computador e ela vira a sua capa. "
                    + "O formato ideal é 10 x 16.", x + 1, y + offset, width - 2);
        }
        int columns = Math.max(1, (width + Theme.GAP) / (MIN_CARD + Theme.GAP));
        int card = (width - (columns - 1) * Theme.GAP) / columns;
        int height = THUMB + Canvas.LINE + 8;
        for (int i = 0; i < names.size(); i++) {
            drawImage(canvas, images, names.get(i), x + i % columns * (card + Theme.GAP),
                    y + offset + i / columns * (height + Theme.GAP), card, height);
        }
        int rows = (names.size() + columns - 1) / columns;
        return offset + rows * (height + Theme.GAP) - Theme.GAP;
    }

    /** Abre a janela de arquivos; a imagem escolhida é guardada e já vestida. */
    private void chooseImage(CapeImages images) {
        Minecraft mc = Minecraft.getMinecraft();
        choosing = true;
        imageStatus = "Escolha a imagem na janela que abriu.";
        ImagePicker.pick("Escolha a imagem da capa", "*.png;*.jpg;*.jpeg;*.gif;*.bmp", file -> importImage(mc, images, file), () -> {
            choosing = false;
            imageStatus = "A janela de arquivos não abriu. Use \"Abrir pasta\" e coloque a imagem lá.";
        });
    }

    /** Roda fora da thread do jogo: só o resultado volta para ela. */
    private void importImage(Minecraft mc, CapeImages images, File file) {
        String added = null;
        String problem = "";
        if (file != null) {
            try {
                added = images.add(file);
            } catch (IllegalArgumentException e) {
                problem = e.getMessage();
            } catch (IOException e) {
                LogManager.getLogger("YinClient").warn("Capa não guardada", e);
                problem = "Não foi possível guardar a imagem. Veja o log.";
            }
        }
        String name = added;
        String message = problem;
        mc.addScheduledTask(() -> {
            choosing = false;
            imageStatus = message;
            if (name != null) {
                images.refresh(name);
                cosmetics.useImage(name);
                imageStatus = "Capa aplicada.";
            }
        });
    }

    private void drawImage(Canvas canvas, CapeImages images, String name, int x, int y, int width, int height) {
        boolean chosen = name.equals(cosmetics.capeImage());
        Object key = imageKeys.computeIfAbsent(name, unused -> new Object());
        card(canvas, key, chosen, x, y, width, height);
        int pictureHeight = THUMB - 2;
        int pictureWidth = pictureHeight * 10 / 16;
        if (!images.draw(name, x + (width - pictureWidth) / 2, y + 4, pictureWidth, pictureHeight)) {
            canvas.font.drawString("?", x + width / 2 - 2, y + THUMB / 2, Theme.TEXT_MUTED);
        }
        int dot = name.lastIndexOf('.');
        String title = dot > 0 ? name.substring(0, dot) : name;
        canvas.text(title, x + Math.max(2, (width - canvas.font.getStringWidth(title)) / 2), y + THUMB + 5,
                width - 4, chosen ? Theme.TEXT : Theme.TEXT_MUTED);
        canvas.area(x, y, width, height, (mx, b) -> cosmetics.useImage(name));
    }

    private static void card(Canvas canvas, Object key, boolean chosen, int x, int y, int width, int height) {
        float lit = Motion.progress(key, chosen);
        int base = canvas.hovered(x, y, width, height) ? Theme.SURFACE_HOVER : Theme.SURFACE;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 1,
                Motion.mix(base, Motion.mix(base, Theme.ACCENT, 0.22F), lit));
        if (lit > 0.01F) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS + 1, Motion.fade(Theme.ACCENT, lit));
        }
    }

    /** Conjuntos prontos e sorteio, para vestir tudo de uma vez. */
    private int drawOutfits(Canvas canvas, int x, int y, int width) {
        canvas.font.drawString("Conjuntos prontos", x + 1, y, Theme.TEXT_MUTED);
        int top = y + Canvas.LINE + Theme.GAP;
        int column = 0;
        int line = 0;
        for (Outfit outfit : Outfit.values()) {
            int button = canvas.buttonWidth(outfit.title()) + 8;
            if (column > 0 && column + button > width) {
                column = 0;
                line += Theme.CONTROL_HEIGHT + Theme.GAP;
            }
            canvas.button(x + column, top + line, button, "", false, (mx, b) -> cosmetics.wear(outfit));
            // Todo conjunto tem aura, e a cor dela é a mais viva.
            RenderUtils.circle(x + column + 7, top + line + Theme.CONTROL_HEIGHT / 2.0F, 2.5F,
                    outfit.color(Slot.AURA));
            canvas.font.drawString(outfit.title(), x + column + 13, top + line + 3, Theme.TEXT);
            column += button + Theme.GAP;
        }
        int shuffle = canvas.buttonWidth("Sortear");
        if (column > 0 && column + shuffle > width) {
            column = 0;
            line += Theme.CONTROL_HEIGHT + Theme.GAP;
        }
        canvas.button(x + column, top + line, shuffle, "Sortear", false, Theme.ACCENT, (mx, b) -> cosmetics.shuffle());
        return top - y + line + Theme.CONTROL_HEIGHT;
    }

    private int drawTabs(Canvas canvas, int x, int y, int width) {
        int column = 0;
        int line = 0;
        for (Slot each : Slot.values()) {
            int button = canvas.buttonWidth(each.title());
            if (column > 0 && column + button > width) {
                column = 0;
                line += Theme.CONTROL_HEIGHT + Theme.GAP;
            }
            canvas.button(x + column, y + line, button, each.title(), slot == each, (mx, b) -> {
                slot = each;
                resetScroll.run();
            });
            // Um ponto marca os lugares em uso.
            if (cosmetics.selected(each) != 0 && slot != each) {
                RenderUtils.circle(x + column + button - 3, y + line + 3, 1.5F, Theme.ACCENT);
            }
            column += button + Theme.GAP;
        }
        return line + Theme.CONTROL_HEIGHT;
    }

    private int drawSwatches(Canvas canvas, int x, int y, int width) {
        ColorSetting color = cosmetics.color(slot);
        int step = Math.min(17, width / SWATCHES.length);
        float radius = Math.min(6, step / 2.0F - 1);
        for (int i = 0; i < SWATCHES.length; i++) {
            int value = SWATCHES[i];
            float centerX = x + i * step + step / 2.0F;
            if (!color.isRainbow() && (color.get() & 0x00FFFFFF) == (value & 0x00FFFFFF)) {
                RenderUtils.softRing(centerX, y + 7, radius + 1.5F, 0.8F, Theme.TEXT);
            }
            RenderUtils.circle(centerX, y + 7, radius, value);
            canvas.area(x + i * step, y, step, 14, (mx, b) -> {
                color.setRainbow(false);
                color.set(color.get() & 0xFF000000 | value & 0x00FFFFFF);
            });
        }
        return 14;
    }

    private void drawCard(Canvas canvas, int index, int x, int y, int width, int height) {
        // Com uma imagem própria na capa, nenhum desenho do client aparece escolhido.
        boolean chosen = cosmetics.selected(slot) == index
                && (slot != Slot.CAPE || cosmetics.capeImage().isEmpty());
        card(canvas, keys[slot.ordinal()][index], chosen, x, y, width, height);
        if (index == 0) {
            float centerX = x + width / 2.0F;
            float centerY = y + 3 + THUMB / 2.0F;
            RenderUtils.softRing(centerX, centerY, 8, 1, Theme.TEXT_MUTED);
            RenderUtils.ribbon(new float[]{centerX - 5, centerX + 5, centerX + 6},
                    new float[]{centerY + 5, centerY - 5, centerY - 6}, 3, 1.2F, Theme.TEXT_MUTED);
        } else {
            cosmetics.drawThumbnail(slot, index, x + 3, y + 3, width - 6, THUMB - 2);
        }
        int textY = y + THUMB + 4;
        for (String line : canvas.wrap(slot.option(index), width - 4)) {
            canvas.font.drawString(line, x + (width - canvas.font.getStringWidth(line)) / 2, textY,
                    chosen ? Theme.TEXT : Theme.TEXT_MUTED);
            textY += Canvas.LINE;
        }
        canvas.area(x, y, width, height, (mx, b) -> cosmetics.select(slot, index));
    }
}
