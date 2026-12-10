package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.impl.visual.cosmetics.Loadout;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.module.impl.visual.cosmetics.YinCosmetics;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Catálogo de cosméticos no layout do client 1.8.9: palco com o personagem à esquerda e, à direita,
 * conjuntos prontos, peças, cores e a grade de itens com miniaturas.
 */
public final class CosmeticsView implements View {

    private static final int HEADER = 22;
    private static final int PAD = 6;
    private static final int ROW = 15;
    private static final int GAP = Theme.GAP;
    private static final int LINE = 9;
    private static final int MIN_CARD = 58;
    private static final int THUMB = 40;
    /** Lado da miniatura renderizada; é reduzido ao tamanho do cartão. */
    private static final int RENDER = 64;
    private static final int SCROLL_STEP = 12;
    private static final int STAGE_PERCENT = 46;
    private static final int[] SWATCHES = {0xFFECEEF4, 0xFF23252E, 0xFF8B7BFF, 0xFF4F8BFF, 0xFF4CD3F0, 0xFFF272B6,
            0xFFE5484D, 0xFFF29A4B, 0xFFF5C84C, 0xFF9B6B4A};

    private final Platform platform;
    private final YinCosmetics cosmetics;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Integer, Thumb> thumbs = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private Slot slot = Slot.CAPE;
    private float yaw = 20;
    private boolean dragging;
    private float factor = 1;
    private int lastX;
    private int scroll;
    private int maxScroll;
    private int clipTop;
    private int clipBottom;
    private int stageX;
    private int stageY;
    private int stageWidth;
    private int stageHeight;
    private int catalogX;
    private int catalogY;
    private int catalogWidth;
    private int catalogHeight;
    private boolean autoSpin = true;
    private boolean headFocus;
    private float zoom = 1;
    private Picture preview;
    /** Os pixels da skin do jogador (64 x 64, ARGB), ou {@code null} enquanto não dá para ler. */
    private int[] skin;
    private long skinAt;
    private float previewYaw = Float.NaN;
    private float previewScale = Float.NaN;
    private float previewCy = Float.NaN;
    private long previewAt;
    private long spinAt;
    private int previewWidth;
    private int previewHeight;

    public CosmeticsView(Platform platform, YinCosmetics cosmetics) {
        this.platform = platform;
        this.cosmetics = cosmetics;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        factor = Scale.factor(platform);
        // Fora de um mundo não há jogo por baixo: usa o fundo da tela inicial, em vez de um preto sólido.
        if (!platform.inWorld()) {
            MenuBackground.draw(platform, canvas, width, height, mouseX, mouseY);
        }
        canvas.push(0, 0, factor);
        draw(canvas, Math.round(width / factor), Math.round(height / factor), Math.round(mouseX / factor),
                Math.round(mouseY / factor));
        canvas.pop();
    }

    private void draw(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(Math.max(440, width * 62 / 100), Math.min(620, width - 16));
        int panelHeight = Math.min(Math.max(280, height * 70 / 100), Math.min(380, height - 16));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);

        canvas.text("Cosméticos", left + PAD + 2, top + 7, Theme.ACCENT, true);
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
        int right = left + panelWidth - PAD;
        int clear = canvas.textWidth("Tirar tudo") + 10;
        right -= clear;
        button(canvas, right, top + 4, clear, ROW, "Tirar tudo", false, mouseX, mouseY, cosmetics::clear);
        int use = canvas.textWidth("Usar") + 10;
        right -= use + GAP;
        button(canvas, right, top + 4, use, ROW, "Usar", cosmetics.isEnabled(), mouseX, mouseY,
                () -> cosmetics.setEnabled(!cosmetics.isEnabled()));

        int bodyTop = top + HEADER;
        int bodyHeight = panelHeight - HEADER - PAD;
        int inner = panelWidth - 2 * PAD;
        stageX = left + PAD;
        stageY = bodyTop;
        stageWidth = inner * STAGE_PERCENT / 100;
        stageHeight = bodyHeight - ROW - GAP;
        drawStage(canvas);

