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
import com.yinclient.render.SidebarIcon;
import com.yinclient.render.Theme;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.MenuScale;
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
    private static final int HEADER = 28;
    private static final int FOOTER = 26;
    private static final int SIDEBAR_ENTRY = 18;
    /** Largura do ícone da barra lateral mais o vão até o texto. */
    private static final int ICON_SPACE = SidebarIcon.SIZE + 4;
    private static final int PREVIEW_HEIGHT = 66;
    private static final int SCROLL_STEP = 24;
    private static final long MESSAGE_MILLIS = 5000;

    /** Mantida entre aberturas. {@code null} representa o filtro "Todos". */
    private static Category selected;
    /** Mostra só os módulos ligados. */
    private static boolean onlyEnabled;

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
        this.moduleList = new ModuleListView(this::filtered, this::emptyMessage,
                module -> show(new SettingsView(module, this::backToList)), text -> hover = text, appearance);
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

        int sidebar = sidebarWidth(panelWidth);
        drawSidebar(left, top, sidebar, panelHeight);
        drawHeader(left + sidebar, top, panelWidth - sidebar);
        drawContent(left + sidebar + Theme.PADDING, top + HEADER,
                panelWidth - sidebar - 2 * Theme.PADDING, panelHeight - HEADER - FOOTER);
        drawFooter(left + sidebar + Theme.PADDING, top + panelHeight - FOOTER + 3,
                panelWidth - sidebar - 2 * Theme.PADDING);

        if (appearance.showBorder()) {
            RenderUtils.roundedBorder(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.BORDER);
        }
        GlStateManager.popMatrix();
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

    private int sidebarWidth(int panelWidth) {
        int widest = Math.max(fontRendererObj.getStringWidth("YIN CLIENT"),
                fontRendererObj.getStringWidth("Cosméticos"));
        for (Category category : Category.values()) {
            widest = Math.max(widest, fontRendererObj.getStringWidth(shortName(category)));
        }
        return Math.min(widest + ICON_SPACE + 4 * Theme.PADDING, panelWidth * 34 / 100);
    }

    private void drawHeader(int x, int top, int headerWidth) {
        int y = top + (HEADER - Theme.CONTROL_HEIGHT) / 2;
        int hudWidth = canvas.buttonWidth("Editar HUD");
        int activeWidth = canvas.buttonWidth("Ativos");
        int boxWidth = headerWidth - 2 * Theme.PADDING - hudWidth - activeWidth - 2 * Theme.GAP;
        canvas.textBox(x + Theme.PADDING, y, boxWidth, search, search.get(), "Buscar módulo...", (mx, b) -> {
            focus.input = search;
            if (b == 1) {
                search.set("");
            }
        });
        int activeX = x + Theme.PADDING + boxWidth + Theme.GAP;
        canvas.button(activeX, y, activeWidth, "Ativos", onlyEnabled, (mx, b) -> {
            onlyEnabled = !onlyEnabled;
            show(moduleList);
        });
        canvas.button(activeX + activeWidth + Theme.GAP, y, hudWidth, "Editar HUD", false,
                (mx, b) -> openHudEditor());
    }

    private void openHudEditor() {
        mc.displayGuiScreen(new HudEditorScreen(modules, profiles, parent));
    }

    private void drawSidebar(int x, int y, int sidebar, int sidebarHeight) {
        // Cantos arredondados só do lado esquerdo: o trecho direito é completado em ângulo reto.
        RenderUtils.roundedRect(x, y, sidebar, sidebarHeight, Theme.PANEL_RADIUS, Theme.SIDEBAR);
        RenderUtils.rect(x + sidebar - Theme.PANEL_RADIUS, y, Theme.PANEL_RADIUS, sidebarHeight, Theme.SIDEBAR);
        fontRendererObj.drawString("YIN", x + 2 * Theme.PADDING, y + 10, Theme.ACCENT);
        fontRendererObj.drawString(" CLIENT", x + 2 * Theme.PADDING + fontRendererObj.getStringWidth("YIN"),
                y + 10, Theme.TEXT);

        boolean onList = view != profilesView && view != appearanceView;
        int entryX = x + Theme.PADDING - 2;
        int entryWidth = sidebar - 2 * (Theme.PADDING - 2);
        int offset = HEADER + Theme.GAP;
        offset += entry(SidebarIcon.ALL, "Todos", onList && selected == null, entryX, y + offset, entryWidth, () -> select(null));
        for (Category category : Category.values()) {
            offset += entry(icon(category), shortName(category), onList && selected == category, entryX, y + offset, entryWidth,
                    () -> select(category));
        }
        offset += Theme.PADDING;
        offset += entry(SidebarIcon.COSMETICS, "Cosméticos", false, entryX, y + offset, entryWidth,
                () -> mc.displayGuiScreen(new CosmeticsScreen(profiles, this, parent)));
        offset += entry(SidebarIcon.PROFILES, "Perfis", view == profilesView, entryX, y + offset, entryWidth, () -> {
            profilesView.refresh();
            show(profilesView);
        });
        entry(SidebarIcon.APPEARANCE, "Aparência", view == appearanceView, entryX, y + offset, entryWidth, () -> show(appearanceView));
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

    private int entry(SidebarIcon icon, String label, boolean active, int x, int y, int entryWidth, Runnable action) {
        if (active) {
            RenderUtils.roundedRect(x, y, entryWidth, SIDEBAR_ENTRY, Theme.RADIUS, Theme.ACCENT_SOFT);
            RenderUtils.roundedRect(x, y + 4, 2, SIDEBAR_ENTRY - 8, 1, Theme.ACCENT);
        } else if (canvas.hovered(x, y, entryWidth, SIDEBAR_ENTRY)) {
            RenderUtils.roundedRect(x, y, entryWidth, SIDEBAR_ENTRY, Theme.RADIUS, Theme.SURFACE_HOVER);
        }
        int tint = active ? Theme.ACCENT : Theme.TEXT_MUTED;
        icon.draw(x + Theme.PADDING - 1, y + (SIDEBAR_ENTRY - SidebarIcon.SIZE) / 2,
                (left, top, width, height) -> RenderUtils.rect(left, top, width, height, tint));
        fontRendererObj.drawString(label, x + Theme.PADDING - 1 + ICON_SPACE, y + 5,
                active ? Theme.TEXT : Theme.TEXT_MUTED);
        canvas.area(x, y, entryWidth, SIDEBAR_ENTRY, (mx, b) -> action.run());
        return SIDEBAR_ENTRY + 2;
    }

    /** Prévia fixa no topo, visível enquanto as configurações rolam por baixo. */
    private void drawPreview(Previewable preview, int x, int y, int previewWidth) {
        RenderUtils.roundedRect(x, y, previewWidth, PREVIEW_HEIGHT, Theme.RADIUS,
                lightPreview ? 0xFF8FA6C4 : Theme.SURFACE);
        fontRendererObj.drawString("Prévia", x + Theme.PADDING, y + Theme.PADDING,
                lightPreview ? 0xFF101216 : Theme.TEXT_MUTED);
        // Miras grandes são reduzidas para caber; o recorte impede qualquer vazamento.
        float zoom = Math.min(2.0F, (PREVIEW_HEIGHT / 2 - 3) / (float) Math.max(1, preview.previewRadius()));
        try (Scissor ignored = new Scissor(x, y, previewWidth, PREVIEW_HEIGHT, pixelScale)) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + previewWidth / 2, y + PREVIEW_HEIGHT / 2, 0);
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
                y + PREVIEW_HEIGHT - Theme.PADDING - 7, lightPreview ? 0xFF101216 : Theme.TEXT_MUTED);
        canvas.area(x, y, previewWidth, PREVIEW_HEIGHT, (mx, b) -> lightPreview = !lightPreview);
    }

    private void drawContent(int x, int y, int contentWidth, int contentHeight) {
        Previewable preview = view instanceof SettingsView ? ((SettingsView) view).getPreview() : null;
        if (preview != null) {
            drawPreview(preview, x, y, contentWidth);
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
            scroll = Math.max(0, Math.min(maxScroll, scroll - Integer.signum(wheel) * SCROLL_STEP));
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
