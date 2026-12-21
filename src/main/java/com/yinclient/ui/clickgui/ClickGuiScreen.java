package com.yinclient.ui.clickgui;

import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.ui.widget.SettingsView;
import com.yinclient.ui.widget.TextInput;
import com.yinclient.ui.widget.View;
import com.yinclient.core.ClientCore;
import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.module.ModuleManager;
import com.yinclient.module.Previewable;
import com.yinclient.profile.ProfileManager;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.Glass;
import com.yinclient.ui.menu.MenuBackground;
import com.yinclient.ui.hud.HudEditorScreen;
import com.yinclient.module.hud.HidesHud;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Menu principal: categorias, busca, configurações e perfis. */
public class ClickGuiScreen extends GuiScreen implements HidesHud {

    public static final int OPEN_KEY = Keyboard.KEY_RSHIFT;

    private static final int MARGIN = 8;
    private static final int HEADER = 36;
    private static final int TABS = 24;
    private static final int FOOTER = 18;
    /** Abaixo desta largura o painel lateral não cabe e as opções abrem na própria lista. */
    private static final int SPLIT_WIDTH = 360;
    private static final int PAD = 8;
    private static final int PREVIEW_HEIGHT = 66;
    private static final int SCROLL_STEP = 24;
    private static final long MESSAGE_MILLIS = 5000;

    /** Mantida entre aberturas. {@code null} representa o filtro "Todos". */
    private static Category selected;
    /** Mostra só os módulos ligados. */
    private static boolean onlyEnabled;
    /** Módulo aberto no painel lateral, mantido entre aberturas. */
    private static Module focused;

    private final ModuleManager modules;
    private final ProfileManager profiles;
    private final Focus focus = new Focus();
    private final TextInput search;
    private final View moduleList;
    private final ProfilesView profilesView;
    private final Appearance appearance;
    private final View appearanceView;

    private Canvas canvas;
    private View view;
    private int scroll;
    private int maxScroll;
    private int listScroll;
    private int listMaxScroll;
    /** Pixels reais por unidade do menu. */
    private int pixelScale = 1;
    private boolean lightPreview;
    /** Descrição do cartão sob o cursor. */
    private String hover;
    /** O painel lateral cabe na janela atual. */
    private boolean split;
    private SettingsView side;
    private Module sideModule;
    private int sideScroll;
    private int sideMaxScroll;
    /** Borda esquerda do painel lateral, para a rolagem saber onde o cursor está. */
    private int sideLeft = Integer.MAX_VALUE;
    private String message = "";
    private long messageUntil;

    /** Tela para onde voltar ao fechar, ou {@code null} para voltar ao jogo. */
    private final GuiScreen parent;

    public ClickGuiScreen(ModuleManager modules, ProfileManager profiles) {
        this(modules, profiles, null);
    }

    public ClickGuiScreen(ModuleManager modules, ProfileManager profiles, GuiScreen parent) {
        this.parent = parent;
        this.modules = modules;
        this.profiles = profiles;
        this.search = new TextInput("", 32, value -> show(listView()));
        this.appearance = ClientCore.getInstance().getAppearance();
        this.appearanceView = new SettingsView(appearance, this::backToList);
        this.moduleList = new ModuleGridView(this::filtered, this::emptyMessage, () -> split ? selectedModule() : null,
                this::open);
        this.profilesView = new ProfilesView(profiles, this::report);
        this.view = moduleList;
    }

