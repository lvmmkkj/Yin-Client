package com.yinclient.ui.hud;

import com.yinclient.core.ClientCore;
import com.yinclient.module.Module;
import com.yinclient.module.ModuleManager;
import com.yinclient.module.hud.HudArranger;
import com.yinclient.module.hud.HudModule;
import com.yinclient.module.hud.HudPreview;
import com.yinclient.profile.ProfileManager;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.Motion;
import com.yinclient.ui.clickgui.ClickGuiScreen;
import com.yinclient.ui.menu.MenuBackground;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.ui.widget.SettingsView;
import com.google.gson.JsonElement;
import com.yinclient.setting.Setting;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Posiciona os elementos de HUD. Selecionar um mostra só uma barra pequena junto dele; o
 * painel completo abre em "Opções" ou com o botão direito. A lista de elementos liga,
 * desliga e seleciona sem sair do editor. Fora de um mundo os elementos mostram dados de
 * exemplo sobre o fundo dos menus.
 */
public class HudEditorScreen extends GuiScreen implements HudPreview {

    private static final int MARGIN = 4;
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 220;
    private static final long SLIDE_MILLIS = 150;
    private static final int SLIDE = 14;
    private static final int BAR_NAME = 96;
    private static final String[] TABS = {"Opções", "Visual", "Posição"};
    private static final SettingsView.Section[] SECTIONS = {SettingsView.Section.OPTIONS,
            SettingsView.Section.STYLE, SettingsView.Section.PLACEMENT};
    private static final String[] ANCHORS = {"Topo esq.", "Topo", "Topo dir.", "Esquerda", "Centro", "Direita",
            "Base esq.", "Base", "Base dir."};
    private static final int SCROLL_STEP = 24;
    private static final int HANDLE_WIDTH = 3;
    private static final int HANDLE_HEIGHT = 10;

    private final ModuleManager modules;
    private final ProfileManager profiles;
    /** Tela de onde o menu foi aberto, ou {@code null} no jogo. */
    private final GuiScreen parent;
    private final Focus focus = new Focus();
    /** Elementos que não puderam ser desenhados fora de um mundo. */
    private final Set<HudModule> unavailable = new HashSet<HudModule>();

    private Canvas canvas;
    private HudModule selected;
    private SettingsView panel;
    private HudModule dragged;
    /** Elemento cuja largura está sendo puxada pela alça da direita. */
    private HudModule resized;
    private int grabX;
    private int grabY;
    private boolean panelOnRight = true;
    private int scroll;
    private int maxScroll;
    /** Pixels reais por unidade do painel, que é menor que os elementos do jogo. */
    private int panelScale = 1;
    /** Altura do conteúdo no quadro anterior, para o painel não sobrar. */
    private int contentUsed = PANEL_HEIGHT;
    private int guideX = Snap.NONE;
    private int guideY = Snap.NONE;
    /** Segundo clique confirma, pois a cópia substitui o visual dos outros. */
    private boolean confirmCopy;
    private boolean confirmReset;
    private static final int UNDO_LIMIT = 50;
    /** Estados anteriores dos elementos, para o Ctrl+Z; {@code current} é o último registrado. */
    private final Deque<List<Object>> undo = new ArrayDeque<List<Object>>();
    private List<Object> current;
    private boolean listing;
    /** Grade de apoio do editor, lembrada enquanto o jogo está aberto. */
    private static boolean grid = true;
    /** Painel completo do elemento selecionado. */
    private boolean options;
    private long optionsAt;
    /** Aba aberta do inspetor, mantida ao trocar de elemento. */
    private int tab;

    public HudEditorScreen(ModuleManager modules, ProfileManager profiles, GuiScreen parent) {
        this.parent = parent;
        this.modules = modules;
        this.profiles = profiles;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
        if (current == null) {
            current = snapshot();
        }
    }

    /** Ligado e valores de cada elemento, na ordem de {@link #elements()}. */
    private List<Object> snapshot() {
        List<Object> state = new ArrayList<Object>();
        for (HudModule element : elements()) {
            state.add(element.isEnabled());
            for (Setting<?> setting : element.getSettings()) {
                state.add(setting.toJson());
            }
        }
        return state;
    }

    private void record() {
        List<Object> now = snapshot();
        if (!now.equals(current)) {
            undo.push(current);
            if (undo.size() > UNDO_LIMIT) {
                undo.removeLast();
            }
            current = now;
        }
    }