        int buttons = (stageWidth - 4 * GAP) / 5;
        int by = stageY + stageHeight + GAP;
        button(canvas, stageX, by, buttons, ROW, "Corpo", !headFocus, mouseX, mouseY, () -> headFocus = false);
        button(canvas, stageX + (buttons + GAP), by, buttons, ROW, "Cabeça", headFocus, mouseX, mouseY,
                () -> headFocus = true);
        button(canvas, stageX + 2 * (buttons + GAP), by, buttons, ROW, "Frente", !autoSpin && yaw == 0, mouseX,
                mouseY, () -> face(0));
        button(canvas, stageX + 3 * (buttons + GAP), by, buttons, ROW, "Costas", !autoSpin && yaw == 180, mouseX,
                mouseY, () -> face(180));
        button(canvas, stageX + 4 * (buttons + GAP), by, stageWidth - 4 * (buttons + GAP), ROW,
                autoSpin ? "Girar" : "Parado", autoSpin, mouseX, mouseY, () -> autoSpin = !autoSpin);

        catalogX = stageX + stageWidth + 8;
        catalogY = bodyTop;
        catalogWidth = left + panelWidth - PAD - 4 - catalogX;
        catalogHeight = bodyHeight;
        drawCatalog(canvas, mouseX, mouseY);
    }

    private void face(float angle) {
        autoSpin = false;
        yaw = angle;
    }

    private void drawStage(Canvas canvas) {
        Shapes.rounded(canvas, stageX, stageY, stageWidth, stageHeight, Theme.RADIUS + 2, Theme.SURFACE);
        drawPreview(canvas, stageX, stageY + 4, stageWidth, stageHeight - 16);
        String hint = MenuView.fit(canvas, "Arraste para girar · roda para aproximar", stageWidth - 8);
        canvas.text(hint, stageX + (stageWidth - canvas.textWidth(hint)) / 2, stageY + stageHeight - 11,
                Theme.TEXT_MUTED, false);
    }

    private void drawCatalog(Canvas canvas, int mouseX, int mouseY) {
        // Só o que cabe na área aparece; o resto rola com a roda do mouse.
        canvas.clip(catalogX, catalogY, catalogWidth, catalogHeight);
        clipTop = catalogY;
        clipBottom = catalogY + catalogHeight;
        int y = catalogY - scroll;
        int x = catalogX;
        int width = catalogWidth;

        canvas.text("Conjuntos prontos", x + 1, y, Theme.TEXT_MUTED, false);
        y += LINE + GAP;
        int column = 0;
        int line = 0;
        for (Outfit set : Outfit.values()) {
            int button = canvas.textWidth(set.title()) + 16;
            if (column > 0 && column + button > width) {
                column = 0;
                line += ROW + GAP;
            }
            int bx = x + column;
            int by = y + line;
            button(canvas, bx, by, button, ROW, "", false, mouseX, mouseY, () -> cosmetics.wear(set));
            // Todo conjunto tem aura, e a cor dela é a mais viva.
            Shapes.circle(canvas, bx + 7, by + ROW / 2.0F, 2.5F, set.color(Slot.AURA));
            canvas.text(set.title(), bx + 13, by + 3, Theme.TEXT, false);
            column += button + GAP;
        }
        int shuffle = canvas.textWidth("Sortear") + 10;
        if (column > 0 && column + shuffle > width) {
            column = 0;
            line += ROW + GAP;
        }
        button(canvas, x + column, y + line, shuffle, ROW, "Sortear", false, mouseX, mouseY, cosmetics::roll);
        y += line + ROW + GAP * 2;

        column = 0;
        line = 0;
        for (Slot each : Slot.values()) {
            int button = canvas.textWidth(each.title()) + 10;
            if (column > 0 && column + button > width) {
                column = 0;
                line += ROW + GAP;
            }
            int bx = x + column;
            int by = y + line;
            button(canvas, bx, by, button, ROW, each.title(), slot == each, mouseX, mouseY, () -> {
                slot = each;
                scroll = 0;
            });
            // Um ponto marca os lugares em uso.
            if (cosmetics.chosen(each) != 0 && slot != each) {
                Shapes.circle(canvas, bx + button - 3, by + 3, 1.5F, Theme.ACCENT);
            }
            column += button + GAP;
        }
        y += line + ROW + GAP * 2;

        if (cosmetics.chosen(slot) != 0 || slot == Slot.CAPE) {
            drawSwatches(canvas, x, y, width, mouseX, mouseY);
            y += 12 + GAP * 2;
        }
        ModeSetting style = cosmetics.style(slot);
        if (style != null) {
            button(canvas, x, y, width, ROW, "Estilo: " + style.get(), false, mouseX, mouseY, style::cycle);
            y += ROW + GAP;
        }
        if (slot == Slot.CAPE) {
            ModeSetting account = cosmetics.accountCape();
            button(canvas, x, y, width, ROW, "Capa da Mojang: " + account.get(), false, mouseX, mouseY,
                    account::cycle);
            y += ROW + GAP;
        }
        ColorSetting paint = cosmetics.paint(slot);
        int half = (width - GAP) / 2;
        ModeSetting effect = cosmetics.effect(slot);
        button(canvas, x, y, half, ROW, "Cor: " + effect.get(), false, mouseX, mouseY, effect::cycle);
        button(canvas, x + half + GAP, y, width - half - GAP, ROW, "Arco-íris", paint.isRainbow(), mouseX, mouseY,
                () -> paint.setRainbow(!paint.isRainbow()));
        y += ROW + GAP;
        NumberSetting adjust = cosmetics.adjust(slot);
        int step = 22;
        button(canvas, x, y, step, ROW, "-", false, mouseX, mouseY, () -> nudge(adjust, -1));
        button(canvas, x + width - step, y, step, ROW, "+", false, mouseX, mouseY, () -> nudge(adjust, 1));
        String label = adjust.getName().replace(" (%)", "");
        int middle = width - 2 * step - 2 * GAP;
        String shown = MenuView.fit(canvas, label + " " + format(adjust.get()), middle);
        canvas.text(shown, x + step + GAP + (middle - canvas.textWidth(shown)) / 2, y + 3, Theme.TEXT_MUTED, false);
        y += ROW + GAP * 2;

        y = drawCards(canvas, x, y, width, mouseX, mouseY);
        canvas.unclip();

        int used = y - (catalogY - scroll);
        maxScroll = Math.max(0, used - catalogHeight);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        if (maxScroll > 0) {
            int bar = Math.max(12, catalogHeight * catalogHeight / used);
            int barY = catalogY + (catalogHeight - bar) * scroll / maxScroll;
            Shapes.rounded(canvas, catalogX + catalogWidth + 2, barY, 2, bar, 1, Theme.CONTROL_HOVER);
        }
    }

    private void drawSwatches(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        ColorSetting paint = cosmetics.paint(slot);
        int step = Math.min(17, width / SWATCHES.length);
        float radius = Math.min(6, step / 2.0F - 1);
        for (int i = 0; i < SWATCHES.length; i++) {
            int value = SWATCHES[i];
            int sx = x + i * step;
            float centerX = sx + step / 2.0F;
            boolean on = !paint.isRainbow() && (paint.get() & 0x00FFFFFF) == (value & 0x00FFFFFF);
            if (on) {
                Shapes.ring(canvas, centerX, y + 6, radius + 1.5F, 0.8F, Theme.TEXT);
            }
            Shapes.circle(canvas, centerX, y + 6, radius, value);
            hits.add(new Hit(sx, y, step, 12, clipTop, clipBottom, () -> {
                paint.setRainbow(false);
                paint.set(value);
            }));
        }
    }

    private static void nudge(NumberSetting setting, int direction) {
        double value = setting.get() + direction * setting.getStep();
        setting.set(Math.max(setting.getMin(), Math.min(setting.getMax(), value)));
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(value);
    }

    /** A grade de itens; devolve a coordenada de baixo do que foi desenhado. */
    private int drawCards(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        int columns = Math.max(1, (width + GAP) / (MIN_CARD + GAP));
        int card = (width - (columns - 1) * GAP) / columns;
        int count = slot.count();
        for (int first = 0; first < count; first += columns) {
            int last = Math.min(count, first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, wrap(canvas, slot.option(i), card - 4).size());
            }
            int height = THUMB + lines * LINE + 6;
            for (int i = first; i < last; i++) {
                drawCard(canvas, i, x + (i - first) * (card + GAP), y, card, height, mouseX, mouseY);
            }
            y += height + GAP;
        }
        return y;
    }

    private void drawCard(Canvas canvas, int index, int x, int y, int width, int height, int mouseX, int mouseY) {
        boolean chosen = cosmetics.chosen(slot) == index;
        Hit hit = new Hit(x, y, width, height, clipTop, clipBottom, () -> cosmetics.choose(slot, index));
        hits.add(hit);
        int base = hit.contains(mouseX, mouseY) ? Theme.SURFACE_HOVER : Theme.SURFACE;
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS + 1,
                chosen ? Shapes.mix(base, Theme.ACCENT, 0.25F) : base);
        if (chosen) {
            canvas.fill(x + 2, y, width - 4, 1, Theme.ACCENT);
            canvas.fill(x + 2, y + height - 1, width - 4, 1, Theme.ACCENT);
        }
        int side = THUMB - 2;
        int centerX = x + width / 2;
        if (index == 0) {
            float centerY = y + 3 + THUMB / 2.0F;
            Shapes.ring(canvas, centerX, centerY, 8, 1, Theme.TEXT_MUTED);
            Shapes.line(canvas, centerX - 5, centerY + 5, centerX + 5, centerY - 5, Theme.TEXT_MUTED);
        } else {
            Picture picture = thumbnail(slot, index);
            if (picture != null) {
                canvas.picture(picture, centerX - side / 2, y + 2, side, side);
            }
        }
        int textY = y + THUMB + 4;
        for (String line : wrap(canvas, slot.option(index), width - 4)) {
            canvas.text(line, x + (width - canvas.textWidth(line)) / 2, textY, chosen ? Theme.TEXT : Theme.TEXT_MUTED,
                    false);
            textY += LINE;
        }
    }

    /** Quebra o nome do item em até duas linhas; o que sobrar vai para a segunda, com reticências. */
    private static List<String> wrap(Canvas canvas, String text, int width) {
        List<String> lines = new ArrayList<>();
        String current = "";
        for (String word : text.split(" ")) {
            String next = current.isEmpty() ? word : current + " " + word;
            if (canvas.textWidth(next) <= width || current.isEmpty()) {
                current = next;
            } else {
                lines.add(current);
                current = word;
            }
        }
        if (!current.isEmpty()) {
            lines.add(current);
        }
        while (lines.size() > 2) {
            lines.set(1, lines.get(1) + " " + lines.remove(2));
        }
        for (int i = 0; i < lines.size(); i++) {
            lines.set(i, MenuView.fit(canvas, lines.get(i), width));
        }
        return lines;
    }

    /** A miniatura de um item com o personagem; gerada uma vez e refeita só quando a cor muda. */
    private Picture thumbnail(Slot slot, int index) {
        ColorSetting paint = cosmetics.paint(slot);
        int color = paint.isRainbow() ? 0xFFFFFFFF : paint.get();
        ModeSetting style = cosmetics.style(slot);
        // Cada estilo guarda a própria miniatura.
        int key = slot.ordinal() * 64 + index + (style != null && Loadout.PIXEL.equals(style.get()) ? 1024 : 0);
        Thumb thumb = thumbs.get(key);
        if (thumb != null && thumb.color == color) {
            return thumb.picture;
        }
        if (thumb != null && thumb.picture != null) {
            thumb.picture.release();
        }
        Picture picture = null;
        try {
            float[] frame = frame(slot, index);
            List<float[]> quads = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            addFigure(quads, colors);
            collect(cosmetics.thumbnail(slot, index, color), quads, colors);
            float unit = Math.min(RENDER / (frame[2] / 16.0F), RENDER / (frame[3] / 16.0F)) * 0.92F;
            byte[] png = SoftFigure.render(quads, colors, frame[0] % 360, RENDER, RENDER, unit,
                    RENDER / 2.0F, RENDER / 2.0F - frame[1] / 16.0F * unit);
            picture = platform.picture(png);
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível desenhar a miniatura: " + e.getMessage());
        }
        thumbs.put(key, new Thumb(color, picture));
        return picture;
    }

    /** Giro (na convenção do 1.8.9), centro vertical e tamanho do recorte, em pixels do modelo (16 por bloco). */
    private static float[] frame(Slot slot, int index) {
        switch (slot) {
            case CAPE:
                return new float[]{0, 8, 12, 18};
            case WINGS:
                return new float[]{0, 0, 40, 30};
            case HEAD:
                return new float[]{155, -9, 16, 17};
            case FACE:
                return new float[]{165, -4, 12, 11};
            case BODY:
                return new float[]{index == 4 || index == 5 ? 160 : index == 6 ? 65 : 15, 6, 17, 17};
            default:
                return new float[]{0, 7, 30, 36};
        }
    }

    private void drawPreview(Canvas canvas, int x, int y, int width, int height) {
        long tick = System.currentTimeMillis();
        // O giro segue o tempo, não os quadros: a mesma velocidade a 60 ou a 300 FPS.
        if (!dragging && autoSpin && spinAt > 0) {
            yaw = (yaw + (tick - spinAt) * 0.036F) % 360;
        }
        spinAt = tick;
        float age = (System.currentTimeMillis() - opened) / 50.0F;
        List<float[]> quads = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        addFigure(quads, colors);
        Recorder worn = cosmetics.preview(age);
        if (worn != null) {
            collect(worn, quads, colors);
        }
        float base = Math.min(width / 3.0F, height / 2.25F);
        float scale = base * zoom * (headFocus ? 2.0F : 1.0F);
        float cx = width / 2.0F;
        // O centro da figura fica no meio do palco; a cabeça, quando focada, fica no meio.
        float cy = headFocus ? height * 0.5F + 0.25F * scale : height * 0.5F - 0.45F * scale;
        // Refaz a imagem só quando gira, quando a animação avança ou a cada 50 ms, para não pesar no quadro.
        long now = System.currentTimeMillis();
        // A imagem é feita no processador e enviada ao jogo: no máximo 25 vezes por segundo, ou ao mudar o palco.
        boolean resized = width != previewWidth || height != previewHeight || scale != previewScale
                || cy != previewCy;
        if (preview == null || resized || now - previewAt >= 40) {
            try {
                byte[] png = SoftFigure.render(quads, colors, yaw, width, height, scale, cx, cy);
                Picture fresh = platform.picture(png);
                if (preview != null) {
                    preview.release();
                }
                preview = fresh;
                previewYaw = yaw;
                previewScale = scale;
                previewCy = cy;
                previewAt = now;
                previewWidth = width;
                previewHeight = height;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar a prévia: " + e.getMessage());
            }
        }
        if (preview != null) {
            canvas.picture(preview, x, y, width, height);
        }
    }

    private static void collect(Recorder recorder, List<float[]> quads, List<Integer> colors) {
        float[] all = recorder.positions();
        for (int i = 0; i < recorder.quads(); i++) {
            float[] quad = new float[12];
            System.arraycopy(all, i * 12, quad, 0, 12);
            quads.add(quad);
            colors.add(recorder.color(i));
        }
    }

    /** O personagem: com a skin do jogador quando ela pode ser lida, senão com as caixas coloridas. */
    private void addFigure(List<float[]> quads, List<Integer> colors) {
        int[] pixels = skin();
        if (pixels == null) {
            collect(figure(), quads, colors);
            return;
        }
        skinFigure(quads, colors, pixels);
    }

    /** A skin lida uma vez; sem ela (menu, sem jogador), tenta de novo depois de um tempo. */
    private int[] skin() {
        long now = System.currentTimeMillis();
        // No menu a skin da conta chega depois da padrão: nos primeiros segundos, lê de novo.
        if ((skin == null || now - opened < 12000) && now - skinAt >= 2000) {
            skinAt = now;
            int[] fresh = loadSkin();
            if (fresh != null) {
                skin = fresh;
            }
        }
        return skin;
    }

    private int[] loadSkin() {
        try {
            byte[] png = platform.localSkin();
            if (png == null) {
                return null;
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null || image.getWidth() != 64 || image.getHeight() != 64) {
                return null;
            }
            int[] pixels = new int[64 * 64];
            image.getRGB(0, 0, 64, 64, pixels, 0, 64);
            return pixels;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Cada peça da skin vira um quadrado por pixel, com a cor do pixel: a textura fica igual à do jogo. */
    private static void skinFigure(List<float[]> quads, List<Integer> colors, int[] skin) {
        float e = 0.5F / 16;
        // Cabeça, corpo, braços e pernas nas mesmas posições da figura; as camadas externas vêm por cima.
        skinPart(quads, colors, skin, -0.25F, -0.5F, -0.25F, 0.25F, 0, 0.25F, 0, 0, false);
        skinPart(quads, colors, skin, -0.25F, -0.5F, -0.25F, 0.25F, 0, 0.25F, 32, 0, true, e);
        skinPart(quads, colors, skin, -0.25F, 0, -0.125F, 0.25F, 0.75F, 0.125F, 16, 16, false);
        skinPart(quads, colors, skin, -0.25F, 0, -0.125F, 0.25F, 0.75F, 0.125F, 16, 32, true, e);
        skinPart(quads, colors, skin, -0.5F, 0, -0.125F, -0.25F, 0.75F, 0.125F, 40, 16, false);
        skinPart(quads, colors, skin, -0.5F, 0, -0.125F, -0.25F, 0.75F, 0.125F, 40, 32, true, e);
        skinPart(quads, colors, skin, 0.25F, 0, -0.125F, 0.5F, 0.75F, 0.125F, 32, 48, false);
        skinPart(quads, colors, skin, 0.25F, 0, -0.125F, 0.5F, 0.75F, 0.125F, 48, 48, true, e);
        skinPart(quads, colors, skin, -0.25F, 0.75F, -0.125F, 0, 1.5F, 0.125F, 0, 16, false);
        skinPart(quads, colors, skin, -0.25F, 0.75F, -0.125F, 0, 1.5F, 0.125F, 0, 32, true, e);
        skinPart(quads, colors, skin, 0, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F, 16, 48, false);
        skinPart(quads, colors, skin, 0, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F, 0, 48, true, e);
    }

    private static void skinPart(List<float[]> quads, List<Integer> colors, int[] skin, float x0, float y0, float z0,
                                 float x1, float y1, float z1, int u, int v, boolean outer) {
        skinPart(quads, colors, skin, x0, y0, z0, x1, y1, z1, u, v, outer, 0);
    }

    /** Uma caixa da skin no padrão do jogo: frente, costas, lados, topo e base, pixel por pixel. */
    private static void skinPart(List<float[]> quads, List<Integer> colors, int[] skin, float x0, float y0, float z0,
                                 float x1, float y1, float z1, int u, int v, boolean outer, float grow) {
        x0 -= grow;
        y0 -= grow;
        z0 -= grow;
        x1 += grow;
        y1 += grow;
        z1 += grow;
        int w = Math.round((x1 - x0 - 2 * grow) * 16);
        int h = Math.round((y1 - y0 - 2 * grow) * 16);
        int d = Math.round((z1 - z0 - 2 * grow) * 16);
        float fw = x1 - x0;
        float fh = y1 - y0;
        float fd = z1 - z0;
        // Frente (-z), costas (+z), lado de -x, lado de +x, topo e base, como o jogo lê cada região.
        texels(quads, colors, skin, u + d, v + d, w, h, x0, y0, z0, fw, 0, 0, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u + 2 * d + w, v + d, w, h, x1, y0, z1, -fw, 0, 0, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u, v + d, d, h, x0, y0, z0, 0, 0, fd, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u + d + w, v + d, d, h, x1, y0, z1, 0, 0, -fd, 0, fh, 0, false, false, outer);
    }

    /**
     * Os pixels de uma região da skin, cada um como um quadrado da face. (ox, oy, oz) é a origem da face e
     * (ux, uy, uz) e (vx, vy, vz) são os lados inteiros dela, em blocos.
     */
    private static void texels(List<float[]> quads, List<Integer> colors, int[] skin, int px, int py, int pw, int ph,
                               float ox, float oy, float oz, float ux, float uy, float uz, float vx, float vy,
                               float vz, boolean flipU, boolean flipV, boolean outer) {
        if (pw <= 0 || ph <= 0) {
            return;
        }
        for (int j = 0; j < ph; j++) {
            for (int i = 0; i < pw; i++) {
                int argb = skin[(py + j) * 64 + px + i];
                if (argb >>> 24 == 0) {
                    continue;
                }
                float s0 = i / (float) pw;
                float s1 = (i + 1) / (float) pw;
                float t0 = j / (float) ph;
                float t1 = (j + 1) / (float) ph;
                float[] q = new float[12];
                corner(q, 0, ox, oy, oz, ux, uy, uz, vx, vy, vz, s0, t0);
                corner(q, 1, ox, oy, oz, ux, uy, uz, vx, vy, vz, s1, t0);
                corner(q, 2, ox, oy, oz, ux, uy, uz, vx, vy, vz, s1, t1);
                corner(q, 3, ox, oy, oz, ux, uy, uz, vx, vy, vz, s0, t1);
                quads.add(q);
                colors.add(argb);
            }
        }
    }

    private static void corner(float[] q, int index, float ox, float oy, float oz, float ux, float uy, float uz,
                               float vx, float vy, float vz, float s, float t) {
        q[index * 3] = ox + ux * s + vx * t;
        q[index * 3 + 1] = oy + uy * s + vy * t;
        q[index * 3 + 2] = oz + uz * s + vz * t;
    }

    /** O personagem sem skin: caixas de cabeça, corpo, braços e pernas, no mesmo espaço dos cosméticos. */
    private static Recorder figure() {
        Recorder r = new Recorder();
        int skin = 0xFFC99A78;
        box(r, -0.25, -0.5, -0.25, 0.25, 0, 0.25, skin);
        box(r, -0.25, 0, -0.125, 0.25, 0.75, 0.125, 0xFF3F8FC4);
        box(r, 0.25, 0, -0.125, 0.5, 0.75, 0.125, skin);
        box(r, -0.5, 0, -0.125, -0.25, 0.75, 0.125, skin);
        box(r, 0, 0.75, -0.125, 0.25, 1.5, 0.125, 0xFF3A3F8C);
        box(r, -0.25, 0.75, -0.125, 0, 1.5, 0.125, 0xFF3A3F8C);
        // Olhos na frente do rosto, para dar para ver para onde ele olha.
        r.quad(0xFF23252E, -0.17, -0.3, -0.252, -0.07, -0.3, -0.252, -0.07, -0.2, -0.252, -0.17, -0.2, -0.252);
        r.quad(0xFF23252E, 0.07, -0.3, -0.252, 0.17, -0.3, -0.252, 0.17, -0.2, -0.252, 0.07, -0.2, -0.252);
        return r;
    }

    private static void box(Recorder r, double x0, double y0, double z0, double x1, double y1, double z1, int argb) {
        r.quad(argb, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        r.quad(argb, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        r.quad(argb, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        r.quad(argb, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        r.quad(argb, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        r.quad(argb, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    private void button(Canvas canvas, int x, int y, int width, int height, String label, boolean active, int mouseX,
                        int mouseY, Runnable action) {
        Hit hit = new Hit(x, y, width, height, clipTop, clipBottom, action);
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS,
                active ? Theme.ACCENT : hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        if (!label.isEmpty()) {
            String shown = MenuView.fit(canvas, label, width - 4);
            canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + (height - 8) / 2,
                    active ? Theme.ON_ACCENT : Theme.TEXT, false);
        }
        hits.add(hit);
    }

    private static final class Thumb {
        private final int color;
        private final Picture picture;

        private Thumb(int color, Picture picture) {
            this.color = color;
            this.picture = picture;
        }
    }

    private static final class Hit {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final int top;
        private final int bottom;
        private final Runnable action;

        private Hit(int x, int y, int width, int height, int top, int bottom, Runnable action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.top = top;
            this.bottom = bottom;
            this.action = action;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height
                    && mouseY >= top && mouseY < bottom;
        }
    }

    @Override
    public void click(int rawX, int rawY, int button) {
        int mouseX = Math.round(rawX / factor);
        int mouseY = Math.round(rawY / factor);
        for (Hit hit : hits) {
            if (button == 0 && hit.contains(mouseX, mouseY)) {
                hit.action.run();
                return;
            }
        }
        dragging = true;
        lastX = mouseX;
    }

    @Override
    public void drag(int rawX, int rawY) {
        int mouseX = Math.round(rawX / factor);
        if (dragging) {
            yaw = (yaw - (mouseX - lastX) * 1.5F + 360) % 360;
            lastX = mouseX;
        }
    }

    @Override
    public void release() {
        dragging = false;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        int x = Math.round(mouseX / factor);
        int y = Math.round(mouseY / factor);
        if (x >= stageX && x < stageX + stageWidth && y >= stageY && y < stageY + stageHeight) {
            zoom = Math.max(0.6F, Math.min(2.5F, zoom * (direction > 0 ? 1.1F : 1 / 1.1F)));
        } else {
            scroll = Math.max(0, Math.min(maxScroll, scroll - direction * SCROLL_STEP));
        }
    }
}