    private View listView() {
        return moduleList;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        focus.clear();
        profiles.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private int menuScale() {
        return MenuScale.of(new ScaledResolution(mc).getScaleFactor(), mc.displayHeight);
    }

    private int menuX(int rawX) {
        return rawX / pixelScale;
    }

    private int menuY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        pixelScale = menuScale();
        int mouseX = menuX(Mouse.getX());
        int mouseY = menuY(Mouse.getY());
        if (focus.drag != null) {
            if (Mouse.isButtonDown(0)) {
                focus.drag.accept(mouseX);
            } else {
                focus.drag = null;
            }
        }

        // Tudo é recalculado a cada quadro, acompanhando a resolução e o guiScale.
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        appearance.applyTheme();
        int panelWidth = Math.min(appearance.menuWidth(), screenWidth - 2 * MARGIN);
        int panelHeight = Math.min(appearance.menuHeight(), screenHeight - 2 * MARGIN);
        int left = (screenWidth - panelWidth) / 2;
        int top = (screenHeight - panelHeight) / 2;

        if (mc.theWorld == null) {
            MenuBackground.draw(width + 1, height + 1);
        } else {
            RenderUtils.rect(0, 0, width + 1, height + 1, Theme.OVERLAY);
        }
        float factor = pixelScale / (float) new ScaledResolution(mc).getScaleFactor();
        GlStateManager.pushMatrix();
        GlStateManager.scale(factor, factor, 1.0F);

        canvas.begin(mouseX, mouseY);
        hover = null;
        RenderUtils.roundedRect(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        drawHeader(left, top, panelWidth);
        int tabsHeight = drawTabs(left, top + HEADER, panelWidth);

        int bodyTop = top + HEADER + tabsHeight + PAD;
        int bodyHeight = top + panelHeight - FOOTER - bodyTop;
        split = view == moduleList && panelWidth >= SPLIT_WIDTH;
        int listWidth = split ? (panelWidth - 3 * PAD) * 63 / 100 : panelWidth - 2 * PAD;
        sideLeft = split ? left + 2 * PAD + listWidth : Integer.MAX_VALUE;
        drawContent(left + PAD, bodyTop, listWidth, bodyHeight);
        if (split) {
            drawSide(sideLeft, bodyTop, panelWidth - listWidth - 3 * PAD, bodyHeight);
        }
        drawFooter(left + PAD, top + panelHeight - FOOTER + 3, panelWidth - 2 * PAD);

        if (appearance.showBorder()) {
            RenderUtils.roundedBorder(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Glass.BORDER);
        }
        GlStateManager.popMatrix();
    }

    static String shortName(Category category) {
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

    /** Marca, contagem de módulos ativos, busca e atalho para o HUD. */
    private void drawHeader(int x, int top, int width) {
        RenderUtils.roundedRect(x + PAD, top + 8, 20, 20, 6, Theme.ACCENT_SOFT);
        MenuBackground.logo(x + PAD + 10, top + 18, 7);
        fontRendererObj.drawString("Yin Mods", x + PAD + 26, top + 9, Theme.TEXT);
        int active = 0;
        for (Module module : visible(null)) {
            if (module.isEnabled()) {
                active++;
            }
        }
        fontRendererObj.drawString(active + " ativos", x + PAD + 26, top + 20, Theme.TEXT_MUTED);

        int y = top + (HEADER - Theme.CONTROL_HEIGHT) / 2;
        int hudWidth = canvas.buttonWidth("Ver HUD");
        int activeWidth = canvas.buttonWidth("Ativos");
        int hudX = x + width - PAD - hudWidth;
        int activeX = hudX - Theme.GAP - activeWidth;
        int boxWidth = Math.min(150, activeX - Theme.GAP - (x + PAD + 92));
        canvas.textBox(activeX - Theme.GAP - boxWidth, y, boxWidth, search, search.get(), "Buscar mod...", (mx, b) -> {
            focus.input = search;
            if (b == 1) {
                search.set("");
            }
        });
        canvas.button(activeX, y, activeWidth, "Ativos", onlyEnabled, (mx, b) -> {
            onlyEnabled = !onlyEnabled;
            show(moduleList);
        });
        canvas.button(hudX, y, hudWidth, "Ver HUD", false, (mx, b) -> openHudEditor());
        RenderUtils.rect(x, top + HEADER - 1, width, 1, Glass.BORDER);
    }

    private void openHudEditor() {
        mc.displayGuiScreen(new HudEditorScreen(modules, profiles, parent));
    }

    /** Abas de categoria e, depois delas, cosméticos, perfis e aparência. Quebra de linha se faltar espaço. */
    private int drawTabs(int left, int top, int width) {
        boolean onList = view != profilesView && view != appearanceView;
        List<String> labels = new ArrayList<String>();
        List<Runnable> actions = new ArrayList<Runnable>();
        List<Boolean> actives = new ArrayList<Boolean>();
        labels.add("Todos");
        actions.add(() -> select(null));
        actives.add(onList && selected == null);
        for (Category category : Category.values()) {
            labels.add(shortName(category));
            actions.add(() -> select(category));
            actives.add(onList && selected == category);
        }
        labels.add("Cosméticos");
        actions.add(() -> mc.displayGuiScreen(new CosmeticsScreen(profiles, this, parent)));
        actives.add(false);
        labels.add("Perfis");
        actions.add(() -> {
            profilesView.refresh();
            show(profilesView);
        });
        actives.add(view == profilesView);
        labels.add("Aparência");
        actions.add(() -> show(appearanceView));
        actives.add(view == appearanceView);

        int x = left + PAD;
        int y = top + (TABS - Theme.CONTROL_HEIGHT) / 2;
        for (int i = 0; i < labels.size(); i++) {
            int tab = canvas.buttonWidth(labels.get(i));
            if (x + tab > left + width - PAD) {
                x = left + PAD;
                y += Theme.CONTROL_HEIGHT + Theme.GAP;
            }
            Runnable action = actions.get(i);
            canvas.button(x, y, tab, labels.get(i), actives.get(i), (mx, b) -> action.run());
            x += tab + Theme.GAP;
        }
        int height = y + Theme.CONTROL_HEIGHT + (TABS - Theme.CONTROL_HEIGHT) / 2 - top;
        RenderUtils.rect(left, top + height, width, 1, Glass.BORDER);
        return height;
    }

    /** O escolhido no painel; sem escolha, ou fora do filtro, o primeiro da lista. */
    private Module selectedModule() {
        List<Module> list = filtered();
        if (list.isEmpty()) {
            return null;
        }
        return list.contains(focused) ? focused : list.get(0);
    }

    private void open(Module module) {
        focused = module;
        sideScroll = 0;
        if (!split) {
            show(new SettingsView(module, this::backToList));
        }
    }

    /** Painel de configuração do módulo escolhido, com rolagem própria e prévia na base. */
    private void drawSide(int x, int y, int width, int height) {
        Module module = selectedModule();
        RenderUtils.roundedRect(x, y, width, height, 8, Theme.SIDEBAR);
        RenderUtils.roundedBorder(x, y, width, height, 8, Glass.BORDER);
        if (module == null) {
            return;
        }
        if (module != sideModule) {
            sideModule = module;
            side = new SettingsView(module, this::backToList);
            sideScroll = 0;
        }
        int inner = width - 2 * PAD;
        String state = module.isEnabled() ? "ON" : "OFF";
        int badge = fontRendererObj.getStringWidth(state) + 8;
        RenderUtils.roundedRect(x + width - PAD - badge, y + PAD, badge, 12, 6,
                module.isEnabled() ? 0x3334D399 : 0x1CFFFFFF);
        fontRendererObj.drawString(state, x + width - PAD - badge + 4, y + PAD + 2,
                module.isEnabled() ? 0xFF6EE7B7 : Theme.TEXT_MUTED);
        fontRendererObj.drawString(shortName(module.getCategory()).toUpperCase(Locale.ROOT), x + PAD, y + PAD, Theme.ACCENT);
        int headerY = y + PAD + 11;
        headerY += canvas.text(module.getName(), x + PAD, headerY, inner, Theme.TEXT) + 2;

        Previewable preview = side.getPreview();
        int previewHeight = preview == null ? 0 : Math.min(PREVIEW_HEIGHT, height / 4);
        int bodyTop = headerY + 4;
        int bodyHeight = y + height - PAD - previewHeight - bodyTop;
        if (bodyHeight > 20) {
            sideScroll = Math.max(0, Math.min(sideScroll, sideMaxScroll));
            canvas.clip(bodyTop, bodyTop + bodyHeight);
            int used;
            try (Scissor ignored = new Scissor(x, bodyTop, width, bodyHeight, pixelScale)) {
                int top = bodyTop - sideScroll;
                int text = canvas.text(module.getDescription(), x + PAD, top, inner, Theme.TEXT_MUTED) + PAD;
                used = text + side.drawBody(canvas, x + PAD, top + text, inner);
            }
            canvas.unclip();
            sideMaxScroll = Math.max(0, used - bodyHeight);
        }
        if (preview != null) {
            drawPreview(preview, x + PAD, y + height - PAD - previewHeight, inner, previewHeight);
        }
    }

    /** Prévia fixa no topo, visível enquanto as configurações rolam por baixo. */
    private void drawPreview(Previewable preview, int x, int y, int previewWidth, int previewHeight) {
        RenderUtils.roundedRect(x, y, previewWidth, previewHeight, Theme.RADIUS,
                lightPreview ? 0xFF8FA6C4 : Theme.SURFACE);
        fontRendererObj.drawString("Prévia", x + Theme.PADDING, y + Theme.PADDING,
                lightPreview ? 0xFF101216 : Theme.TEXT_MUTED);
        // Miras grandes são reduzidas para caber; o recorte impede qualquer vazamento.
        float zoom = Math.min(2.0F, (previewHeight / 2 - 3) / (float) Math.max(1, preview.previewRadius()));
        try (Scissor ignored = new Scissor(x, y, previewWidth, previewHeight, pixelScale)) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + previewWidth / 2, y + previewHeight / 2, 0);
            GlStateManager.scale(zoom, zoom, 1.0F);
            try {
                preview.drawPreview(0, 0);
            } catch (RuntimeException e) {
                LogManager.getLogger("YinClient").error("Falha na prévia", e);
                backToList();
                report("A prévia falhou. Veja o log.");
            } finally {
                GlStateManager.popMatrix();
            }
        }
        String hint = "clique: fundo";
        fontRendererObj.drawString(hint, x + previewWidth - Theme.PADDING - fontRendererObj.getStringWidth(hint),
                y + previewHeight - Theme.PADDING - 7, lightPreview ? 0xFF101216 : Theme.TEXT_MUTED);
        canvas.area(x, y, previewWidth, previewHeight, (mx, b) -> lightPreview = !lightPreview);
    }