    private void undo() {
        record();
        if (undo.isEmpty()) {
            return;
        }
        current = undo.pop();
        int i = 0;
        for (HudModule element : elements()) {
            element.setEnabled((Boolean) current.get(i++));
            for (Setting<?> setting : element.getSettings()) {
                setting.fromJson((JsonElement) current.get(i++));
            }
        }
        placePanel();
    }

    /** Um arrasto inteiro vira um passo só: nada é registrado com o botão apertado. */
    @Override
    public void updateScreen() {
        if (!Mouse.isButtonDown(0)) {
            record();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        focus.clear();
        dragged = null;
        resized = null;
        profiles.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private List<HudModule> elements() {
        List<HudModule> result = new ArrayList<HudModule>();
        for (Module module : modules.getModules()) {
            if (module instanceof HudModule && module.isVisible()) {
                result.add((HudModule) module);
            }
        }
        return result;
    }

    /** Ativos e o selecionado, que fica por cima dos demais. */
    private List<HudModule> shown() {
        List<HudModule> result = new ArrayList<HudModule>();
        for (HudModule element : elements()) {
            if (element.isEnabled() && element != selected) {
                result.add(element);
            }
        }
        if (selected != null) {
            result.add(selected);
        }
        return result;
    }

    private HudModule elementAt(int mouseX, int mouseY) {
        List<HudModule> list = shown();
        for (int i = list.size() - 1; i >= 0; i--) {
            HudModule element = list.get(i);
            int x = element.getX(width);
            int y = element.getY(height);
            if (mouseX >= x && mouseX < x + element.getWidth() && mouseY >= y && mouseY < y + element.getHeight()) {
                return element;
            }
        }
        return null;
    }

    private void select(HudModule element) {
        if (selected != element) {
            selected = element;
            scroll = 0;
            focus.clear();
            options = false;
            panel = element == null ? null : new SettingsView(element, () -> options = false);
            if (panel != null) {
                panel.setSection(SECTIONS[tab]);
                listing = false;
            }
            confirmCopy = false;
            confirmReset = false;
            contentUsed = PANEL_HEIGHT;
        }
        placePanel();
    }

    private void placePanel() {
        if (selected != null) {
            panelOnRight = selected.getX(width) + selected.getWidth() / 2 < width / 2;
        }
    }

    private int panelScreenWidth() {
        return mc.displayWidth / panelScale;
    }

    private int panelScreenHeight() {
        return mc.displayHeight / panelScale;
    }

    private int panelWidth() {
        return Math.min(PANEL_WIDTH, panelScreenWidth() * 45 / 100);
    }

    private int panelHeight() {
        return Math.min(Math.min(PANEL_HEIGHT, panelScreenHeight() - 2 * MARGIN),
                contentUsed + 2 * Theme.PADDING);
    }

    private int panelX() {
        float left = 1 - Math.min(1, (System.currentTimeMillis() - optionsAt) / (float) SLIDE_MILLIS);
        int slide = Motion.isEnabled() ? Math.round(SLIDE * left * left) : 0;
        return panelOnRight ? panelScreenWidth() - panelWidth() - MARGIN + slide : MARGIN - slide;
    }

    private void openOptions() {
        if (!options) {
            options = true;
            optionsAt = System.currentTimeMillis();
            scroll = 0;
            contentUsed = PANEL_HEIGHT;
            placePanel();
        }
    }

    private int panelY() {
        return (panelScreenHeight() - panelHeight()) / 2;
    }

    private int panelMouseX(int rawX) {
        return rawX / panelScale;
    }

    private int panelMouseY(int rawY) {
        return (mc.displayHeight - rawY - 1) / panelScale;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        panelScale = MenuScale.of(gameScale, mc.displayHeight);
        guideX = Snap.NONE;
        guideY = Snap.NONE;
        if (dragged != null) {
            if (Mouse.isButtonDown(0)) {
                drag(mouseX - grabX, mouseY - grabY);
            } else {
                dragged = null;
                placePanel();
            }
        }
        if (resized != null) {
            if (Mouse.isButtonDown(0)) {
                resized.resizeTo(mouseX - resized.getX(width), width, height);
            } else {
                resized = null;
                placePanel();
            }
        }
        if (focus.drag != null) {
            if (Mouse.isButtonDown(0)) {
                focus.drag.accept(panelMouseX(Mouse.getX()));
            } else {
                focus.drag = null;
            }
        }

        canvas.begin(panelMouseX(Mouse.getX()), panelMouseY(Mouse.getY()));
        if (mc.theWorld == null) {
            MenuBackground.draw(width + 1, height + 1);
        } else {
            RenderUtils.rect(0, 0, width, height, Theme.OVERLAY);
        }

        if (grid) {
            for (int line = 16; line < width; line += 16) {
                RenderUtils.rect(line, 0, 1, height, 0x1CFFFFFF);
            }
            for (int line = 16; line < height; line += 16) {
                RenderUtils.rect(0, line, width, 1, 0x1CFFFFFF);
            }
        }

        if (guideX != Snap.NONE) {
            RenderUtils.rect(Math.min(guideX, width - 1), 0, 1, height, Motion.fade(Theme.ACCENT, 0.45F));
        }
        if (guideY != Snap.NONE) {
            RenderUtils.rect(0, Math.min(guideY, height - 1), width, 1, Motion.fade(Theme.ACCENT, 0.45F));
        }

        HudModule hovered = elementAt(mouseX, mouseY);
        for (HudModule element : shown()) {
            if (unavailable.contains(element)) {
                continue;
            }
            try {
                element.draw(width, height);
            } catch (RuntimeException e) {
                LogManager.getLogger("YinClient").error("Falha ao desenhar " + element.getName(), e);
                // Sem um mundo a falha pode ser só da prévia: o módulo continua ligado.
                if (mc.theWorld == null) {
                    unavailable.add(element);
                    continue;
                }
                element.setEnabled(false);
                selected = null;
                break;
            }
            int x = element.getX(width);
            int y = element.getY(height);
            if (!element.isEnabled()) {
                RenderUtils.rect(x, y, element.getWidth(), element.getHeight(), 0x90000000);
            }
            RenderUtils.border(x - 1, y - 1, element.getWidth() + 2, element.getHeight() + 2,
                    element == selected ? Theme.ACCENT : element == hovered ? Theme.TEXT_MUTED : Theme.BORDER);
        }
        if (selected != null && selected.getWidth() > 0) {
            RenderUtils.roundedRect(handleX(), handleY(), HANDLE_WIDTH, HANDLE_HEIGHT, 1, Theme.ACCENT);
        }
        // Um único rótulo por vez, para nomes não invadirem elementos vizinhos.
        HudModule labelled = dragged != null ? dragged : hovered != null ? hovered : selected;
        // A barra do selecionado já mostra o nome dele.
        if (labelled != null && !(labelled == selected && dragged == null && !options)) {
            label(labelled);
        }

        if (dragged != null && ClientCore.getInstance().getAppearance().snapDistance() > 0) {
            String hint = freeMovement() ? "Movimento livre" : "Segure Ctrl para mover sem alinhar";
            int hintWidth = fontRendererObj.getStringWidth(hint) + 10;
            // No lado oposto ao elemento, para não cobri-lo.
            int hintY = dragged.getY(height) > height / 2 ? 4 : height - 18;
            RenderUtils.roundedRect((width - hintWidth) / 2, hintY, hintWidth, 14, 4, 0xE0000000 | Theme.PANEL);
            fontRendererObj.drawString(hint, (width - hintWidth) / 2 + 5, hintY + 3, Theme.TEXT_MUTED);
        }

        if (dragged == null && resized == null) {
            float factor = panelScale / (float) gameScale;
            GlStateManager.pushMatrix();
            GlStateManager.scale(factor, factor, 1.0F);
            drawToolbar();
            if (panelOpen()) {
                drawPanel();
            } else if (selected != null) {
                drawQuickBar(selected, gameScale);
            }
            GlStateManager.popMatrix();
        }
    }

    private boolean panelOpen() {
        return listing || options && selected != null;
    }

    /** Controles mais usados, ao lado do elemento e sem cobrir a tela. */
    private void drawQuickBar(HudModule element, int gameScale) {
        String name = fontRendererObj.getStringWidth(element.getName()) <= BAR_NAME ? element.getName()
                : fontRendererObj.trimStringToWidth(element.getName(), BAR_NAME - 8) + "..";
        String size = element.scalePercent() + "%";
        int nameWidth = fontRendererObj.getStringWidth(name);
        int sizeWidth = fontRendererObj.getStringWidth("300%");
        int step = Theme.CONTROL_HEIGHT;
        int more = canvas.buttonWidth("Opções");
        int barWidth = nameWidth + sizeWidth + 3 * step + more + Theme.SWITCH_WIDTH + 8 * Theme.GAP + 4;
        int barHeight = Theme.CONTROL_HEIGHT + 2 * Theme.GAP;
        float factor = gameScale / (float) panelScale;
        int center = Math.round((element.getX(width) + element.getWidth() / 2.0F) * factor);
        int below = Math.round((element.getY(height) + element.getHeight()) * factor) + 6;
        int above = Math.round(element.getY(height) * factor) - barHeight - 6;
        int x = Math.max(2, Math.min(center - barWidth / 2, panelScreenWidth() - barWidth - 2));
        int y = below + barHeight <= panelScreenHeight() - 2 ? below : Math.max(2, above);

        RenderUtils.roundedRect(x, y, barWidth, barHeight, Theme.RADIUS + 3, 0xF2000000 | Theme.PANEL);
        canvas.area(x, y, barWidth, barHeight, (mx, b) -> {
        });
        int at = x + Theme.GAP + 3;
        int top = y + Theme.GAP;
        fontRendererObj.drawString(name, at, top + 3, element.isEnabled() ? Theme.TEXT : Theme.TEXT_MUTED);
        at += nameWidth + 2 * Theme.GAP;
        canvas.button(at, top, step, "-", false, (mx, b) -> element.adjustScale(-1));
        at += step + Theme.GAP;
        fontRendererObj.drawString(size, at + (sizeWidth - fontRendererObj.getStringWidth(size)) / 2, top + 3,
                Theme.TEXT_MUTED);
        at += sizeWidth + Theme.GAP;
        canvas.button(at, top, step, "+", false, (mx, b) -> element.adjustScale(1));
        at += step + Theme.GAP;
        canvas.toggle(at, top, element, element.isEnabled(), (mx, b) -> element.toggle());
        at += Theme.SWITCH_WIDTH + Theme.GAP;
        canvas.button(at, top, more, "Opções", false, (mx, b) -> openOptions());
        at += more + Theme.GAP;
        canvas.button(at, top, step, "x", false, (mx, b) -> select(null));
    }

    /** Barra de ferramentas na base da tela, como no protótipo. */
    private void drawToolbar() {
        Appearance appearance = ClientCore.getInstance().getAppearance();
        String snapping = "Alinhar: " + appearance.snapName();
        int list = canvas.buttonWidth("Elementos");
        int snap = canvas.buttonWidth(snapping);
        int menu = canvas.buttonWidth("Voltar ao menu");
        int tidy = canvas.buttonWidth("Organizar");
        int lines = canvas.buttonWidth("Grade");
        int mods = canvas.buttonWidth("Mods");
        int back = canvas.buttonWidth("Desfazer");
        int width = list + lines + snap + tidy + mods + menu + back + 8 * Theme.GAP;
        int x = (panelScreenWidth() - width) / 2;
        if (panelOpen()) {
            // Com o painel aberto, a barra se centraliza no espaço que sobra.
            int free = panelScreenWidth() - panelWidth() - 2 * MARGIN;
            x = Math.max(MARGIN, (free - width) / 2) + (panelOnRight ? 0 : panelWidth() + 2 * MARGIN);
            x = Math.min(x, panelScreenWidth() - width - MARGIN);
        }
        int y = panelScreenHeight() - Theme.CONTROL_HEIGHT - 2 * Theme.GAP - 6;
        // Com um elemento atrás da barra, ela passa para o alto.
        if (covers(x, y, width)) {
            y = 6;
        }
        RenderUtils.roundedRect(x, y, width, Theme.CONTROL_HEIGHT + 2 * Theme.GAP, Theme.RADIUS + 4,
                0xF0000000 | Theme.PANEL & 0x00FFFFFF);
        RenderUtils.roundedBorder(x, y, width, Theme.CONTROL_HEIGHT + 2 * Theme.GAP, Theme.RADIUS + 4, 0x1CFFFFFF);
        // "Grade" e "Mods" ficam no fim, depois do botão de voltar.
        int gridX = x + 5 * Theme.GAP + list + snap + tidy + menu;
        canvas.button(gridX, y + Theme.GAP, lines, "Grade", grid, (mx, b) -> grid = !grid);
        canvas.button(gridX + lines + Theme.GAP, y + Theme.GAP, mods, "Mods", false,
                (mx, b) -> mc.displayGuiScreen(new ClickGuiScreen(modules, profiles, parent)));
        canvas.button(gridX + lines + mods + 2 * Theme.GAP, y + Theme.GAP, back, "Desfazer", false,
                (mx, b) -> undo());
        canvas.button(x + Theme.GAP, y + Theme.GAP, list, "Elementos", listing && selected == null, (mx, b) -> {
            boolean open = selected != null || !listing;
            select(null);
            listing = open;
            scroll = 0;
            contentUsed = PANEL_HEIGHT;
        });
        canvas.button(x + 2 * Theme.GAP + list, y + Theme.GAP, snap, snapping, false,
                (mx, b) -> appearance.cycleSnap());
        canvas.button(x + 3 * Theme.GAP + list + snap, y + Theme.GAP, tidy, "Organizar", false,
                (mx, b) -> tidy());
        canvas.button(x + 4 * Theme.GAP + list + snap + tidy, y + Theme.GAP, menu, "Voltar ao menu", false,
                (mx, b) -> openMenu());
    }

    /** Se algum elemento fica sob a barra quando ela está embaixo (medidas em unidades do painel). */
    private boolean covers(int left, int top, int barWidth) {
        float factor = panelScale / (float) new ScaledResolution(mc).getScaleFactor();
        for (HudModule element : shown()) {
            int x = element.getX(width);
            if (element.getWidth() > 0 && element.getY(height) + element.getHeight() > top * factor
                    && x < (left + barWidth) * factor && x + element.getWidth() > left * factor) {
                return true;
            }
        }
        return false;
    }

    /** Distribui os elementos ligados, com a escala adequada ao tamanho desta tela. */
    private void tidy() {
        HudArranger.arrange(modules.getModules(), width, height);
    }

    private static boolean freeMovement() {
        return isShiftKeyDown() || isCtrlKeyDown() || isAltKeyDown();
    }

    /** Move o elemento, encaixando nas linhas próximas; com Shift, Ctrl ou Alt o movimento é livre. */
    private void drag(int x, int y) {
        int reach = ClientCore.getInstance().getAppearance().snapDistance();
        if (reach > 0 && !freeMovement()) {
            List<int[]> columns = new ArrayList<int[]>();
            List<int[]> lines = new ArrayList<int[]>();
            for (HudModule other : shown()) {
                if (other != dragged && other.getWidth() > 0 && other.getHeight() > 0) {
                    columns.add(new int[]{other.getX(width), other.getWidth()});
                    lines.add(new int[]{other.getY(height), other.getHeight()});
                }
            }
            Snap.Result horizontal = Snap.axis(x, dragged.getWidth(), width, columns, reach);
            Snap.Result vertical = Snap.axis(y, dragged.getHeight(), height, lines, reach);
            x = horizontal.position;
            y = vertical.position;
            guideX = horizontal.line;
            guideY = vertical.line;
        }
        dragged.moveTo(x, y, width, height);
    }

    private void copyStyle(HudModule source) {
        if (!confirmCopy) {
            confirmCopy = true;
            return;
        }
        confirmCopy = false;
        for (HudModule other : elements()) {
            if (other != source) {
                source.copyStyleTo(other);
            }
        }
    }

    private int handleX() {
        return Math.min(width - HANDLE_WIDTH, selected.getX(width) + selected.getWidth() + 1);
    }

    private int handleY() {
        return selected.getY(height) + (selected.getHeight() - HANDLE_HEIGHT) / 2;
    }

    private boolean onHandle(int mouseX, int mouseY) {
        return selected != null && selected.getWidth() > 0 && mouseX >= handleX() - 2
                && mouseX < handleX() + HANDLE_WIDTH + 2 && mouseY >= handleY() - 2
                && mouseY < handleY() + HANDLE_HEIGHT + 2;
    }

    private void label(HudModule element) {
        String text = element.isEnabled() ? element.getName() : element.getName() + " (OFF)";
        int labelWidth = fontRendererObj.getStringWidth(text) + 6;
        int x = Math.max(0, Math.min(element.getX(width), width - labelWidth));
        int above = element.getY(height) - Canvas.LINE - 4;
        int y = above >= 0 ? above : Math.min(height - Canvas.LINE - 2, element.getY(height) + element.getHeight() + 2);
        RenderUtils.roundedRect(x, y, labelWidth, Canvas.LINE + 2, 3, Theme.PANEL);
        fontRendererObj.drawString(text, x + 3, y + 2, Theme.TEXT);
    }

    private void drawPanel() {
        int panelWidth = panelWidth();
        int x = panelX();
        int y = panelY();
        int panelHeight = panelHeight();
        // Opaco, para os elementos atrás não atravessarem o texto.
        RenderUtils.roundedRect(x, y, panelWidth, panelHeight, Theme.PANEL_RADIUS, 0xFF000000 | Theme.PANEL);
        RenderUtils.roundedBorder(x, y, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.BORDER);
        canvas.area(x, y, panelWidth, panelHeight, (mx, b) -> {
        });

        int innerX = x + Theme.PADDING;
        int innerY = y + Theme.PADDING;
        int innerWidth = panelWidth - 2 * Theme.PADDING;
        int innerHeight = panelHeight - 2 * Theme.PADDING;
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        HudModule element = selected;
        int used;
        canvas.clip(innerY, innerY + innerHeight);
        try (Scissor ignored = new Scissor(innerX, innerY, innerWidth, innerHeight, panelScale)) {
            int top = innerY - scroll;
            used = element == null ? drawList(innerX, top, innerWidth) : drawInspector(element, innerX, top, innerWidth);
        }
        canvas.unclip();
        maxScroll = Math.max(0, used - innerHeight);
        contentUsed = used;
    }

    private int drawList(int x, int y, int width) {
        fontRendererObj.drawString("Elementos do HUD", x, y + 2, Theme.TEXT);
        int used = Canvas.LINE + Theme.PADDING;
        int rowHeight = Theme.CONTROL_HEIGHT + 2 * Theme.GAP;
        for (HudModule element : elements()) {
            int textWidth = width - Theme.SWITCH_WIDTH - 3 * Theme.PADDING;
            int textHeight = canvas.wrap(element.getName(), textWidth).size() * Canvas.LINE;
            int height = Math.max(rowHeight, textHeight + 2 * Theme.GAP);
            int rowY = y + used;
            RenderUtils.roundedRect(x, rowY, width, height, Theme.RADIUS,
                    canvas.hovered(x, rowY, width, height) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            canvas.text(element.getName(), x + Theme.PADDING, rowY + (height - textHeight) / 2 + 1, textWidth,
                    element.isEnabled() ? Theme.TEXT : Theme.TEXT_MUTED);
            canvas.area(x, rowY, width, height, (mx, b) -> {
                select(element);
                openOptions();
            });
            canvas.toggle(x + width - Theme.PADDING - Theme.SWITCH_WIDTH, rowY + (height - Theme.CONTROL_HEIGHT) / 2,
                    element, element.isEnabled(), (mx, b) -> element.toggle());
            used += height + Theme.GAP;
        }
        return used - Theme.GAP;
    }

    private int drawInspector(HudModule element, int x, int y, int width) {
        int tabWidth = (width - (TABS.length - 1) * Theme.GAP) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            canvas.button(x + i * (tabWidth + Theme.GAP), y, tabWidth, TABS[i], tab == i, (mx, b) -> {
                tab = index;
                scroll = 0;
                focus.clear();
                panel.setSection(SECTIONS[index]);
            });
        }
        int used = Theme.CONTROL_HEIGHT + Theme.PADDING;
        used += panel.draw(canvas, x, y + used, width) + Theme.PADDING;
        if (SECTIONS[tab] == SettingsView.Section.PLACEMENT) {
            used += drawAnchors(element, x, y + used, width) + Theme.PADDING;
        }
        canvas.button(x, y + used, width, confirmReset ? "Confirmar redefinição" : "Redefinir aparência e posição",
                confirmReset, (mx, b) -> {
                    if (confirmReset) {
                        element.resetSettings();
                    }
                    confirmReset = !confirmReset;
                });
        used += Theme.CONTROL_HEIGHT + Theme.GAP;
        canvas.button(x, y + used, width, confirmCopy ? "Confirmar cópia" : "Copiar visual para todos", confirmCopy,
                (mx, b) -> copyStyle(element));
        return used + Theme.CONTROL_HEIGHT;
    }

    /** Nove posições prontas, calculadas pelo tamanho atual da tela. */
    private int drawAnchors(HudModule element, int x, int y, int width) {
        fontRendererObj.drawString("Posições prontas", x, y, Theme.TEXT_MUTED);
        int top = y + Canvas.LINE + Theme.GAP;
        int cell = (width - 2 * Theme.GAP) / 3;
        for (int i = 0; i < ANCHORS.length; i++) {
            int column = i % 3;
            int row = i / 3;
            canvas.button(x + column * (cell + Theme.GAP), top + row * (Theme.CONTROL_HEIGHT + Theme.GAP), cell,
                    ANCHORS[i], false, (mx, b) -> anchor(element, column, row));
        }
        return Canvas.LINE + Theme.GAP + 3 * Theme.CONTROL_HEIGHT + 2 * Theme.GAP;
    }

    private void anchor(HudModule element, int column, int row) {
        int edge = 2;
        int targetX = column == 0 ? edge : column == 1 ? (width - element.getWidth()) / 2
                : width - element.getWidth() - edge;
        int targetY = row == 0 ? edge : row == 1 ? (height - element.getHeight()) / 2
                : height - element.getHeight() - edge;
        element.moveTo(targetX, targetY, width, height);
    }

    private void openMenu() {
        mc.displayGuiScreen(new ClickGuiScreen(modules, profiles, parent));
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        focus.clear();
        if (canvas.click(panelMouseX(Mouse.getEventX()), panelMouseY(Mouse.getEventY()), button)) {
            return;
        }
        if (button == 0 && onHandle(mouseX, mouseY)) {
            resized = selected;
            return;
        }
        HudModule element = elementAt(mouseX, mouseY);
        select(element);
        if (element != null && button == 1) {
            openOptions();
        }
        if (element != null && button == 0) {
            dragged = element;
            grabX = mouseX - element.getX(width);
            grabY = mouseY - element.getY(height);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        focus.drag = null;
        if (dragged != null || resized != null) {
            resized = null;
            dragged = null;
            placePanel();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Integer.signum(Mouse.getEventDWheel());
        if (wheel == 0) {
            return;
        }
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        int overX = panelMouseX(Mouse.getEventX());
        int overY = panelMouseY(Mouse.getEventY());
        if (panelOpen() && overX >= panelX() && overX < panelX() + panelWidth()
                && overY >= panelY() && overY < panelY() + panelHeight()) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - wheel * SCROLL_STEP));
            return;
        }
        HudModule element = elementAt(mouseX, mouseY);
        if (element != null) {
            if (isShiftKeyDown()) {
                element.adjustWidth(wheel);
            } else {
                element.adjustScale(wheel);
            }
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (focus.capturing != null) {
            if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_DELETE || key == Keyboard.KEY_BACK) {
                focus.capturing.set(KeybindSetting.NONE);
            } else if (key != menuKey() && key != Keyboard.KEY_NONE) {
                focus.capturing.set(key);
            }
            focus.capturing = null;
        } else if (key == menuKey()) {
            if (!Keyboard.isRepeatEvent()) {
                mc.displayGuiScreen(mc.theWorld == null ? parent : null);
            }
        } else if (key == Keyboard.KEY_ESCAPE) {
            if (options && selected != null) {
                options = false;
            } else if (panelOpen() || selected != null) {
                select(null);
                listing = false;
            } else {
                openMenu();
            }
        } else if (focus.input != null) {
            focus.input.keyTyped(character, key);
        } else if (key == Keyboard.KEY_Z && isCtrlKeyDown()) {
            undo();
        } else if (selected != null) {
            nudge(key);
        }
    }

    private static int menuKey() {
        return ClientCore.getInstance().getAppearance().menuKey();
    }

    private void nudge(int key) {
        int distance = isShiftKeyDown() ? 10 : 1;
        int dx = key == Keyboard.KEY_LEFT ? -distance : key == Keyboard.KEY_RIGHT ? distance : 0;
        int dy = key == Keyboard.KEY_UP ? -distance : key == Keyboard.KEY_DOWN ? distance : 0;
        if (dx != 0 || dy != 0) {
            selected.moveTo(selected.getX(width) + dx, selected.getY(height) + dy, width, height);
        }
    }
}
