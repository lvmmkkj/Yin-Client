package com.yinclient.ui.clickgui;

import com.yinclient.core.ClientCore;
import com.yinclient.module.hud.HudArranger;
import com.yinclient.profile.Preset;
import com.yinclient.profile.ProfileManager;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Screen;
import com.yinclient.render.Theme;
import com.yinclient.ui.Motion;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.TextInput;
import com.yinclient.ui.widget.View;
import com.yinclient.util.Desktops;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Gestão de perfis em cartões: usar, criar, duplicar, renomear, excluir e compartilhar. */
final class ProfilesView implements View {

    private interface Operation {
        void run() throws IOException;
    }

    private enum Mode {
        MENU, RENAME, DELETE
    }

    private static final int CARD = 34;
    private static final int AVATAR = 22;
    private static final int[] AVATARS = {0xFF6C8CFF, 0xFF9B7BFF, 0xFF3FAFD9, 0xFFD9609F, 0xFFCF9446,
            0xFFD9625C};

    private final ProfileManager profiles;
    private final Consumer<String> report;
    private final TextInput newName = new TextInput("", 32, value -> {
    });
    private final TextInput renameName = new TextInput("", 32, value -> {
    });
    private List<String> names = new ArrayList<String>();
    private final Map<String, Long> saved = new HashMap<String, Long>();
    private List<String> shared = new ArrayList<String>();
    /** Chaves das animações, vivas enquanto a tela existir. */
    private final Map<String, Object> keys = new HashMap<String, Object>();
    private boolean copyCurrent = true;
    /** Cartão aberto e o que ele mostra. */
    private String open;
    private Mode mode = Mode.MENU;

    ProfilesView(ProfileManager profiles, Consumer<String> report) {
        this.profiles = profiles;
        this.report = report;
    }

    /** Relê a lista do disco e fecha o cartão aberto. */
    void refresh() {
        open = null;
        mode = Mode.MENU;
        reload();
    }

    private void reload() {
        try {
            names = profiles.list();
            shared = profiles.listShared();
            saved.clear();
            for (String name : names) {
                saved.put(name, profiles.lastModified(name));
            }
        } catch (IOException e) {
            fail(e);
        }
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        int offset = heading(canvas, "Prontos para jogar", x, y);
        offset += drawPresets(canvas, x, y + offset, width) + Theme.PADDING;
        offset += drawCreator(canvas, x, y + offset, width) + Theme.PADDING;
        offset += heading(canvas, "Seus perfis", x, y + offset);
        // O perfil em uso vem primeiro.
        List<String> ordered = new ArrayList<String>(names);
        if (ordered.remove(profiles.getActiveName())) {
            ordered.add(0, profiles.getActiveName());
        }
        for (String name : ordered) {
            offset += drawProfile(canvas, name, x, y + offset, width) + Theme.GAP;
        }
        offset += Theme.PADDING;
        offset += heading(canvas, "Compartilhar", x, y + offset);
        offset += drawSharing(canvas, x, y + offset, width);
        return offset;
    }