    private void drawContent(int x, int y, int contentWidth, int contentHeight) {
        Previewable preview = view instanceof SettingsView ? ((SettingsView) view).getPreview() : null;
        if (preview != null) {
            drawPreview(preview, x, y, contentWidth, PREVIEW_HEIGHT);
            y += PREVIEW_HEIGHT + Theme.GAP;
            contentHeight -= PREVIEW_HEIGHT + Theme.GAP;
        }
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int used;
        canvas.clip(y, y + contentHeight);
        try (Scissor ignored = new Scissor(x, y, contentWidth, contentHeight, pixelScale)) {
            // Reserva a faixa da barra de rolagem.
            used = view.draw(canvas, x, y - scroll, contentWidth - Theme.GAP - 2);
        }
        canvas.unclip();

        maxScroll = Math.max(0, used - contentHeight);
        if (maxScroll > 0) {
            int bar = Math.max(12, contentHeight * contentHeight / used);
            int barY = y + (contentHeight - bar) * Math.min(scroll, maxScroll) / maxScroll;
            RenderUtils.roundedRect(x + contentWidth - 3, barY, 3, bar, 1, Theme.CONTROL_HOVER);
        }
    }

    private void drawFooter(int x, int y, int footerWidth) {
        boolean showMessage = System.currentTimeMillis() < messageUntil;
        String text = showMessage ? message
                : focus.capturing != null ? "Pressione uma tecla (Esc limpa)"
                : hover != null ? hover
                : "Perfil: " + profileLabel() + "  |  " + keyLabel(appearance.menuKey()) + " fecha";
        // Mensagens longas quebram para cima, sobre uma faixa própria.
        List<String> lines = canvas.wrap(text, footerWidth);
        int textY = y + 4 - (lines.size() - 1) * Canvas.LINE;
        if (lines.size() > 1) {
            RenderUtils.rect(x, textY - 2, footerWidth, lines.size() * Canvas.LINE + 2, Theme.PANEL);
        }
        canvas.text(text, x, textY, footerWidth, showMessage ? Theme.DANGER : Theme.TEXT_MUTED);
    }

