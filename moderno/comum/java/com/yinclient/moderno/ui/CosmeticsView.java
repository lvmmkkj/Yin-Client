package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.module.impl.visual.cosmetics.YinCosmetics;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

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
    private static final int SCROLL_STEP = 24;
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
    /** Filtro da lista: 0 tudo, 1 só os normais, 2 só os Pixel. */
    private int filter;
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
    private boolean skinThin;
    private byte[] chosenSkin;
    private boolean draggingBar;
    private int skinVersion;
    private long skinAt;
    private boolean skinRechecked;
    private long spinAt;
    /** A prévia é feita fora da thread do jogo; o quadro pronto espera aqui. */
    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor(
            task -> {
                Thread thread = new Thread(task, "Yin Client - cosméticos");
                thread.setDaemon(true);
                return thread;
            });
    private final java.util.concurrent.atomic.AtomicBoolean busy = new java.util.concurrent.atomic.AtomicBoolean();
    private volatile byte[] readyFrame;

    /** Volta ao menu de mods. */
    private final Runnable back;

    public CosmeticsView(Platform platform, YinCosmetics cosmetics, Runnable back) {
        this.back = back;
        this.platform = platform;
        this.cosmetics = cosmetics;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        Hooks.menuDrawn();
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
        // Mesmo tamanho da 1.8.9: quase a janela toda, até um limite.
        int panelWidth = Math.min(640, width - 16);
        int panelHeight = Math.min(390, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);

        int back = canvas.textWidth("< Voltar") + 10;
        canvas.text("Cosméticos", left + PAD + back + GAP + 2, top + 7, Theme.TEXT, false);
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
        button(canvas, left + PAD, top + 4, back, ROW, "< Voltar", false, mouseX, mouseY, this.back);
        int right = left + panelWidth - PAD - Theme.SWITCH_WIDTH;
        MenuView.pill(canvas, right, top + 5, cosmetics.isEnabled() ? 1 : 0);
        hits.add(new Hit(right, top + 4, Theme.SWITCH_WIDTH, ROW, clipTop, clipBottom,
                () -> cosmetics.setEnabled(!cosmetics.isEnabled())));
        right -= canvas.textWidth("Usar") + 2 * GAP;
        canvas.text("Usar", right, top + 7, Theme.TEXT_MUTED, false);
        int clear = canvas.textWidth("Tirar tudo") + 10;
        right -= clear + 2 * GAP;
        button(canvas, right, top + 4, clear, ROW, "Tirar tudo", false, mouseX, mouseY, cosmetics::clear);

        int bodyTop = top + HEADER;
        int bodyHeight = panelHeight - HEADER - PAD;
        int inner = panelWidth - 2 * PAD;
        stageX = left + PAD;
        stageY = bodyTop;
        stageWidth = inner * STAGE_PERCENT / 100;
        stageHeight = bodyHeight - (ROW + GAP);
        drawStage(canvas);

        String[] names = {"Corpo", "Cabeça", "Frente", "Costas", autoSpin ? "Girar" : "Parado"};
        boolean[] on = {!headFocus, headFocus, !autoSpin && yaw == 0, !autoSpin && yaw == 180, autoSpin};
        Runnable[] actions = {() -> headFocus = false, () -> headFocus = true, () -> face(0), () -> face(180),
                () -> autoSpin = !autoSpin};
        int by = stageY + stageHeight + GAP;
        int each = (stageWidth - 4 * GAP) / 5;
        for (int i = 0; i < names.length; i++) {
            int size = i == names.length - 1 ? stageWidth - 4 * (each + GAP) : each;
            button(canvas, stageX + i * (each + GAP), by, size, ROW, names[i], on[i], mouseX, mouseY, actions[i]);
        }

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
        drawPreview(canvas, stageX, stageY + 14, stageWidth, stageHeight - 18);
        canvas.text(MenuView.fit(canvas, "Arraste para girar, roda para aproximar", stageWidth - 12), stageX + 6,
                stageY + 5, Theme.TEXT_MUTED, false);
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
        if (slot == Slot.CAPE) {
            y = drawImage(canvas, x, y, width, mouseX, mouseY);
        }
        ColorSetting paint = cosmetics.paint(slot);
        int half = (width - GAP) / 2;
        ModeSetting effect = cosmetics.effect(slot);
        button(canvas, x, y, half, ROW, "Cor: " + effect.get(), false, mouseX, mouseY, effect::cycle);
        button(canvas, x + half + GAP, y, width - half - GAP, ROW, "Arco-íris", paint.isRainbow(), mouseX, mouseY,
                () -> paint.setRainbow(!paint.isRainbow()));
        y += ROW + GAP;
        y = drawAdjust(canvas, cosmetics.adjust(slot), x, y, width, mouseX, mouseY);
        if (slot == Slot.HEAD) {
            y = drawAdjust(canvas, cosmetics.headLift(), x, y - GAP, width, mouseX, mouseY);
        }

        if (slot != Slot.CAPE) {
            String[] filters = {"Todos", "Normais", "Pixel"};
            int part = (width - 2 * GAP) / 3;
            for (int i = 0; i < filters.length; i++) {
                int chosen = i;
                button(canvas, x + i * (part + GAP), y, part, ROW, filters[i], filter == i, mouseX, mouseY,
                        () -> filter = chosen);
            }
            y += ROW + GAP * 2;
        }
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
    /** Imagem própria na capa, liberada depois do aceite das regras. */
    private int drawImage(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        com.yinclient.module.impl.visual.cosmetics.CosmeticAccess access = cosmetics.access();
        if (access.isSuspended()) {
            return y;
        }
        if (!access.acceptedRules()) {
            StringBuilder line = new StringBuilder();
            for (String word : com.yinclient.module.impl.visual.cosmetics.CosmeticAccess.RULES.split(" ")) {
                if (line.length() > 0 && canvas.textWidth(line + " " + word) > width) {
                    canvas.text(line.toString(), x, y, Theme.TEXT_MUTED, false);
                    y += 10;
                    line.setLength(0);
                }
                line.append(line.length() > 0 ? " " : "").append(word);
            }
            canvas.text(line.toString(), x, y, Theme.TEXT_MUTED, false);
            y += 12;
            button(canvas, x, y, width, ROW, "Li e aceito as regras", false, mouseX, mouseY, access::acceptRules);
            return y + ROW + GAP;
        }
        String name = cosmetics.capeImage();
        button(canvas, x, y, width, ROW, "Imagem: " + (name.isEmpty() ? "nenhuma" : name), !name.isEmpty(), mouseX,
                mouseY, cosmetics::nextImage);
        return y + ROW + GAP;
    }

    private int drawCards(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        int columns = Math.max(1, (width + GAP) / (MIN_CARD + GAP));
        int card = (width - (columns - 1) * GAP) / columns;
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < slot.count(); i++) {
            if (i == 0 || slot == Slot.CAPE || filter == 0 || slot.pixel(i) == (filter == 2)) {
                shown.add(i);
            }
        }
        int count = shown.size();
        for (int first = 0; first < count; first += columns) {
            int last = Math.min(count, first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, wrap(canvas, slot.option(shown.get(i)), card - 4).size());
            }
            int height = THUMB + lines * LINE + 6;
            for (int i = first; i < last; i++) {
                drawCard(canvas, shown.get(i), x + (i - first) * (card + GAP), y, card, height, mouseX, mouseY);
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
        int side = THUMB - 2;
        int centerX = x + width / 2;
        if (index == 0) {
            float centerY = y + 3 + THUMB / 2.0F;
            Shapes.ring(canvas, centerX, centerY, 8, 1, Theme.TEXT_MUTED);
            Shapes.line(canvas, centerX - 5, centerY + 5, centerX + 5, centerY - 5, Theme.TEXT_MUTED);
        } else {
            Picture picture = thumbnail(slot, index, side);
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

    /** Um ajuste numérico com botões de menos e mais; devolve o y seguinte. */
    private int drawAdjust(Canvas canvas, NumberSetting adjust, int x, int y, int width, int mouseX, int mouseY) {
        int step = 22;
        button(canvas, x, y, step, ROW, "-", false, mouseX, mouseY, () -> nudge(adjust, -1));
        button(canvas, x + width - step, y, step, ROW, "+", false, mouseX, mouseY, () -> nudge(adjust, 1));
        String label = adjust.getName().replace(" (%)", "");
        int middle = width - 2 * step - 2 * GAP;
        String shown = MenuView.fit(canvas, label + " " + format(adjust.get()), middle);
        canvas.text(shown, x + step + GAP + (middle - canvas.textWidth(shown)) / 2, y + 3, Theme.TEXT_MUTED, false);
        return y + ROW + GAP * 2;
    }

    /** A miniatura de um item, no mesmo enquadramento do launcher; refeita só quando a cor ou a escala muda. */
    private Picture thumbnail(Slot slot, int index, int side) {
        ColorSetting paint = cosmetics.paint(slot);
        int color = paint.isRainbow() ? 0xFFFFFFFF : paint.get();
        int pixels = Math.max(16, Math.round(side * pixelsPerUnit()));
        int key = slot.ordinal() * 64 + index;
        Thumb thumb = thumbs.get(key);
        if (thumb != null && thumb.color == color && thumb.pixels == pixels && thumb.skin == skinVersion) {
            return thumb.picture;
        }
        if (thumb != null && thumb.picture != null) {
            thumb.picture.release();
        }
        Picture picture = null;
        try {
            float[] camera = camera(slot, index);
            List<float[]> quads = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            // Como no launcher: chapéus e rosto aparecem numa cabeça; o resto, só o item.
            if (slot == Slot.HEAD || slot == Slot.FACE) {
                addFigure(quads, colors, true);
            }
            collect(cosmetics.thumbnail(slot, index, color), quads, colors);
            // O enquadramento sai do que foi desenhado, para nenhum item aparecer cortado.
            float[] box = bounds(quads, camera[0], camera[1]);
            float scale = Math.min(pixels * 0.9F / Math.max(box[1] - box[0], box[3] - box[2]), pixels);
            byte[] png = SoftFigure.render(quads, colors, camera[0], camera[1], pixels, pixels, scale,
                    pixels / 2.0F - (box[0] + box[1]) / 2 * scale, pixels / 2.0F - (box[2] + box[3]) / 2 * scale, 3);
            picture = platform.picture(png);
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível desenhar a miniatura: " + e.getMessage());
        }
        thumbs.put(key, new Thumb(color, pixels, skinVersion, picture));
        return picture;
    }

    /** Pixels da janela por unidade desta tela. */
    private float pixelsPerUnit() {
        return Math.max(1, factor * platform.guiScale());
    }

    /** O ângulo das miniaturas do launcher: giro (0 é de frente, como no {@link SoftFigure}) e inclinação, em graus. */
    private static float[] camera(Slot slot, int index) {
        switch (slot) {
            case HEAD:
                return new float[]{-28, 16};
            case FACE:
                return new float[]{-22, 6};
            case BODY: {
                int item = slot.drawn(index);
                float yaw = item == 4 || item == 5 ? 25 : item == 6 ? 115 : 165;
                return new float[]{-yaw, 10};
            }
            case AURA:
                return new float[]{-20, 10};
            default:
                return new float[]{-165, 10};
        }
    }

    /** Menor e maior x e y na tela, com o mesmo giro do {@link SoftFigure}. */
    private static float[] bounds(List<float[]> quads, float yaw, float pitch) {
        double turn = Math.toRadians(yaw);
        double tilt = Math.toRadians(pitch);
        float[] box = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (float[] quad : quads) {
            for (int v = 0; v < 12; v += 3) {
                double x = quad[v] * Math.cos(turn) + quad[v + 2] * Math.sin(turn);
                double depth = -quad[v] * Math.sin(turn) + quad[v + 2] * Math.cos(turn);
                double y = quad[v + 1] * Math.cos(tilt) - depth * Math.sin(tilt);
                box[0] = (float) Math.min(box[0], x);
                box[1] = (float) Math.max(box[1], x);
                box[2] = (float) Math.min(box[2], y);
                box[3] = (float) Math.max(box[3], y);
            }
        }
        return box;
    }

    private void drawPreview(Canvas canvas, int x, int y, int width, int height) {
        long tick = System.currentTimeMillis();
        // O giro segue o tempo, não os quadros: a mesma velocidade a 60 ou a 300 FPS.
        if (!dragging && autoSpin && spinAt > 0) {
            yaw = (yaw + (tick - spinAt) * 0.036F) % 360;
        }
        spinAt = tick;
        // Um quadro pronto no segundo plano vira imagem aqui, na thread do jogo.
        byte[] ready = readyFrame;
        if (ready != null) {
            readyFrame = null;
            try {
                Picture fresh = platform.picture(ready);
                if (preview != null) {
                    preview.release();
                }
                preview = fresh;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar a prévia: " + e.getMessage());
            }
        }
        // O próximo quadro é feito em outra thread, em pixels reais da janela: liso e sem pesar no jogo.
        if (!busy.get() && !worker.isShutdown()) {
            float density = pixelsPerUnit();
            int pw = Math.max(1, Math.round(width * density));
            int ph = Math.max(1, Math.round(height * density));
            float age = (tick - opened) / 50.0F;
            List<float[]> quads = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            addFigure(quads, colors, false);
            Recorder worn = cosmetics.preview(age);
            if (worn != null) {
                collect(worn, quads, colors);
            }
            float base = Math.min(pw / 3.0F, ph / 2.25F);
            float scale = base * zoom * (headFocus ? 2.0F : 1.0F);
            float cy = headFocus ? ph * 0.5F + 0.25F * scale : ph * 0.5F - 0.45F * scale;
            float turn = yaw;
            busy.set(true);
            try {
                worker.execute(() -> {
                    try {
                        readyFrame = SoftFigure.render(quads, colors, turn, 6, pw, ph, scale, pw / 2.0F, cy,
                                density >= 3 ? 1 : 2);
                    } catch (IOException | RuntimeException e) {
                        System.err.println("[Yin Client] Não foi possível desenhar a prévia: " + e.getMessage());

                    } finally {
                        busy.set(false);
                    }
                });
            } catch (java.util.concurrent.RejectedExecutionException e) {
                busy.set(false);
            }
        }
        if (preview != null) {
            canvas.picture(preview, x, y, width, height);
        }
    }

    @Override
    public void closed() {
        worker.shutdownNow();
        if (preview != null) {
            preview.release();
            preview = null;
        }
        for (Thumb thumb : thumbs.values()) {
            if (thumb.picture != null) {
                thumb.picture.release();
            }
        }
        thumbs.clear();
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
    private void addFigure(List<float[]> quads, List<Integer> colors, boolean headOnly) {
        int[] pixels = skin();
        if (pixels == null) {
            Recorder plain = figure();
            if (headOnly) {
                // As seis primeiras faces e os olhos são a cabeça.
                Recorder head = new Recorder();
                float[] all = plain.positions();
                for (int i = 0; i < plain.quads(); i++) {
                    if (i < 6 || i >= plain.quads() - 2) {
                        float[] q = new float[12];
                        System.arraycopy(all, i * 12, q, 0, 12);
                        quads.add(q);
                        colors.add(plain.color(i));
                    }
                }
                return;
            }
            collect(plain, quads, colors);
            return;
        }
        skinFigure(quads, colors, pixels, skinThin, headOnly);
    }

    /** A skin: a da conta (Mojang) quando houver, senão a que o jogo tem carregada; tenta de novo aos poucos. */
    private int[] skin() {
        int[] account = AccountSkin.pixels(platform);
        if (account != null) {
            if (skin != account) {
                skin = account;
                skinThin = AccountSkin.thin();
                skinVersion++;
            }
            return skin;
        }
        // A skin escolhida no client vale também aqui, dentro ou fora de um mundo.
        byte[] chosen = com.yinclient.moderno.core.Hooks.chosenSkin();
        if (chosen != chosenSkin) {
            chosenSkin = chosen;
            skin = AccountSkin.decode(chosen);
            skinThin = skin != null && AccountSkin.isThin(skin);
            skinAt = 0;
            skinVersion++;
        }
        if (chosen != null && skin != null) {
            return skin;
        }
        long now = System.currentTimeMillis();
        // Ler a skin do jogo pesa (copia a textura): tenta a cada 3 s enquanto não há, e uma vez mais depois de
        // 6 s, quando um servidor já pode ter trocado a skin padrão pela do jogador.
        boolean recheck = !skinRechecked && now - opened > 6000;
        if ((skin == null || recheck) && now - skinAt >= 3000) {
            skinAt = now;
            if (skin != null) {
                skinRechecked = true;
            }
            int[] fresh = AccountSkin.decode(platform.localSkin());
            if (fresh != null && !java.util.Arrays.equals(fresh, skin)) {
                skin = fresh;
                skinThin = AccountSkin.isThin(fresh);
                skinVersion++;
            }
        }
        return skin;
    }

    /** Cada peça da skin vira um quadrado por pixel, com a cor do pixel: a textura fica igual à do jogo. */
    static void skinFigure(List<float[]> quads, List<Integer> colors, int[] skin, boolean thin,
                                   boolean headOnly) {
        float e = 0.5F / 16;
        // Cabeça, corpo, braços e pernas nas mesmas posições da figura; as camadas externas vêm por cima.
        skinPart(quads, colors, skin, -0.25F, -0.5F, -0.25F, 0.25F, 0, 0.25F, 0, 0, false, 0);
        skinPart(quads, colors, skin, -0.25F, -0.5F, -0.25F, 0.25F, 0, 0.25F, 32, 0, true, e);
        if (headOnly) {
            return;
        }
        float arm = thin ? 3 / 16F : 0.25F;
        float l = 0.25F / 16;
        skinPart(quads, colors, skin, -0.25F, 0, -0.125F, 0.25F, 0.75F, 0.125F, 16, 16, false, 0);
        skinPart(quads, colors, skin, -0.25F, 0, -0.125F, 0.25F, 0.75F, 0.125F, 16, 32, true, l);
        skinPart(quads, colors, skin, -0.25F - arm, 0, -0.125F, -0.25F, 0.75F, 0.125F, 40, 16, false, 0);
        skinPart(quads, colors, skin, -0.25F - arm, 0, -0.125F, -0.25F, 0.75F, 0.125F, 40, 32, true, l);
        skinPart(quads, colors, skin, 0.25F, 0, -0.125F, 0.25F + arm, 0.75F, 0.125F, 32, 48, false, 0);
        skinPart(quads, colors, skin, 0.25F, 0, -0.125F, 0.25F + arm, 0.75F, 0.125F, 48, 48, true, l);
        skinPart(quads, colors, skin, -0.25F, 0.75F, -0.125F, 0, 1.5F, 0.125F, 0, 16, false, 0);
        skinPart(quads, colors, skin, -0.25F, 0.75F, -0.125F, 0, 1.5F, 0.125F, 0, 32, true, l);
        skinPart(quads, colors, skin, 0, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F, 16, 48, false, 0);
        skinPart(quads, colors, skin, 0, 0.75F, -0.125F, 0.25F, 1.5F, 0.125F, 0, 48, true, l);
    }

    /** Uma caixa da skin no padrão do jogo: frente, costas, lados, topo e base, pixel por pixel. */
    private static void skinPart(List<float[]> quads, List<Integer> colors, int[] skin, float x0, float y0, float z0,
                                 float x1, float y1, float z1, int u, int v, boolean outer, float grow) {
        int w = Math.round((x1 - x0) * 16);
        int h = Math.round((y1 - y0) * 16);
        int d = Math.round((z1 - z0) * 16);
        x0 -= grow;
        y0 -= grow;
        z0 -= grow;
        x1 += grow;
        y1 += grow;
        z1 += grow;
        float fw = x1 - x0;
        float fh = y1 - y0;
        float fd = z1 - z0;
        // Frente (-z), costas (+z), lado de -x, lado de +x, topo e base, como o jogo lê cada região.
        texels(quads, colors, skin, u + d, v + d, w, h, x0, y0, z0, fw, 0, 0, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u + 2 * d + w, v + d, w, h, x1, y0, z1, -fw, 0, 0, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u, v + d, d, h, x0, y0, z0, 0, 0, fd, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u + d + w, v + d, d, h, x1, y0, z1, 0, 0, -fd, 0, fh, 0, false, false, outer);
        texels(quads, colors, skin, u + d, v, w, d, x0, y0, z1, fw, 0, 0, 0, 0, -fd, false, false, outer);
        texels(quads, colors, skin, u + d + w, v, w, d, x0, y1, z0, fw, 0, 0, 0, 0, fd, false, false, outer);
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
        private final int pixels;
        private final int skin;
        private final Picture picture;

        private Thumb(int color, int pixels, int skin, Picture picture) {
            this.color = color;
            this.pixels = pixels;
            this.skin = skin;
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
    public boolean key(int code, Key kind) {
        // A tecla do menu volta, como na 1.8.9.
        if (platform.menuKeyDown()) {
            back.run();
            return true;
        }
        return false;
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
        if (button == 0 && maxScroll > 0 && mouseX >= catalogX + catalogWidth - 1
                && mouseX < catalogX + catalogWidth + 10 && mouseY >= catalogY && mouseY < catalogY + catalogHeight) {
            draggingBar = true;
            scrollTo(mouseY);
            return;
        }
        dragging = true;
        lastX = mouseX;
    }

    @Override
    public void drag(int rawX, int rawY) {
        int mouseX = Math.round(rawX / factor);
        if (draggingBar) {
            scrollTo(Math.round(rawY / factor));
        } else if (dragging) {
            yaw = (yaw - (mouseX - lastX) * 1.5F + 360) % 360;
            lastX = mouseX;
        }
    }

    @Override
    public void release() {
        dragging = false;
        draggingBar = false;
    }

    /** Leva a lista para onde a barra foi arrastada. */
    private void scrollTo(int mouseY) {
        float at = (mouseY - catalogY) / (float) Math.max(1, catalogHeight);
        int used = catalogHeight + maxScroll;
        scroll = Math.max(0, Math.min(maxScroll, Math.round(at * used - catalogHeight / 2.0F)));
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
