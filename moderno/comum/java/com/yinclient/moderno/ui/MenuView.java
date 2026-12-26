package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.KeySetting;
import com.yinclient.moderno.core.Preset;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.AppearanceModule;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.module.Category;
import com.yinclient.render.Theme;
import com.yinclient.ui.Motion;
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

/** Menu de mods no desenho do 1.8.9: abas no alto, cartões em duas colunas e as opções ao lado. */
public final class MenuView implements View {

    private static final int HEADER = 36;
    private static final int TABS = 24;
    private static final int FOOTER = 16;
    private static final int SPLIT_WIDTH = 360;
    private static final int PAD = 8;
    private static final int GAP = Theme.GAP;
    private static final int CONTROL = Theme.CONTROL_HEIGHT;
    private static final int CARD = 52;
    private static final int ROW = 32;
    private static final int PROFILE_ROW = 28;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF8EA6FF, 0xFF6C8CFF, 0xFF5FD38D, 0xFFF2C94C, 0xFFE5636B};

    private final YinCore core;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<YinModule, Float> lit = new HashMap<>();
    /** Nulo mostra todas as categorias. */
    private Category category;
    private boolean onlyEnabled;
    private String query = "";
    private boolean searching;
    private YinModule selected;
    /** Módulo aberto no painel lateral, com rolagem própria. */
    private YinModule focused;
    private int sideOffset;
    private int sideRows;
    private int sideVisible = 1;
    private int sideLeft = Integer.MAX_VALUE;
    private int offset;
    private float factor = 1;
    private int rows;
    private int visibleRows = 1;
    private static final String CREATE = "criar";
    private static final String RENAME = "renomear";
    private static final String DELETE = "excluir";
    private static final String CONFIRM = "confirmar";
    private boolean blank;
    /** Cartão com as ações abertas. */
    private String opened;
    /** Barra de número sendo arrastada. */
    private NumberSetting sliding;
    private int slideX;
    private int slideWidth;
    private int pressedX;
    private boolean profiles;
    private String warning = "";
    private long lastFrame;
    /** Opção de texto recebendo digitação, ou de tecla esperando uma. */
    private StringSetting editing;
    private final StringSetting profileName = new StringSetting("Nome do perfil", "", 24);
    private boolean deleteAsked;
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
        core.menuDrawn();
        hits.clear();
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        int panelWidth = Math.min(menuWidth(), width - 16);
        int panelHeight = Math.min(menuHeight(), height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        if (core.platform().inWorld()) {
            canvas.fill(0, 0, width, height, Theme.OVERLAY);
        } else {
            MenuBackground.draw(core.platform(), canvas, width, height, mouseX, mouseY);
        }
        if (core.appearance().showBorder()) {
            Shapes.rounded(canvas, left - 1, top - 1, panelWidth + 2, panelHeight + 2, Theme.PANEL_RADIUS + 1,
                    MenuBackground.BORDER);
        }
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        drawHeader(canvas, left, top, panelWidth, mouseX, mouseY);
        int tabs = drawTabs(canvas, left, top + HEADER, panelWidth, mouseX, mouseY);

        int bodyTop = top + HEADER + tabs + PAD;
        int bodyHeight = top + panelHeight - FOOTER - bodyTop;
        boolean split = !profiles && selected == null && panelWidth >= SPLIT_WIDTH;
        int listWidth = split ? (panelWidth - 3 * PAD) * 63 / 100 : panelWidth - 2 * PAD;
        sideLeft = split ? left + 2 * PAD + listWidth : Integer.MAX_VALUE;
        if (profiles) {
            drawProfiles(canvas, left + PAD, bodyTop, listWidth - 6, bodyHeight, mouseX, mouseY);
        } else if (selected != null) {
            visibleRows = Math.max(1, (bodyHeight + GAP) / ROW);
            rows = listed(selected).size();
            clampOffset();
            drawSettings(canvas, selected, left + PAD, bodyTop, listWidth - 6, offset, visibleRows, mouseX, mouseY);
        } else {
            drawModules(canvas, left + PAD, bodyTop, listWidth - 6, bodyHeight, split, mouseX, mouseY, dt);
        }
        drawScrollBar(canvas, left + PAD + listWidth - 3, bodyTop, bodyHeight);
        if (split) {
            drawSide(canvas, sideLeft, bodyTop, panelWidth - listWidth - 3 * PAD, bodyHeight, mouseX, mouseY);
        }
        String footer = !warning.isEmpty() ? warning : capturing != null ? "Aperte uma tecla (Esc limpa)"
                : "Perfil: " + core.profile() + "  |  " + menuKeyName() + " fecha";
        canvas.text(fit(canvas, footer, panelWidth - 2 * PAD), left + PAD, top + panelHeight - FOOTER + 4,
                warning.isEmpty() ? Theme.TEXT_MUTED : Theme.DANGER, false);
    }

    /** Tamanho do painel escolhido na Aparência; sem ela, o tamanho normal. */
    private String menuKeyName() {
        int code = AppearanceModule.menuCode();
        return code <= 0 || code == core.platform().rightShiftCode() ? "Shift direito"
                : core.platform().codeName(code);
    }

    /** Tamanho do painel escolhido na Aparência. */
    private int menuWidth() {
        for (YinModule module : core.modules()) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).menuWidth();
            }
        }
        return 520;
    }

    private int menuHeight() {
        for (YinModule module : core.modules()) {
            if (module instanceof AppearanceModule) {
                return ((AppearanceModule) module).menuHeight();
            }
        }
        return 310;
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

    /** Marca, contagem de módulos ativos, voltar ou busca, e atalho para o HUD. */
    private void drawHeader(Canvas canvas, int left, int top, int width, int mouseX, int mouseY) {
        Shapes.rounded(canvas, left + PAD, top + 8, 20, 20, 6, Theme.ACCENT_SOFT);
        MenuBackground.logo(core.platform(), canvas, left + PAD + 10, top + 18, 7);
        canvas.text("Yin Mods", left + PAD + 26, top + 9, Theme.TEXT, false);
        int on = 0;
        for (YinModule module : core.modules()) {
            if (!module.hidden() && module.isEnabled()) {
                on++;
            }
        }
        canvas.text(on + " ativos", left + PAD + 26, top + 20, Theme.TEXT_MUTED, false);
        canvas.fill(left, top + HEADER - 1, width, 1, MenuBackground.BORDER);

        int y = top + (HEADER - CONTROL) / 2;
        int right = left + width - PAD;
        if (selected != null) {
            YinModule module = selected;
            int back = canvas.textWidth("Voltar") + 12;
            int reset = canvas.textWidth("Restaurar") + 12;
            boolean confirm = module == confirmingReset;
            if (confirm) {
                reset = canvas.textWidth("Confirmar") + 12;
            }
            // Segundo clique confirma, pois apaga todas as opções do módulo.
            button(canvas, right - reset, y, reset, CONTROL, confirm ? "Confirmar" : "Restaurar", confirm, mouseX,
                    mouseY, b -> {
                        if (module == confirmingReset) {
                            module.resetSettings();
                        }
                        confirmingReset = module == confirmingReset ? null : module;
                    });
            button(canvas, right - reset - GAP - back, y, back, CONTROL, "Voltar", false, mouseX, mouseY, b -> {
                selected = null;
                confirmingReset = null;
                offset = 0;
            });
            int room = right - reset - back - 3 * GAP - (left + PAD + 90);
            canvas.text(fit(canvas, module.name(), room), left + PAD + 90, y + 3, Theme.ACCENT, false);
            return;
        }
        int hud = canvas.textWidth("Ver HUD") + 12;
        int active = canvas.textWidth("Ativos") + 12;
        int hudX = right - hud;
        button(canvas, hudX, y, hud, CONTROL, "Ver HUD", false, mouseX, mouseY,
                b -> core.platform().open(new HudEditorView(core)));
        if (profiles) {
            return;
        }
        int activeX = hudX - GAP - active;
        int box = Math.min(150, activeX - GAP - (left + PAD + 90));
        int boxX = activeX - GAP - box;
        Shapes.rounded(canvas, boxX, y, box, CONTROL, Theme.RADIUS, Theme.CONTROL);
        if (searching) {
            canvas.fill(boxX + 2, y + CONTROL - 1, box - 4, 1, Theme.ACCENT);
        }
        String typed = searching ? query + "_" : query;
        if (typed.isEmpty()) {
            canvas.text(fit(canvas, "Buscar mod...", box - 10), boxX + 5, y + 3, Theme.TEXT_MUTED, false);
        } else {
            while (typed.length() > 1 && canvas.textWidth(typed) > box - 10) {
                typed = typed.substring(1);
            }
            canvas.text(typed, boxX + 5, y + 3, Theme.TEXT, false);
        }
        hits.add(new Hit(boxX, y, box, CONTROL, b -> {
            searching = true;
            if (b == 1) {
                query = "";
                offset = 0;
            }
        }));
        button(canvas, activeX, y, active, CONTROL, "Ativos", onlyEnabled, mouseX, mouseY, b -> {
            onlyEnabled = !onlyEnabled;
            offset = 0;
        });
    }

    /** Abas de categoria, cosméticos, perfis e aparência; quebram de linha se faltar espaço. */
    private int drawTabs(Canvas canvas, int left, int top, int width, int mouseX, int mouseY) {
        List<String> labels = new ArrayList<>();
        List<Boolean> actives = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        labels.add("Todos");
        actives.add(!profiles && selected == null && category == null);
        actions.add(() -> select(null));
        for (Category each : Category.values()) {
            if (modulesOf(each).isEmpty()) {
                continue;
            }
            labels.add(shortName(each));
            actives.add(!profiles && selected == null && category == each);
            actions.add(() -> select(each));
        }
        YinCosmetics cosmetics = cosmetics();
        if (cosmetics != null) {
            labels.add("Cosméticos");
            actives.add(false);
            actions.add(() -> core.platform().open(
                    new CosmeticsView(core.platform(), cosmetics, () -> core.platform().open(new MenuView(core)))));
        }
        labels.add("Perfis");
        actives.add(profiles);
        actions.add(() -> {
            profiles = true;
            selected = null;
            offset = 0;
            warning = "";
        });
        for (YinModule each : core.modules()) {
            if (each.hidden() && each.name().equals(AppearanceModule.NAME)) {
                labels.add(AppearanceModule.NAME);
                actives.add(!profiles && selected == each);
                actions.add(() -> {
                    profiles = false;
                    selected = each;
                    offset = 0;
                });
            }
        }
        int x = left + PAD;
        int y = top + (TABS - CONTROL) / 2;
        for (int i = 0; i < labels.size(); i++) {
            int tab = canvas.textWidth(labels.get(i)) + 12;
            if (x + tab > left + width - PAD) {
                x = left + PAD;
                y += CONTROL + GAP;
            }
            Runnable action = actions.get(i);
            button(canvas, x, y, tab, CONTROL, labels.get(i), actives.get(i), mouseX, mouseY, b -> action.run());
            x += tab + GAP;
        }
        int height = y + CONTROL + (TABS - CONTROL) / 2 - top;
        canvas.fill(left, top + height, width, 1, MenuBackground.BORDER);
        return height;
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

    private List<Setting<?>> listed(YinModule module) {
        List<Setting<?>> settings = new ArrayList<>();
        for (Setting<?> setting : module.settings()) {
            if (module.listed(setting)) {
                settings.add(isShortcut(setting) ? 0 : settings.size(), setting);
            }
        }
        return settings;
    }

    private static boolean isShortcut(Setting<?> setting) {
        return setting instanceof KeySetting && setting.getName().equals("Atalho para ligar");
    }

    private void drawModules(Canvas canvas, int x, int top, int width, int contentHeight, boolean split,
                             int mouseX, int mouseY, float dt) {
        List<YinModule> modules = filtered();
        if (modules.isEmpty()) {
            canvas.text(onlyEnabled ? "Nenhum módulo ligado aqui." : "Nada encontrado.", x, top + 6,
                    Theme.TEXT_MUTED, false);
            rows = 0;
            focused = null;
            return;
        }
        // Sem escolha, ou fora do filtro, o painel mostra o primeiro da lista.
        if (split && !modules.contains(focused)) {
            focused = modules.get(0);
            sideOffset = 0;
        }
        int columns = width >= 220 ? 2 : 1;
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
                card(canvas, modules.get(index), split, x + c * (cardWidth + GAP), top + (line - offset) * (CARD + GAP),
                        cardWidth, mouseX, mouseY, dt);
            }
        }
    }

    /** Os desenhos já carregados; ficam enquanto o jogo estiver aberto, são poucos e pequenos. */
    private static final java.util.Map<String, Picture> ICONS = new java.util.HashMap<>();

    private Picture icon(String module) {
        return picture(core.platform(), com.yinclient.render.ModuleIcons.path(module));
    }

    static Picture picture(com.yinclient.moderno.core.Platform platform, String path) {
        if (!ICONS.containsKey(path)) {
            Picture loaded = null;
            try (java.io.InputStream in = MenuView.class.getResourceAsStream("/assets/yinclient/" + path)) {
                if (in != null) {
                    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                    byte[] part = new byte[4096];
                    for (int read; (read = in.read(part)) > 0; ) {
                        bytes.write(part, 0, read);
                    }
                    loaded = platform.picture(bytes.toByteArray());
                }
            } catch (java.io.IOException | RuntimeException e) {
                System.err.println("[Yin Client] Ícone não carregado: " + path);
            }
            ICONS.put(path, loaded);
        }
        return ICONS.get(path);
    }

    private void card(Canvas canvas, YinModule module, boolean split, int x, int y, int width, int mouseX,
                      int mouseY, float dt) {
        float target = module.isEnabled() ? 1 : 0;
        float now = lit.getOrDefault(module, target);
        now = Motion.isEnabled() ? now + (target - now) * Math.min(1, dt * 14) : target;
        lit.put(module, now);
        boolean has = !listed(module).isEmpty();
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + CARD;
        MenuBackground.panel(canvas, x, y, width, CARD, 8, split && module == focused || hover);
        int switchX = x + width - 7 - Theme.SWITCH_WIDTH;
        // A chave vem antes do cartão: o primeiro registro sob o cursor é o que age.
        if (!module.locked()) {
            hits.add(new Hit(switchX, y + 6, Theme.SWITCH_WIDTH, CONTROL,
                    b -> module.setEnabled(!module.isEnabled())));
        }
        hits.add(new Hit(x, y, width, CARD, b -> {
            if (split) {
                focused = module;
                sideOffset = 0;
            } else if (has) {
                selected = module;
                offset = 0;
            } else {
                module.setEnabled(!module.isEnabled());
            }
        }));
        Shapes.rounded(canvas, x + 5, y + 8, 18, 18, 5, module.isEnabled() ? Theme.ACCENT_SOFT : Theme.CONTROL);
        Picture icon = icon(module.name());
        if (icon != null) {
            canvas.picture(icon, x + 8, y + 11, 12, 12);
        }
        int textX = x + 27;
        int textWidth = switchX - GAP - textX;
        // Nome comprido passa para a segunda linha, como na 1.8.9.
        List<String> name = wrap(canvas, module.name(), textWidth);
        int line = name.size() > 1 ? y + 4 : y + 8;
        for (int i = 0; i < Math.min(2, name.size()); i++) {
            canvas.text(fit(canvas, name.get(i), textWidth), textX, line + i * 9, Theme.TEXT, false);
        }
        canvas.text(shortName(module.category()), textX, name.size() > 1 ? y + 23 : y + 19, Theme.TEXT_MUTED, false);
        if (!module.locked()) {
            pill(canvas, switchX, y + 7, now);
        }
        canvas.fill(x + 7, y + 33, width - 14, 1, MenuBackground.BORDER);
        String bound = module.shortcutCode() == KeySetting.NONE ? "Sem tecla"
                : "Tecla " + core.platform().codeName(module.shortcutCode());
        canvas.text(fit(canvas, bound, width - 62), x + 7, y + 39, Theme.TEXT_MUTED, false);
        String label = has ? "Config" : "";
        canvas.text(label, x + width - 7 - canvas.textWidth(label), y + 39,
                hover && has ? Theme.TEXT : Theme.TEXT_MUTED, false);
    }

    /** Descrição e opções do módulo escolhido. */
    private void drawSide(Canvas canvas, int x, int y, int width, int height, int mouseX, int mouseY) {
        Shapes.rounded(canvas, x, y, width, height, 8, MenuBackground.BORDER);
        Shapes.rounded(canvas, x + 1, y + 1, width - 2, height - 2, 7, Theme.SIDEBAR);
        YinModule module = focused;
        if (module == null) {
            return;
        }
        int inner = width - 2 * PAD;
        String state = module.isEnabled() ? "ON" : "OFF";
        int badge = canvas.textWidth(state) + 8;
        Shapes.rounded(canvas, x + width - PAD - badge, y + PAD, badge, 12, 6,
                module.isEnabled() ? Theme.ACCENT_SOFT : 0x1CFFFFFF);
        canvas.text(state, x + width - PAD - badge + 4, y + PAD + 2,
                module.isEnabled() ? Theme.ACCENT : Theme.TEXT_MUTED, false);
        canvas.text(shortName(module.category()).toUpperCase(java.util.Locale.ROOT), x + PAD, y + PAD, Theme.ACCENT, false);
        canvas.text(fit(canvas, module.name(), inner), x + PAD, y + PAD + 11, Theme.TEXT, false);
        int top = y + PAD + 24;
        for (String line : wrap(canvas, ModuleInfo.of(module.name()), inner)) {
            canvas.text(line, x + PAD, top, Theme.TEXT_MUTED, false);
            top += 10;
        }
        top += 4;
        sideRows = listed(module).size();
        sideVisible = Math.max(1, (y + height - PAD - top + GAP) / ROW);
        sideOffset = Math.max(0, Math.min(sideOffset, sideRows - sideVisible));
        drawSettings(canvas, module, x + PAD, top, inner, sideOffset, sideVisible, mouseX, mouseY);
    }

    static List<String> wrap(Canvas canvas, String text, int width) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && canvas.textWidth(line + " " + word) > width) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    private static final int[] AVATARS = {0xFF6C8CFF, 0xFF9B7BFF, 0xFF4CC3F0, 0xFFF272B6, 0xFFF2B35C,
            0xFF5FD38D, 0xFFD9625C};

    /** Altura de cada passo da rolagem na aba de perfis. */
    private static final int STEP = 20;

    /** Perfis em cartões, como na 1.8.9: prontos em duas colunas, criar e os seus. */
    private void drawProfiles(Canvas canvas, int x, int top, int width, int height, int mouseX, int mouseY) {
        canvas.clip(x, top, width, height);
        int start = top - offset * STEP;
        int y = start;
        canvas.text("Prontos para jogar", x + 1, y, Theme.TEXT_MUTED, false);
        y += 12;
        Preset[] presets = Preset.values();
        int columns = width >= 300 ? 2 : 1;
        int cardWidth = (width - (columns - 1) * GAP) / columns;
        for (int first = 0; first < presets.length; first += columns) {
            int last = Math.min(presets.length, first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, wrap(canvas, presets[i].summary(), cardWidth - 2 * PAD).size());
            }
            int high = 2 * PAD + CONTROL + GAP + lines * 10;
            for (int i = first; i < last; i++) {
                presetCard(canvas, presets[i], x + (i - first) * (cardWidth + GAP), y, cardWidth, high, top, height,
                        mouseX, mouseY);
            }
            y += high + GAP;
        }
        y += PAD - GAP;

        boolean server = core.currentServer() != null;
        int rowsInside = server ? 3 : 2;
        int box = 2 * PAD + rowsInside * CONTROL + (rowsInside - 1) * GAP;
        Shapes.rounded(canvas, x, y, width, box, Theme.RADIUS + 2, Theme.SURFACE);
        int inner = width - 2 * PAD;
        int create = canvas.textWidth("Criar perfil") + 16;
        int field = inner - create - GAP;
        boolean typing = editing == profileName;
        String typed = typing ? profileName.get() + "_" : profileName.get();
        Shapes.rounded(canvas, x + PAD, y + PAD, field, CONTROL, Theme.RADIUS, Theme.CONTROL);
        if (typing) {
            canvas.fill(x + PAD + 2, y + PAD + CONTROL - 1, field - 4, 1, Theme.ACCENT);
        }
        canvas.text(fit(canvas, typed.isEmpty() ? "Nome do novo perfil" : typed, field - 10), x + PAD + 5, y + PAD + 3,
                typed.isEmpty() ? Theme.TEXT_MUTED : Theme.TEXT, false);
        if (visible(y + PAD, top, height)) {
            hits.add(new Hit(x + PAD, y + PAD, field, CONTROL, b -> editing = profileName));
            button(canvas, x + PAD + field + GAP, y + PAD, create, CONTROL, "Criar perfil", true, mouseX, mouseY,
                    b -> profileAction(CREATE));
        }
        int row = y + PAD + CONTROL + GAP;
        int half = (inner - GAP) / 2;
        if (visible(row, top, height)) {
            button(canvas, x + PAD, row, half, CONTROL, "Copiar o atual", !blank, mouseX, mouseY, b -> blank = false);
            button(canvas, x + PAD + half + GAP, row, inner - half - GAP, CONTROL, "Começar do zero", blank, mouseX,
                    mouseY, b -> blank = true);
        }
        row += CONTROL + GAP;
        if (server && visible(row, top, height)) {
            button(canvas, x + PAD, row, inner, CONTROL,
                    core.boundHere() ? "Não usar mais neste servidor" : "Usar sempre neste servidor", false, mouseX,
                    mouseY, b -> core.toggleServerProfile());
        }
        y += box + PAD;

        canvas.text("Seus perfis", x + 1, y, Theme.TEXT_MUTED, false);
        y += 12;
        List<String> names = new ArrayList<>(core.customProfiles());
        names.add(0, YinCore.STANDARD);
        for (String name : names) {
            ownCard(canvas, name, x, y, width, top, height, mouseX, mouseY);
            y += PROFILE_ROW;
            if (name.equals(opened)) {
                y += cardActions(canvas, name, x, y - GAP, width, top, height, mouseX, mouseY);
            }
        }
        y += PAD - GAP;
        canvas.text("Compartilhar", x + 1, y, Theme.TEXT_MUTED, false);
        y += 12;
        if (visible(y, top, height)) {
            button(canvas, x, y, width, CONTROL, "Abrir pasta de perfis", false, mouseX, mouseY,
                    b -> core.platform().openFile(core.sharedDirectory()));
        }
        y += CONTROL + GAP;
        for (String file : core.sharedProfiles()) {
            if (visible(y, top, height)) {
                button(canvas, x, y, width, CONTROL, "Importar " + file, false, mouseX, mouseY, b -> {
                    String made = core.importShared(file);
                    warning = made == null ? "Esse arquivo não pôde ser importado." : "Perfil importado: " + made;
                });
            }
            y += CONTROL + GAP;
        }
        canvas.unclip();
        rows = (y - start + STEP - 1) / STEP;
        visibleRows = Math.max(1, height / STEP);
        clampOffset();
    }

    /** Só o que está por inteiro dentro da lista recebe clique. */
    private static boolean visible(int y, int top, int height) {
        return y >= top && y + CONTROL <= top + height;
    }

    private void useProfile(String name) {
        deleteAsked = false;
        warning = core.useProfile(name) ? "" : "O perfil atual não pôde ser salvo.";
    }

    private void presetCard(Canvas canvas, Preset preset, int x, int y, int width, int height, int top, int shown,
                            int mouseX, int mouseY) {
        boolean active = preset.title().equals(core.profile());
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS + 2, active ? Theme.ACCENT_SOFT : Theme.SURFACE);
        canvas.text(preset.title(), x + PAD, y + PAD + 3, Theme.TEXT, false);
        int button = canvas.textWidth("Em uso") + 16;
        if (visible(y + PAD, top, shown)) {
            button(canvas, x + width - PAD - button, y + PAD, button, CONTROL, active ? "Em uso" : "Jogar", active,
                    mouseX, mouseY, b -> useProfile(preset.title()));
        }
        int line = y + PAD + CONTROL + GAP;
        for (String text : wrap(canvas, preset.summary(), width - 2 * PAD)) {
            canvas.text(text, x + PAD, line, Theme.TEXT_MUTED, false);
            line += 10;
        }
    }

    private void ownCard(Canvas canvas, String name, int x, int y, int width, int top, int shown, int mouseX,
                         int mouseY) {
        boolean active = name.equals(core.profile());
        boolean own = !name.equals(YinCore.STANDARD);
        int high = PROFILE_ROW - GAP;
        boolean inside = visible(y + 3, top, shown);
        Shapes.rounded(canvas, x, y, width, high, Theme.RADIUS + 2, active ? Theme.ACCENT_SOFT : Theme.SURFACE);
        // Avatar com a inicial, na cor do nome, como na 1.8.9.
        int icon = high - 6;
        Shapes.rounded(canvas, x + 4, y + 3, icon, icon, 5,
                AVATARS[Math.floorMod(name.toLowerCase(java.util.Locale.ROOT).hashCode(), AVATARS.length)]);
        String initial = name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        canvas.text(initial, x + 4 + (icon - canvas.textWidth(initial)) / 2, y + 3 + (icon - 8) / 2, 0xFFFFFFFF,
                false);
        int right = x + width - 6;
        String state = active ? "Em uso" : "Usar";
        int use = canvas.textWidth("Em uso") + 14;
        int more = canvas.textWidth("...") + 14;
        right -= more;
        if (inside) {
            button(canvas, right, y + 4, more, CONTROL, "...", name.equals(opened), mouseX, mouseY, b -> {
                opened = name.equals(opened) ? null : name;
                deleteAsked = false;
            });
        }
        right -= use + GAP;
        if (inside) {
            button(canvas, right, y + 4, use, CONTROL, state, active, mouseX, mouseY, b -> useProfile(name));
        }
        int textX = x + icon + 12;
        int room = right - GAP - textX;
        canvas.text(fit(canvas, name, room), textX, y + 3, active ? Theme.ACCENT : Theme.TEXT, false);
        canvas.text(fit(canvas, own ? "Perfil criado por você." : "Os seus módulos e posições.", room), textX, y + 13,
                Theme.TEXT_MUTED, false);
    }

    /** Ações do cartão aberto; renomear e excluir só valem para os seus, e passam a usá-lo antes. */
    private int cardActions(Canvas canvas, String name, int x, int y, int width, int top, int shown, int mouseX,
                            int mouseY) {
        boolean own = !name.equals(YinCore.STANDARD);
        List<String> labels = new ArrayList<>(java.util.Arrays.asList("Duplicar", "Exportar"));
        if (own) {
            labels.add("Renomear");
            labels.add(deleteAsked ? "Confirmar" : "Excluir");
        }
        int each = (width - (labels.size() - 1) * GAP) / labels.size();
        if (visible(y, top, shown)) {
            for (int i = 0; i < labels.size(); i++) {
                String label = labels.get(i);
                button(canvas, x + i * (each + GAP), y, each, CONTROL, label, false, mouseX, mouseY,
                        b -> cardAction(name, label));
            }
        }
        return CONTROL + GAP;
    }

    private void cardAction(String name, String label) {
        editing = null;
        warning = "";
        if (label.equals("Duplicar")) {
            warning = core.duplicate(name) ? "" : "O perfil não pôde ser duplicado.";
        } else if (label.equals("Exportar")) {
            String file = core.share(name);
            warning = file == null ? "O perfil não pôde ser exportado." : "Exportado: " + file;
        } else if (label.equals("Excluir")) {
            deleteAsked = true;
        } else if (core.useProfile(name)) {
            profileAction(label.equals("Renomear") ? RENAME : CONFIRM);
            opened = null;
        }
    }

    private void profileAction(String action) {
        boolean confirmed = action.equals(CONFIRM);
        deleteAsked = action.equals(DELETE);
        editing = null;
        warning = "";
        if (action.equals(CREATE) || action.equals(RENAME)) {
            boolean done = action.equals(CREATE) ? core.createProfile(profileName.get(), blank)
                    : core.renameProfile(profileName.get());
            if (done) {
                profileName.set("");
            } else {
                warning = "Digite um nome que nenhum perfil use.";
                editing = profileName;
            }
        } else if (confirmed) {
            warning = core.deleteProfile() ? "" : "O perfil não pôde ser excluído.";
        }
    }

    private void drawSettings(Canvas canvas, YinModule module, int x, int top, int width, int from, int visible,
                              int mouseX, int mouseY) {
        List<Setting<?>> settings = listed(module);
        for (int i = from; i < settings.size() && i < from + visible; i++) {
            Setting<?> setting = settings.get(i);
            int y = top + (i - from) * ROW;
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + ROW - 4;
            Shapes.rounded(canvas, x, y, width, ROW - 4, Theme.RADIUS, hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
            int right = x + width - 6;
            if (setting == editing) {
                // Enquanto se digita, a linha inteira mostra o fim do texto.
                String typed = editing.get() + "_";
                while (typed.length() > 1 && canvas.textWidth(typed) > width - 12) {
                    typed = typed.substring(1);
                }
                canvas.fill(x + 4, y + ROW - 6, width - 8, 1, Theme.ACCENT);
                canvas.text(typed, x + 6, y + 10, Theme.TEXT, false);
                hits.add(new Hit(x, y, width, ROW - 4, b -> editing = (StringSetting) setting));
                continue;
            }
            // O nome usa o que o valor não ocupa, para não cortar à toa.
            int taken = setting instanceof BooleanSetting ? 40 : setting instanceof NumberSetting ? 96
                    : setting instanceof ColorSetting ? 60
                    : setting instanceof ModeSetting ? canvas.textWidth(((ModeSetting) setting).get()) + 24 : 96;
            canvas.text(fit(canvas, isShortcut(setting) ? "Atalho" : setting.getName(), width - Math.min(taken, 110)),
                    x + 8, y + 10, Theme.TEXT, false);
            if (setting instanceof BooleanSetting) {
                BooleanSetting flag = (BooleanSetting) setting;
                pill(canvas, right - Theme.SWITCH_WIDTH, y + 8, Motion.progress(flag, flag.get()));
                hits.add(new Hit(x, y, width, ROW - 4, b -> flag.toggle()));
            } else if (setting instanceof ModeSetting) {
                ModeSetting mode = (ModeSetting) setting;
                String value = fit(canvas, mode.get(), 84);
                chip(canvas, value, right, y);
                hits.add(new Hit(x, y, width, ROW - 4, b -> mode.cycle()));
            } else if (setting instanceof NumberSetting) {
                NumberSetting number = (NumberSetting) setting;
                int track = Math.min(60, width / 3);
                int trackX = right - track - 4;
                String value = format(number.get());
                canvas.text(value, trackX - 6 - canvas.textWidth(value), y + 10, Theme.TEXT, false);
                double fraction = (number.get() - number.getMin()) / Math.max(1.0E-9, number.getMax() - number.getMin());
                int filled = (int) Math.round(track * fraction);
                Shapes.rounded(canvas, trackX, y + 12, track, 4, 2, Theme.CONTROL_HOVER);
                Shapes.rounded(canvas, trackX, y + 12, Math.max(2, filled), 4, 2, Theme.ACCENT);
                Shapes.circle(canvas, trackX + filled, y + 14, 4, Theme.TEXT);
                hits.add(new Hit(trackX - 4, y, track + 8, ROW - 4, button -> {
                    sliding = number;
                    slideX = trackX;
                    slideWidth = track;
                    slide(pressedX);
                }));
            } else if (setting instanceof StringSetting) {
                StringSetting text = (StringSetting) setting;
                String value = fit(canvas, text.get().isEmpty() ? "(vazio)" : text.get(), 96);
                canvas.text(value, right - canvas.textWidth(value), y + 10, Theme.ACCENT, false);
                hits.add(new Hit(x, y, width, ROW - 4, b -> editing = text));
            } else if (setting instanceof KeySetting) {
                KeySetting key = (KeySetting) setting;
                String value = key == capturing ? "Aperte..." : key.get() == KeySetting.NONE ? "Nenhuma"
                        : core.platform().codeName(key.get());
                value = fit(canvas, value, 96);
                chip(canvas, value, right, y);
                hits.add(new Hit(x, y, width, ROW - 4, b -> capturing = key));
            } else if (setting instanceof ColorSetting) {
                ColorSetting color = (ColorSetting) setting;
                Shapes.rounded(canvas, right - 24, y + 8, 24, 12, 3, 0xFF000000 | color.current());
                if (color.isRainbow()) {
                    canvas.text("RGB", right - 48, y + 10, Theme.TEXT_MUTED, false);
                }
                hits.add(new Hit(x, y, width, ROW - 4, b -> nextColor(color, b)));
            }
        }
    }

    /** O valor num botão, como na 1.8.9. */
    private static void chip(Canvas canvas, String value, int right, int y) {
        int wide = Math.max(24, canvas.textWidth(value) + 14);
        Shapes.rounded(canvas, right - wide, y + 7, wide, CONTROL, Theme.RADIUS, Theme.CONTROL);
        canvas.text(value, right - (wide + canvas.textWidth(value)) / 2, y + 10, Theme.TEXT, false);
    }

    private void slide(int mouseX) {
        double fraction = Math.max(0, Math.min(1, (mouseX - slideX) / (double) slideWidth));
        sliding.set(sliding.getMin() + fraction * (sliding.getMax() - sliding.getMin()));
    }

    @Override
    public void drag(int rawX, int rawY) {
        if (sliding != null) {
            slide(Math.round(rawX / factor));
        }
    }

    @Override
    public void release() {
        sliding = null;
    }

    /** Módulo cujo "Restaurar" espera o segundo clique. */
    private YinModule confirmingReset;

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
        Shapes.circle(canvas, x + 6 + (Theme.SWITCH_WIDTH - 12) * amount, y + 6, 4,
                Shapes.mix(Theme.TEXT, Theme.ON_ACCENT, amount));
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
        pressedX = mouseX;
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                hit.action.accept(button);
                return;
            }
        }
    }

    @Override
    public boolean key(int code, Key kind) {
        // O Shift direito fecha, como abre; ao digitar ou escolher uma tecla ele é do campo.
        if (editing == null && capturing == null && core.platform().inWorld() && core.platform().menuKeyDown()) {
            core.platform().open(null);
            return true;
        }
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
        if (mouseX / factor >= sideLeft) {
            sideOffset = Math.max(0, Math.min(sideOffset - direction, sideRows - sideVisible));
            return;
        }
        offset -= direction;
        clampOffset();
    }

    @Override
    public void closed() {
        core.flush();
    }
}