    /** Cartões dos perfis prontos, em uma ou duas colunas. */
    private int drawPresets(Canvas canvas, int x, int y, int width) {
        int columns = width >= 300 ? 2 : 1;
        int card = (width - (columns - 1) * Theme.GAP) / columns;
        Preset[] presets = Preset.values();
        int offset = 0;
        for (int first = 0; first < presets.length; first += columns) {
            int last = Math.min(presets.length, first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, canvas.wrap(presets[i].summary(), card - 2 * Theme.PADDING).size());
            }
            int height = 2 * Theme.PADDING + Theme.CONTROL_HEIGHT + Theme.GAP + lines * Canvas.LINE;
            for (int i = first; i < last; i++) {
                presetCard(canvas, presets[i], x + (i - first) * (card + Theme.GAP), y + offset, card, height);
            }
            offset += height + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    private void presetCard(Canvas canvas, Preset preset, int x, int y, int width, int height) {
        boolean active = preset.title().equalsIgnoreCase(profiles.getActiveName());
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 2, Theme.SURFACE);
        if (active) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS + 2, Motion.fade(Theme.ACCENT, 0.8F));
        }
        int innerX = x + Theme.PADDING;
        String label = active ? "Em uso" : "Jogar";
        int button = canvas.buttonWidth("Em uso");
        canvas.font.drawString(preset.title(), innerX, y + Theme.PADDING + 3, Theme.TEXT);
        canvas.button(x + width - Theme.PADDING - button, y + Theme.PADDING, button, label, !active,
                active ? Theme.ACCENT : Theme.TEXT, (mx, b) -> attempt(() -> {
                    report.accept("Perfil em uso: " + enter(preset));
                    open = null;
                }));
        canvas.text(preset.summary(), innerX, y + Theme.PADDING + Theme.CONTROL_HEIGHT + Theme.GAP,
                width - 2 * Theme.PADDING, Theme.TEXT_MUTED);
    }

    /** Um perfil pronto criado agora já nasce organizado para o tamanho desta tela. */
    private String enter(Preset preset) throws IOException {
        boolean fresh = true;
        for (String name : profiles.list()) {
            fresh &= !name.equalsIgnoreCase(preset.title());
        }
        String name = profiles.usePreset(preset);
        if (fresh) {
            Minecraft mc = Minecraft.getMinecraft();
            ScaledResolution screen = Screen.of(mc);
            HudArranger.arrange(ClientCore.getInstance().getModules().getModules(), screen.getScaledWidth(),
                    screen.getScaledHeight());
            profiles.save();
        }
        return name;
    }

    private static int heading(Canvas canvas, String text, int x, int y) {
        canvas.font.drawString(text, x + 1, y, Theme.TEXT_MUTED);
        return Canvas.LINE + Theme.GAP;
    }

    private int drawCreator(Canvas canvas, int x, int y, int width) {
        int height = 2 * Theme.CONTROL_HEIGHT + Theme.GAP + 2 * Theme.PADDING;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 2, Theme.SURFACE);
        int innerX = x + Theme.PADDING;
        int inner = width - 2 * Theme.PADDING;
        int create = canvas.buttonWidth("Criar perfil");
        canvas.textBox(innerX, y + Theme.PADDING, inner - create - Theme.GAP, newName, newName.get(),
                "Nome do novo perfil", (mx, b) -> canvas.focus.input = newName);
        canvas.button(innerX + inner - create, y + Theme.PADDING, create, "Criar perfil", true, (mx, b) -> create());
        int rowY = y + Theme.PADDING + Theme.CONTROL_HEIGHT + Theme.GAP;
        int half = (inner - Theme.GAP) / 2;
        choice(canvas, innerX, rowY, half, "Copiar o atual", copyCurrent, () -> copyCurrent = true);
        choice(canvas, innerX + half + Theme.GAP, rowY, inner - half - Theme.GAP, "Começar do zero", !copyCurrent,
                () -> copyCurrent = false);
        return height;
    }

    private static void choice(Canvas canvas, int x, int y, int width, String label, boolean chosen,
                               Runnable action) {
        int base = canvas.hovered(x, y, width, Theme.CONTROL_HEIGHT) ? Theme.CONTROL_HOVER : Theme.CONTROL;
        RenderUtils.roundedRect(x, y, width, Theme.CONTROL_HEIGHT, Theme.RADIUS, chosen ? Theme.ACCENT_SOFT : base);
        if (chosen) {
            RenderUtils.roundedBorder(x, y, width, Theme.CONTROL_HEIGHT, Theme.RADIUS, Theme.ACCENT);
        }
        canvas.font.drawString(label, x + (width - canvas.font.getStringWidth(label)) / 2, y + 3,
                chosen ? Theme.TEXT : Theme.TEXT_MUTED);
        canvas.area(x, y, width, Theme.CONTROL_HEIGHT, (mx, b) -> action.run());
    }

    private Object key(String name) {
        return keys.computeIfAbsent(name, ignored -> new Object());
    }

    private int drawProfile(Canvas canvas, String name, int x, int y, int width) {
        boolean active = name.equals(profiles.getActiveName());
        boolean expanded = name.equals(open);
        float unfold = Motion.progress(key(name), expanded);
        int extraFull = expanded ? panelHeight(canvas, name, width) : 0;
        int extra = Math.round(extraFull * unfold);
        int height = CARD + extra;

        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 2,
                canvas.hovered(x, y, width, CARD) ? Theme.SURFACE_HOVER : Theme.SURFACE);
        if (active) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS + 2, Motion.fade(Theme.ACCENT, 0.8F));
        }
        avatar(canvas, name, x + Theme.PADDING, y + (CARD - AVATAR) / 2);

        int more = canvas.buttonWidth("...");
        int main = Math.max(canvas.buttonWidth("Usar"), canvas.buttonWidth("Em uso"));
        int right = x + width - Theme.PADDING;
        int controlY = y + (CARD - Theme.CONTROL_HEIGHT) / 2;
        int textX = x + 2 * Theme.PADDING + AVATAR;
        int textWidth = right - more - main - Theme.GAP - Theme.PADDING - textX;
        canvas.font.drawString(fit(canvas, title(name), textWidth), textX, y + 8, Theme.TEXT);
        String detail = saved.containsKey(name) && saved.get(name) > 0
                ? "Salvo " + RelativeTime.since(saved.get(name), System.currentTimeMillis()) : "Ainda não salvo";
        canvas.font.drawString(fit(canvas, detail, textWidth), textX, y + 19, Theme.TEXT_MUTED);

        // O cartão inteiro abre as ações; os botões, registrados depois, têm prioridade.
        canvas.area(x, y, width, CARD, (mx, b) -> expand(name));
        int mainX = right - more - Theme.GAP - main;
        if (active) {
            RenderUtils.roundedRect(mainX, controlY, main, Theme.CONTROL_HEIGHT, Theme.RADIUS, Theme.ACCENT_SOFT);
            canvas.font.drawString("Em uso", mainX + (main - canvas.font.getStringWidth("Em uso")) / 2, controlY + 3,
                    Theme.ACCENT);
        } else {
            canvas.button(mainX, controlY, main, "Usar", true, (mx, b) -> attempt(() -> {
                profiles.switchTo(name);
                report.accept("Perfil em uso: " + title(name));
            }));
        }
        canvas.button(right - more, controlY, more, "...", expanded, (mx, b) -> expand(name));

        // O conteúdo só aparece com o cartão aberto por inteiro, sem vazar durante a animação.
        if (expanded && unfold > 0.95F) {
            RenderUtils.rect(x + Theme.PADDING, y + CARD, width - 2 * Theme.PADDING, 1, Theme.BORDER);
            drawPanel(canvas, name, x + Theme.PADDING, y + CARD + Theme.PADDING, width - 2 * Theme.PADDING);
        }
        return height;
    }

    private void avatar(Canvas canvas, String name, int x, int y) {
        int color = AVATARS[Math.floorMod(name.toLowerCase(java.util.Locale.ROOT).hashCode(), AVATARS.length)];
        RenderUtils.roundedRect(x, y, AVATAR, AVATAR, 6, color);
        String initial = title(name).substring(0, 1).toUpperCase(java.util.Locale.ROOT);
        canvas.font.drawString(initial, x + (AVATAR - canvas.font.getStringWidth(initial)) / 2 + 1, y + 7,
                0xFFFFFFFF);
    }

    /** O perfil padrão tem um nome de arquivo em inglês, mostrado em português. */
    private static String title(String name) {
        return name.equalsIgnoreCase(ProfileManager.DEFAULT_PROFILE) ? "Padrão" : name;
    }

    private static String fit(Canvas canvas, String text, int width) {
        if (canvas.font.getStringWidth(text) <= width) {
            return text;
        }
        return canvas.font.trimStringToWidth(text, Math.max(0, width - canvas.font.getStringWidth(".."))) + "..";
    }

    private void expand(String name) {
        open = name.equals(open) ? null : name;
        mode = Mode.MENU;
    }

    private List<String> options(String name) {
        List<String> list = new ArrayList<String>();
        list.add("Duplicar");
        list.add("Exportar");
        if (!name.equalsIgnoreCase(ProfileManager.DEFAULT_PROFILE)) {
            list.add("Renomear");
            list.add("Excluir");
        }
        return list;
    }

    private int panelHeight(Canvas canvas, String name, int width) {
        if (mode == Mode.RENAME) {
            return 2 * Theme.CONTROL_HEIGHT + Theme.GAP + 2 * Theme.PADDING;
        }
        if (mode == Mode.DELETE) {
            return canvas.wrap(deleteQuestion(name), width - 2 * Theme.PADDING).size() * Canvas.LINE
                    + Theme.CONTROL_HEIGHT + Theme.GAP + 2 * Theme.PADDING;
        }
        int rows = ClientCore.currentServer() == null ? 1 : 2;
        return rows * Theme.CONTROL_HEIGHT + (rows - 1) * Theme.GAP + 2 * Theme.PADDING;
    }

    private static String deleteQuestion(String name) {
        return "Excluir \"" + title(name) + "\"? Isso não pode ser desfeito.";
    }

    private void drawPanel(Canvas canvas, String name, int x, int y, int width) {
        if (mode == Mode.RENAME) {
            canvas.textBox(x, y, width, renameName, renameName.get(), "Novo nome",
                    (mx, b) -> canvas.focus.input = renameName);
            pair(canvas, x, y + Theme.CONTROL_HEIGHT + Theme.GAP, width, "Salvar nome", false, () -> attempt(() -> {
                profiles.rename(name, renameName.get());
                refresh();
            }));
        } else if (mode == Mode.DELETE) {
            int used = canvas.text(deleteQuestion(name), x, y, width, Theme.TEXT);
            pair(canvas, x, y + used + Theme.GAP, width, "Excluir", true, () -> attempt(() -> {
                profiles.delete(name);
                refresh();
            }));
        } else {
            List<String> list = options(name);
            int each = (width - (list.size() - 1) * Theme.GAP) / list.size();
            for (int i = 0; i < list.size(); i++) {
                String label = list.get(i);
                canvas.button(x + i * (each + Theme.GAP), y, each, label, false,
                        label.equals("Excluir") ? Theme.DANGER : Theme.TEXT, (mx, b) -> choose(canvas, name, label));
            }
            serverButton(canvas, name, x, y + Theme.CONTROL_HEIGHT + Theme.GAP, width);
        }
    }

    private void serverButton(Canvas canvas, String name, int x, int y, int width) {
        String server = ClientCore.currentServer();
        if (server == null) {
            return;
        }
        boolean bound = name.equals(profiles.profileFor(server));
        String label = bound ? "Não usar mais neste servidor" : "Usar sempre neste servidor";
        canvas.button(x, y, width, label, bound, (mx, b) -> attempt(() -> {
            profiles.bindServer(server, bound ? null : name);
            report.accept(bound ? "Sem perfil fixo em " + server : title(name) + " entra sozinho em " + server);
        }));
    }

    private void pair(Canvas canvas, int x, int y, int width, String confirm, boolean danger, Runnable action) {
        int half = (width - Theme.GAP) / 2;
        canvas.button(x, y, half, confirm, !danger, danger ? Theme.DANGER : Theme.TEXT, (mx, b) -> action.run());
        canvas.button(x + half + Theme.GAP, y, width - half - Theme.GAP, "Cancelar", false,
                (mx, b) -> mode = Mode.MENU);
    }

    private void choose(Canvas canvas, String name, String label) {
        if (label.equals("Duplicar")) {
            duplicate(name);
        } else if (label.equals("Exportar")) {
            attempt(() -> report.accept("Exportado: compartilhados/" + profiles.share(name)));
        } else if (label.equals("Renomear")) {
            mode = Mode.RENAME;
            renameName.set(name);
            canvas.focus.input = renameName;
        } else {
            mode = Mode.DELETE;
        }
    }

    private int drawSharing(Canvas canvas, int x, int y, int width) {
        int inner = width - 2 * Theme.PADDING;
        String help = "Para importar, coloque o arquivo .json na pasta de compartilhados e atualize.";
        int helpHeight = canvas.wrap(help, inner).size() * Canvas.LINE;
        int fileRow = Theme.CONTROL_HEIGHT + Theme.GAP;
        int height = 2 * Theme.PADDING + helpHeight + Theme.GAP + Theme.CONTROL_HEIGHT
                + (shared.isEmpty() ? 0 : Theme.GAP + shared.size() * fileRow);
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 2, Theme.SURFACE);
        int innerX = x + Theme.PADDING;
        int rowY = y + Theme.PADDING;
        rowY += canvas.text(help, innerX, rowY, inner, Theme.TEXT_MUTED) + Theme.GAP;
        int half = (inner - Theme.GAP) / 2;
        canvas.button(innerX, rowY, half, "Abrir pasta", false, (mx, b) -> attempt(() -> {
            if (!Desktops.open(profiles.sharedDirectory())) {
                report.accept("Não foi possível abrir a pasta: " + profiles.sharedDirectory());
            }
        }));
        canvas.button(innerX + half + Theme.GAP, rowY, inner - half - Theme.GAP, "Atualizar", false,
                (mx, b) -> reload());
        rowY += Theme.CONTROL_HEIGHT + Theme.GAP;
        int button = canvas.buttonWidth("Importar");
        for (String file : shared) {
            canvas.font.drawString(fit(canvas, file, inner - button - Theme.GAP), innerX, rowY + 3, Theme.TEXT);
            canvas.button(innerX + inner - button, rowY, button, "Importar", false, (mx, b) -> attempt(
                    () -> report.accept("Importado como " + profiles.importShared(file)
                            + ". AutoGG e AutoText vêm desligados.")));
            rowY += fileRow;
        }
        return height;
    }

    private void create() {
        attempt(() -> {
            profiles.create(newName.get(), copyCurrent);
            report.accept("Perfil criado: " + newName.get().trim());
            newName.set("");
        });
    }

    private void duplicate(String source) {
        attempt(() -> {
            String base = source.length() > 22 ? source.substring(0, 22) : source;
            String target = base + " copia";
            for (int i = 2; contains(target); i++) {
                target = base + " copia " + i;
            }
            profiles.duplicate(source, target);
            report.accept("Perfil duplicado: " + target);
            open = null;
        });
    }

    private boolean contains(String candidate) {
        for (String existing : names) {
            if (existing.equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    private void attempt(Operation operation) {
        try {
            operation.run();
            reload();
        } catch (IllegalArgumentException e) {
            report.accept(e.getMessage());
        } catch (IOException e) {
            fail(e);
        }
    }

    private void fail(IOException e) {
        LogManager.getLogger("YinClient").error("Falha em operação de perfil", e);
        report.accept("Falha ao acessar os arquivos de perfil. Veja o log.");
    }
}