    private String profileLabel() {
        String name = profiles.getActiveName();
        return name.equalsIgnoreCase(ProfileManager.DEFAULT_PROFILE) ? "Padrão" : name;
    }

    private static String keyLabel(int key) {
        if (key == Keyboard.KEY_RSHIFT) {
            return "Shift direito";
        }
        String name = Keyboard.getKeyName(key);
        return name == null ? "a tecla do menu" : name;
    }

    private void select(Category category) {
        selected = category;
        search.set("");
        show(moduleList);
    }

    /** Volta à lista no ponto em que ela estava. */
    private void backToList() {
        show(moduleList);
        scroll = listScroll;
        maxScroll = listMaxScroll;
    }

    private void show(View next) {
        if (view != next) {
            if (view == moduleList) {
                listScroll = scroll;
                listMaxScroll = maxScroll;
            }
            view = next;
            focus.capturing = null;
            if (focus.input != search) {
                focus.input = null;
            }
        }
        scroll = 0;
    }

    private void report(String text) {
        message = text;
        messageUntil = System.currentTimeMillis() + MESSAGE_MILLIS;
    }

    private List<Module> visible(Category category) {
        List<Module> result = new ArrayList<Module>();
        for (Module module : category == null ? modules.getModules() : modules.getByCategory(category)) {
            if (module.isVisible()) {
                result.add(module);
            }
        }
        return result;
    }

