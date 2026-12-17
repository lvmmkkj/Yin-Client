package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Preset;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.AppearanceModule;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.module.Category;
import com.yinclient.render.SidebarIcon;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;

import com.yinclient.module.impl.visual.cosmetics.YinCosmetics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** Menu de mods: categorias à esquerda, módulos ou opções à direita. */
public final class MenuView implements View {

    private static final int SIDEBAR = 96;
    private static final int HEADER = 28;
    private static final int FOOTER = 16;
    private static final int PAD = 5;
    private static final int GAP = Theme.GAP;
    private static final int ICON = 16;
    private static final int CONTROL = Theme.CONTROL_HEIGHT;
    private static final int CARD = PAD + ICON + 3 + CONTROL + PAD;
    private static final int ROW = 22;
    private static final int LIST_ROW = 38;
    private static final int ARROW = 22;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF7C6CFF, 0xFF6C8CFF, 0xFF5FD38D, 0xFFF2C94C, 0xFFE5636B};

    private final YinCore core;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<YinModule, Float> lit = new HashMap<>();
    /** Nulo mostra todas as categorias. */
    private Category category;
    private boolean onlyEnabled;
    private String query = "";
    private boolean searching;
    private YinModule selected;
    private int offset;
    private float factor = 1;
    private int rows;
    private int visibleRows = 1;
    private boolean profiles;
    private String profileHint = "";
    private String warning = "";
    private long lastFrame;
    /** Opção de texto recebendo digitação, ou de tecla esperando uma. */
    private StringSetting editing;
    private KeySetting capturing;

    public MenuView(YinCore core) {
        this.core = core;
    }

    /** Abre direto nas opções de um módulo, como o botão "Opções" do editor de HUD. */
    public MenuView(YinCore core, YinModule module) {
        this.core = core;
        this.selected = module;
    }

    private static final class Hit {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final IntConsumer action;

        private Hit(int x, int y, int width, int height, IntConsumer action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.action = action;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        // Escala própria, como na tela inicial: o texto e os cartões ficam nítidos em qualquer janela.
        factor = Scale.factor(core.platform());
        canvas.push(0, 0, factor);
        draw(canvas, Math.round(width / factor), Math.round(height / factor), Math.round(mouseX / factor),
                Math.round(mouseY / factor));
        canvas.pop();
    }

    private void draw(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        int panelWidth = Math.min(menuWidth(), width - 16);
        int panelHeight = Math.min(menuHeight(), height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left - 1, top - 1, panelWidth + 2, panelHeight + 2, Theme.PANEL_RADIUS + 1, Theme.BORDER);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        // Cantos arredondados só do lado esquerdo: o trecho direito é completado em ângulo reto.
        Shapes.rounded(canvas, left, top, SIDEBAR, panelHeight, Theme.PANEL_RADIUS, Theme.SIDEBAR);
        canvas.fill(left + SIDEBAR - Theme.PANEL_RADIUS, top, Theme.PANEL_RADIUS, panelHeight, Theme.SIDEBAR);
        canvas.text("YIN", left + 14, top + 10, Theme.ACCENT, true);
        canvas.text(" CLIENT", left + 14 + canvas.textWidth("YIN"), top + 10, Theme.TEXT, true);

        int entryX = left + PAD;
        int entryW = SIDEBAR - 2 * PAD;
        int y = top + HEADER + GAP;
        y += entry(canvas, SidebarIcon.ALL, "Todos", !profiles && category == null, entryX, y, entryW, mouseX, mouseY, () -> select(null));
        for (Category each : Category.values()) {
            if (modulesOf(each).isEmpty()) {
                continue;
            }
            y += entry(canvas, icon(each), shortName(each), !profiles && category == each, entryX, y, entryW, mouseX, mouseY,
                    () -> select(each));
        }
        y += PAD;
        YinCosmetics cosmetics = cosmetics();
        if (cosmetics != null) {
            y += entry(canvas, SidebarIcon.COSMETICS, "Cosméticos", false, entryX, y, entryW, mouseX, mouseY,
                    () -> core.platform().open(new CosmeticsView(core.platform(), cosmetics)));
        }
        for (YinModule each : core.modules()) {
            if (each.hidden() && each.name().equals(AppearanceModule.NAME)) {
                y += entry(canvas, SidebarIcon.APPEARANCE, AppearanceModule.NAME, !profiles && selected == each, entryX, y, entryW, mouseX,
                        mouseY, () -> {
                            profiles = false;
                            selected = each;
                            offset = 0;
                        });
            }
        }
        entry(canvas, SidebarIcon.PROFILES, "Perfis", profiles, entryX, y, entryW, mouseX, mouseY, () -> {
            profiles = true;
            selected = null;
            offset = 0;
            warning = "";
        });

        int x = left + SIDEBAR + Theme.PADDING;
        int inner = panelWidth - SIDEBAR - 2 * Theme.PADDING;
        int listTop = top + HEADER;
        int contentHeight = panelHeight - HEADER - FOOTER;
        drawHeader(canvas, x, top, inner, mouseX, mouseY);
        if (profiles) {
            visibleRows = Math.max(1, (contentHeight + GAP) / (ROW));
            drawProfiles(canvas, x, listTop, inner - GAP - 2, mouseX, mouseY);
        } else if (selected == null) {
            drawModules(canvas, x, listTop, inner - GAP - 2, contentHeight, mouseX, mouseY, dt);
        } else {
            visibleRows = Math.max(1, (contentHeight + GAP) / ROW);
            drawSettings(canvas, x, listTop, inner - GAP - 2, mouseX, mouseY);
        }
        drawScrollBar(canvas, x + inner - 3, listTop, contentHeight);
        String footer = !warning.isEmpty() ? warning : capturing != null ? "Aperte uma tecla (Esc limpa)"
                : profiles && !profileHint.isEmpty() ? profileHint : "Perfil: " + core.profile();
        canvas.text(fit(canvas, footer, inner), x, top + panelHeight - FOOTER + 4,
                warning.isEmpty() ? Theme.TEXT_MUTED : Theme.DANGER, false);
    }

    /** Tamanho do painel escolhido na Aparência; sem ela, o tamanho normal. */
    private int menuWidth() {
        for (YinModule module : core.modules()) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).menuWidth();
            }
        }
        return 440;
    }

    private int menuHeight() {
        for (YinModule module : core.modules()) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).menuHeight();
            }
        }
        return 264;
    }

    private YinCosmetics cosmetics() {
        for (YinModule module : core.modules()) {
            if (module instanceof YinCosmetics) {
                return (YinCosmetics) module;
            }
        }
        return null;
    }

    private void select(Category wanted) {
        profiles = false;
        category = wanted;
        selected = null;
        offset = 0;
    }

    /** O item do módulo; sem ele (na 26.4 os itens só existem dentro de um mundo), a inicial num quadrado. */
    private void drawIcon(Canvas canvas, String name, int x, int y) {
        Object icon = core.platform().moduleIcon(name);
        if (icon != null) {
            canvas.item(icon, x, y);
            return;
        }
        com.yinclient.moderno.core.Picture picture = core.platform().moduleIconPicture(name);
        if (picture != null) {
            canvas.picture(picture, x, y, 16, 16);
            return;
        }
        Shapes.rounded(canvas, x + 1, y + 1, ICON - 2, ICON - 2, 3, Theme.ACCENT_SOFT);
        String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        canvas.text(letter, x + (ICON - canvas.textWidth(letter)) / 2, y + 4, Theme.ACCENT, false);
    }

    private static SidebarIcon icon(Category category) {
        switch (category) {
            case PERFORMANCE:
                return SidebarIcon.PERFORMANCE;
            case PVP:
                return SidebarIcon.PVP;
            case VISUAL:
                return SidebarIcon.VISUAL;
            default:
                return SidebarIcon.UTILITY;
        }
    }

    private int entry(Canvas canvas, SidebarIcon icon, String label, boolean active, int x, int y, int width, int mouseX, int mouseY,
                      Runnable action) {
        int height = 18;
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        if (active) {
            Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS, Theme.ACCENT_SOFT);
            Shapes.rounded(canvas, x, y + 4, 2, height - 8, 1, Theme.ACCENT);
        } else if (hover) {
            Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS, Theme.SURFACE_HOVER);
        }
        int tint = active ? Theme.ACCENT : Theme.TEXT_MUTED;
        int textX = x + Theme.PADDING - 1 + SidebarIcon.SIZE + 4;
        icon.draw(x + Theme.PADDING - 1, y + (height - SidebarIcon.SIZE) / 2,
                (left, top, wide, tall) -> canvas.fill(left, top, wide, tall, tint));
        canvas.text(fit(canvas, label, x + width - 2 - textX), textX, y + 5,
                active ? Theme.TEXT : Theme.TEXT_MUTED, false);
        hits.add(new Hit(x, y, width, height, b -> action.run()));
        return height + 2;
    }

    private void drawHeader(Canvas canvas, int x, int top, int inner, int mouseX, int mouseY) {
        int y = top + (HEADER - CONTROL) / 2;
        if (selected != null) {
            YinModule module = selected;
            int back = canvas.textWidth("Voltar") + 12;
            int reset = canvas.textWidth("Restaurar") + 12;
            button(canvas, x, y, back, CONTROL, "Voltar", false, mouseX, mouseY, b -> {
                selected = null;
                offset = 0;
            });
            button(canvas, x + inner - reset, y, reset, CONTROL, "Restaurar", false, mouseX, mouseY,
                    b -> module.resetSettings());
            String title = fit(canvas, module.name(), inner - back - reset - 2 * GAP);
            canvas.text(title, x + back + GAP + (inner - back - reset - 2 * GAP - canvas.textWidth(title)) / 2, y + 3,
                    Theme.TEXT, true);
            return;
        }
        if (profiles) {
            canvas.text("Perfis prontos", x, y + 3, Theme.TEXT, true);
            return;
        }
        int hud = canvas.textWidth("Editar HUD") + 12;
        int active = canvas.textWidth("Ativos") + 12;
        int box = inner - hud - active - 2 * GAP;
        Shapes.rounded(canvas, x, y, box, CONTROL, Theme.RADIUS, Theme.CONTROL);
        if (searching) {
            canvas.fill(x, y + CONTROL - 1, box, 1, Theme.ACCENT);
        }
        String typed = searching ? query + "_" : query;
        if (typed.isEmpty()) {
            canvas.text("Buscar módulo...", x + 5, y + 3, Theme.TEXT_MUTED, false);
        } else {
            while (typed.length() > 1 && canvas.textWidth(typed) > box - 10) {
                typed = typed.substring(1);
            }
            canvas.text(typed, x + 5, y + 3, Theme.TEXT, false);
        }
        hits.add(new Hit(x, y, box, CONTROL, b -> {
            searching = true;
            if (b == 1) {
                query = "";
                offset = 0;
            }
        }));
        button(canvas, x + box + GAP, y, active, CONTROL, "Ativos", onlyEnabled, mouseX, mouseY, b -> {
            onlyEnabled = !onlyEnabled;
            offset = 0;
        });
        button(canvas, x + box + GAP + active + GAP, y, hud, CONTROL, "Editar HUD", false, mouseX, mouseY,
                b -> core.platform().open(new HudEditorView(core)));
    }

    /** Mostra que a lista continua; a roda do mouse rola. */
    private void drawScrollBar(Canvas canvas, int x, int y, int height) {
        if (rows <= visibleRows) {
            return;
        }
        int size = Math.max(12, height * visibleRows / rows);
        Shapes.rounded(canvas, x, y + (height - size) * offset / (rows - visibleRows), 3, size, 1, Theme.CONTROL_HOVER);
    }

    private List<YinModule> modulesOf(Category wanted) {
        List<YinModule> found = new ArrayList<>();
        for (YinModule module : core.modules()) {
            if (module.category() == wanted && !module.hidden()) {
                found.add(module);
            }
        }
        return found;
    }

    private List<YinModule> filtered() {
        List<YinModule> found = new ArrayList<>();
        String wanted = query.trim().toLowerCase(java.util.Locale.ROOT);
        for (YinModule module : core.modules()) {
            if (!module.hidden() && (category == null || module.category() == category) && (!onlyEnabled || module.isEnabled())
                    && (wanted.isEmpty() || module.name().toLowerCase(java.util.Locale.ROOT).contains(wanted))) {
                found.add(module);
            }
        }
        return found;
    }

    private static String shortName(Category category) {
        switch (category) {
            case PERFORMANCE:
                return "Desempenho";
            case PVP:
                return "PvP";
            case VISUAL:
                return "Visuais";
            default:
                return "Utilidades";
        }
    }

    private boolean configurable(YinModule module) {
        for (Setting<?> setting : module.settings()) {
            if (module.listed(setting)) {
                return true;
            }
        }
        return false;
    }

    private void drawModules(Canvas canvas, int x, int top, int width, int contentHeight, int mouseX, int mouseY,
                             float dt) {
        List<YinModule> modules = filtered();
        if (modules.isEmpty()) {
            canvas.text(onlyEnabled ? "Nenhum módulo ligado aqui." : "Nada encontrado.", x, top + 6,
                    Theme.TEXT_MUTED, false);
            rows = 0;
            return;
        }
        if (listLayout()) {
            visibleRows = Math.max(1, (contentHeight + GAP) / LIST_ROW);
            rows = modules.size();
            clampOffset();
            for (int i = offset; i < rows && i < offset + visibleRows; i++) {
                listRow(canvas, modules.get(i), x, top + (i - offset) * LIST_ROW, width, mouseX, mouseY, dt);
            }
            return;
        }
        int columns = Math.max(1, Math.min(4, (width + GAP) / (86 + GAP)));
        int cardWidth = (width - (columns - 1) * GAP) / columns;
        rows = (modules.size() + columns - 1) / columns;
        visibleRows = Math.max(1, (contentHeight + GAP) / (CARD + GAP));
        clampOffset();
        for (int line = offset; line < rows && line < offset + visibleRows; line++) {
            for (int c = 0; c < columns; c++) {
                int index = line * columns + c;
                if (index >= modules.size()) {
                    break;
                }
                card(canvas, modules.get(index), x + c * (cardWidth + GAP), top + (line - offset) * (CARD + GAP),
                        cardWidth, mouseX, mouseY, dt);
            }
        }
    }

    private boolean listLayout() {
        for (YinModule module : core.modules()) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).listLayout();
            }
        }
        return true;
    }

    /** Uma linha da lista: barra de destaque, ícone, nome, descrição, seta e interruptor. */
    private void listRow(Canvas canvas, YinModule module, int x, int y, int width, int mouseX, int mouseY,
                         float dt) {
        float target = module.isEnabled() ? 1 : 0;
        float now = lit.getOrDefault(module, target);
        now += (target - now) * Math.min(1, dt * 14);
        lit.put(module, now);
        boolean has = configurable(module);
        int height = LIST_ROW - GAP;
        int switchX = x + width - PAD - Theme.SWITCH_WIDTH;
        int arrowX = switchX - GAP - ARROW;
        int controlY = y + (height - CONTROL) / 2;
        hits.add(new Hit(switchX, controlY, Theme.SWITCH_WIDTH, CONTROL, b -> module.setEnabled(!module.isEnabled())));
        if (has) {
            hits.add(new Hit(arrowX, controlY, ARROW, CONTROL, b -> {
                selected = module;
                offset = 0;
            }));
        }
        hits.add(new Hit(x, y, width, height, b -> {
            if (b == 0) {
                module.setEnabled(!module.isEnabled());
            } else if (b == 1 && has) {
                selected = module;
                offset = 0;
            }
        }));

        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        int base = hover ? Theme.SURFACE_HOVER : Theme.SURFACE;
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS, base);
        if (now > 0.02F) {
            Shapes.rounded(canvas, x + 1, y + 6, 2, height - 12, 1, Shapes.mix(base, Theme.ACCENT, now));
        }
        int textX = x + PAD + 4 + ICON + PAD;
        drawIcon(canvas, module.name(), x + PAD + 4, y + (height - ICON) / 2);
        // Sem configurações, o texto usa o espaço da seta.
        int textWidth = (has ? arrowX : switchX - GAP) - textX - PAD;
        canvas.text(fit(canvas, module.name(), textWidth), textX, y + 5,
                now > 0.5F ? Theme.ACCENT : Theme.TEXT, false);
        canvas.text(fit(canvas, ModuleInfo.of(module.name()), textWidth), textX, y + 18, Theme.TEXT_MUTED, false);
        if (has) {
            boolean overArrow = mouseX >= arrowX && mouseX < arrowX + ARROW && mouseY >= controlY
                    && mouseY < controlY + CONTROL;
            Shapes.rounded(canvas, arrowX, controlY, ARROW, CONTROL, Theme.RADIUS,
                    overArrow ? Theme.CONTROL_HOVER : Theme.CONTROL);
            canvas.text(">", arrowX + (ARROW - canvas.textWidth(">")) / 2, controlY + 3, Theme.TEXT, false);
        }
        pill(canvas, switchX, controlY + 1, now);
    }

    private void card(Canvas canvas, YinModule module, int x, int y, int width, int mouseX, int mouseY, float dt) {
        float target = module.isEnabled() ? 1 : 0;
        float now = lit.getOrDefault(module, target);
        now += (target - now) * Math.min(1, dt * 14);
        lit.put(module, now);
        boolean has = configurable(module);
        int controlY = y + PAD + ICON + 3;
        int switchX = x + width - PAD - Theme.SWITCH_WIDTH;
        int optionsWidth = switchX - GAP - (x + PAD);
        // Os controles vêm antes do fundo: o primeiro registro sob o cursor é o que age.
        hits.add(new Hit(switchX, controlY, Theme.SWITCH_WIDTH, CONTROL, b -> module.setEnabled(!module.isEnabled())));
        if (has) {
            hits.add(new Hit(x + PAD, controlY, optionsWidth, CONTROL, b -> {
                selected = module;
                offset = 0;
            }));
        }
        hits.add(new Hit(x, y, width, CARD, b -> {
            if (b == 0) {
                module.setEnabled(!module.isEnabled());
            } else if (b == 1 && has) {
                selected = module;
                offset = 0;
            }
        }));

        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + CARD;
        int base = hover ? Theme.SURFACE_HOVER : Theme.SURFACE;
        if (now > 0.02F) {
            Shapes.rounded(canvas, x, y, width, CARD, Theme.RADIUS, Shapes.mix(base, Theme.ACCENT, now));
            Shapes.rounded(canvas, x + 1, y + 1, width - 2, CARD - 2, Theme.RADIUS - 1, base);
        } else {
            Shapes.rounded(canvas, x, y, width, CARD, Theme.RADIUS, base);
        }
        drawIcon(canvas, module.name(), x + PAD, y + PAD);
        canvas.text(fit(canvas, module.name(), width - 3 * PAD - ICON), x + PAD + ICON + PAD, y + PAD + 4,
                Theme.TEXT, false);
        boolean overOptions = has && mouseX >= x + PAD && mouseX < x + PAD + optionsWidth && mouseY >= controlY
                && mouseY < controlY + CONTROL;
        Shapes.rounded(canvas, x + PAD, controlY, optionsWidth, CONTROL, Theme.RADIUS,
                overOptions ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String label = has ? (canvas.textWidth("Opções") + 6 <= optionsWidth ? "Opções" : ">") : "Sem opções";
        label = fit(canvas, label, optionsWidth - 4);
        canvas.text(label, x + PAD + (optionsWidth - canvas.textWidth(label)) / 2, controlY + 3,
                has ? Theme.TEXT : Theme.TEXT_MUTED, false);
        pill(canvas, switchX, controlY + 1, now);
    }

    private void drawProfiles(Canvas canvas, int x, int top, int width, int mouseX, int mouseY) {
        Preset[] presets = Preset.values();
        rows = presets.length + 1;
        clampOffset();
        String hint = warning;
        profileHint = "";
        for (int i = offset; i < rows && i < offset + visibleRows; i++) {
            Preset preset = i == 0 ? null : presets[i - 1];
            String name = preset == null ? YinCore.STANDARD : preset.title();
            boolean active = name.equals(core.profile());
            int y = top + (i - offset) * ROW;
            Hit hit = new Hit(x, y, width, ROW - 2, b -> warning = core.useProfile(preset) ? ""
                    : "O perfil atual não pôde ser salvo.");
            boolean hover = hit.contains(mouseX, mouseY);
            Shapes.rounded(canvas, x, y, width, ROW - 2, Theme.RADIUS, hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
            if (active) {
                Shapes.rounded(canvas, x + 1, y + 4, 2, ROW - 10, 1, Theme.ACCENT);
            }
            canvas.text(fit(canvas, name, width - 70), x + 8, y + 6, active ? Theme.ACCENT : Theme.TEXT, false);
            String state = active ? "Em uso" : "Usar";
            canvas.text(state, x + width - 6 - canvas.textWidth(state), y + 6, Theme.TEXT_MUTED, false);
            if (hint.isEmpty() && hover) {
                hint = preset == null ? "Os seus módulos e posições." : preset.summary();
            }
            hits.add(hit);
        }
        if (warning.isEmpty()) {
            // Fica no rodapé, para não cair em cima da lista.
            profileHint = hint;
        }
    }

    private void drawSettings(Canvas canvas, int x, int top, int width, int mouseX, int mouseY) {
        List<Setting<?>> settings = new ArrayList<>();
        for (Setting<?> setting : selected.settings()) {
            if (selected.listed(setting)) {
                settings.add(setting);
            }
        }
        rows = settings.size();
        clampOffset();
        for (int i = offset; i < rows && i < offset + visibleRows; i++) {
            Setting<?> setting = settings.get(i);
            int y = top + (i - offset) * ROW;
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + ROW - 2;
            Shapes.rounded(canvas, x, y, width, ROW - 2, Theme.RADIUS, hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
            int right = x + width - 6;
            if (setting == editing) {
                // Enquanto se digita, a linha inteira mostra o fim do texto.
                String typed = editing.get() + "_";
                while (typed.length() > 1 && canvas.textWidth(typed) > width - 12) {
                    typed = typed.substring(1);
                }
                canvas.fill(x + 4, y + ROW - 4, width - 8, 1, Theme.ACCENT);
                canvas.text(typed, x + 6, y + 6, Theme.TEXT, false);
                hits.add(new Hit(x, y, width, ROW - 2, b -> editing = (StringSetting) setting));
                continue;
            }
            canvas.text(fit(canvas, setting.getName(), width - 112), x + 8, y + 6, Theme.TEXT, false);
            if (setting instanceof BooleanSetting) {
                BooleanSetting flag = (BooleanSetting) setting;
                pill(canvas, right - Theme.SWITCH_WIDTH, y + 4, flag.get() ? 1 : 0);
                hits.add(new Hit(x, y, width, ROW - 2, b -> flag.toggle()));
            } else if (setting instanceof ModeSetting) {
                ModeSetting mode = (ModeSetting) setting;
                String value = fit(canvas, mode.get(), 96);
                canvas.text(value, right - canvas.textWidth(value), y + 6, Theme.ACCENT, false);
                hits.add(new Hit(x, y, width, ROW - 2, b -> mode.cycle()));
            } else if (setting instanceof NumberSetting) {
                NumberSetting number = (NumberSetting) setting;
                button(canvas, right - 76, y + 3, 14, 14, "-", false, mouseX, mouseY,
                        b -> number.set(number.get() - number.getStep()));
                button(canvas, right - 14, y + 3, 14, 14, "+", false, mouseX, mouseY,
                        b -> number.set(number.get() + number.getStep()));
                String value = format(number.get());
                canvas.text(value, right - 45 - canvas.textWidth(value) / 2, y + 6, Theme.TEXT, false);
            } else if (setting instanceof StringSetting) {
                StringSetting text = (StringSetting) setting;
                String value = fit(canvas, text.get().isEmpty() ? "(vazio)" : text.get(), 96);
                canvas.text(value, right - canvas.textWidth(value), y + 6, Theme.ACCENT, false);
                hits.add(new Hit(x, y, width, ROW - 2, b -> editing = text));
            } else if (setting instanceof KeySetting) {
                KeySetting key = (KeySetting) setting;
                String value = key == capturing ? "Aperte..." : key.get() == KeySetting.NONE ? "Nenhuma"
                        : core.platform().codeName(key.get());
                value = fit(canvas, value, 96);
                canvas.text(value, right - canvas.textWidth(value), y + 6, Theme.ACCENT, false);
                hits.add(new Hit(x, y, width, ROW - 2, b -> capturing = key));
            } else if (setting instanceof ColorSetting) {
                ColorSetting color = (ColorSetting) setting;
                Shapes.rounded(canvas, right - 24, y + 4, 24, 12, 3, 0xFF000000 | color.current());
                if (color.isRainbow()) {
                    canvas.text("RGB", right - 48, y + 6, Theme.TEXT_MUTED, false);
                }
                hits.add(new Hit(x, y, width, ROW - 2, b -> nextColor(color, b)));
            }
        }
    }

    /** Botão esquerdo troca a cor, mantendo a opacidade; o direito liga o modo RGB. */
    private static void nextColor(ColorSetting color, int button) {
        if (button == 1) {
            color.setRainbow(!color.isRainbow());
            return;
        }
        int next = 0;
        for (int i = 0; i < COLORS.length; i++) {
            if ((COLORS[i] & 0x00FFFFFF) == (color.get() & 0x00FFFFFF)) {
                next = (i + 1) % COLORS.length;
            }
        }
        color.set(color.get() & 0xFF000000 | COLORS[next] & 0x00FFFFFF);
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString((long) value)
                : Double.toString(Math.round(value * 100) / 100.0);
    }

    /** Chave arredondada; {@code amount} vai de 0 (desligada) a 1 (ligada). */
    static void pill(Canvas canvas, int x, int y, float amount) {
        Shapes.rounded(canvas, x, y, Theme.SWITCH_WIDTH, 12, 6, Shapes.mix(Theme.CONTROL_HOVER, Theme.ACCENT, amount));
        Shapes.circle(canvas, x + 6 + (Theme.SWITCH_WIDTH - 12) * amount, y + 6, 4, 0xFFFFFFFF);
    }

    private void button(Canvas canvas, int x, int y, int width, int height, String label, boolean active, int mouseX,
                        int mouseY, IntConsumer action) {
        Hit hit = new Hit(x, y, width, height, action);
        int fill = active ? Theme.ACCENT : hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL;
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS, fill);
        String shown = fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + (height - 8) / 2,
                active ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(hit);
    }

    /** Encurta com reticências, para o texto nunca invadir o vizinho. */
    static String fit(Canvas canvas, String text, int width) {
        if (canvas.textWidth(text) <= width) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && canvas.textWidth(cut + "...") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private void clampOffset() {
        offset = Math.max(0, Math.min(offset, rows - visibleRows));
    }

    @Override
    public void click(int rawX, int rawY, int button) {
        int mouseX = Math.round(rawX / factor);
        int mouseY = Math.round(rawY / factor);
        editing = null;
        capturing = null;
        searching = false;
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                hit.action.accept(button);
                return;
            }
        }
    }

    @Override
    public boolean key(int code, Key kind) {
        if (searching && capturing == null && editing == null) {
            if (kind == Key.ESCAPE || kind == Key.ENTER) {
                searching = false;
            } else if (kind == Key.BACKSPACE && !query.isEmpty()) {
                query = query.substring(0, query.offsetByCodePoints(query.length(), -1));
                offset = 0;
            } else if (kind == Key.DELETE) {
                query = "";
                offset = 0;
            } else if (kind == Key.PASTE) {
                typed(core.platform().clipboard());
            }
            return true;
        }
        if (capturing != null) {
            if (kind == Key.BACKSPACE || kind == Key.DELETE) {
                capturing.set(KeySetting.NONE);
            } else if (kind != Key.ESCAPE) {
                capturing.set(code);
            }
            capturing = null;
            return true;
        }
        if (editing == null) {
            return false;
        }
        String text = editing.get();
        if (kind == Key.ESCAPE || kind == Key.ENTER) {
            editing = null;
        } else if (kind == Key.BACKSPACE && !text.isEmpty()) {
            editing.set(text.substring(0, text.offsetByCodePoints(text.length(), -1)));
        } else if (kind == Key.DELETE) {
            editing.set("");
        } else if (kind == Key.PASTE) {
            typed(core.platform().clipboard());
        }
        return true;
    }

    @Override
    public void typed(String text) {
        if (searching && editing == null && text != null) {
            StringBuilder clean = new StringBuilder(query);
            text.codePoints().filter(c -> c >= ' ' && c != 127 && c != '\u00a7' && clean.length() < 32)
                    .forEach(clean::appendCodePoint);
            query = clean.toString();
            offset = 0;
            return;
        }
        if (editing == null || text == null) {
            return;
        }
        StringBuilder clean = new StringBuilder(editing.get());
        text.codePoints().filter(c -> c >= ' ' && c != 127 && c != '\u00a7').forEach(clean::appendCodePoint);
        editing.set(clean.toString());
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset -= direction;
        clampOffset();
    }

    @Override
    public void closed() {
        core.flush();
    }
}