    /** Com texto na busca, procura em todas as categorias. */
    private List<Module> filtered() {
        String query = normalize(search.get().trim());
        List<Module> result = new ArrayList<Module>();
        for (Module module : visible(query.isEmpty() ? selected : null)) {
            if ((!onlyEnabled || module.isEnabled())
                    && normalize(module.getName() + " " + module.getDescription()).contains(query)) {
                result.add(module);
            }
        }
        return result;
    }

    private String emptyMessage() {
        if (onlyEnabled) {
            return "Nenhum módulo ativo aqui.";
        }
        return search.get().trim().isEmpty() ? "Ainda não há módulos nesta categoria."
                : "Nenhum módulo corresponde à busca.";
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        focus.clear();
        canvas.click(menuX(Mouse.getEventX()), menuY(Mouse.getEventY()), button);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        focus.drag = null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int step = Integer.signum(wheel) * SCROLL_STEP;
            if (menuX(Mouse.getEventX()) >= sideLeft) {
                sideScroll = Math.max(0, Math.min(sideMaxScroll, sideScroll - step));
            } else {
                scroll = Math.max(0, Math.min(maxScroll, scroll - step));
            }
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (focus.capturing != null) {
            capture(key);
            return;
        }
        if (key == appearance.menuKey()) {
            // A repetição da tecla que abriu o menu não pode fechá-lo.
            if (!Keyboard.isRepeatEvent()) {
                mc.displayGuiScreen(parent);
            }
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            if (focus.input != null) {
                focus.input = null;
            } else if (view != moduleList) {
                backToList();
            } else {
                mc.displayGuiScreen(parent);
            }
            return;
        }
        if (key == Keyboard.KEY_RETURN) {
            focus.input = null;
            return;
        }
        if (focus.input == null) {
            // Busca instantânea: basta começar a digitar na lista de módulos.
            if (view != moduleList || character <= ' ') {
                return;
            }
            focus.input = search;
        }
        focus.input.keyTyped(character, key);
    }

    private void capture(int key) {
        if (key == appearance.menuKey() && focus.capturing != appearance.getMenuKey()) {
            report("Essa tecla é reservada para abrir o menu.");
        } else if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_DELETE || key == Keyboard.KEY_BACK) {
            focus.capturing.set(KeybindSetting.NONE);
        } else if (key != Keyboard.KEY_NONE) {
            focus.capturing.set(key);
        }
        focus.capturing = null;
    }
}
