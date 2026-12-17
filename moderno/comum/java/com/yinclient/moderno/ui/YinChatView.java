package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.GlobalChatHud;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.common.ChatText;

import java.util.ArrayList;
import java.util.List;

/**
 * Abas Global e Staff do chat do Yin, separadas do chat do servidor. Os botões das abas em cima do
 * chat do servidor vêm de {@code ChatTabsMixin}; clicar numa mensagem mostra as ações de moderação.
 */
public final class YinChatView implements View {

    public static final String SERVER = "servidor";
    private static final int TAB_HEIGHT = 14;
    private static final int TAB_KEY = 258;

    private static Platform platform;
    private static GlobalChat chat;
    private static GlobalChatHud options;
    /** Volta para o chat do servidor que abriu as abas do Yin. */
    private static Object serverChat;

    private final String tab;
    private final StringBuilder input;
    private int scroll;
    /** Mensagem com o menu aberto e onde o menu foi aberto. */
    private GlobalChat.Line selected;
    private int menuX;
    private int menuY;
    private List<GlobalChat.Action> actions = new ArrayList<>();
    private final List<int[]> rows = new ArrayList<>();
    private final List<GlobalChat.Line> rowLines = new ArrayList<>();
    private final List<int[]> buttons = new ArrayList<>();
    private final List<int[]> tabBoxes = new ArrayList<>();
    private final List<String> tabIds = new ArrayList<>();
    private String lastSent = "";
    private int blink;

    private YinChatView(String tab, String text) {
        this.tab = tab;
        this.input = new StringBuilder(text == null ? "" : text);
    }

    /** Topo das abas: logo acima da caixa de texto, longe do HUD e das linhas do chat. */
    public static int tabTop(int screenHeight) {
        return screenHeight - 16 - TAB_HEIGHT - 1;
    }

    public static void attach(Platform game, GlobalChat global, GlobalChatHud module) {
        platform = game;
        chat = global;
        options = module;
    }

    /** As abas para os botões em cima do chat do servidor: {id, nome}. Vazio com o módulo desligado. */
    public static List<String[]> tabs() {
        List<String[]> list = new ArrayList<>();
        if (chat == null || !chat.isEnabled()) {
            return list;
        }
        list.add(new String[]{SERVER, "Servidor"});
        list.add(new String[]{GlobalChat.GLOBAL, label(GlobalChat.GLOBAL)});
        if (chat.isStaff()) {
            list.add(new String[]{GlobalChat.STAFF, label(GlobalChat.STAFF)});
        }
        return list;
    }

    private static String label(String id) {
        if (SERVER.equals(id)) {
            return "Servidor";
        }
        int unread = chat.unread(id);
        String name = GlobalChat.STAFF.equals(id) ? "Staff" : "Yin Global";
        return unread > 0 ? name + " §e" + Math.min(unread, 99) : name;
    }

    /** Chamado pelos botões do chat do servidor. */
    public static void openTab(String id, String text, Object backToServer) {
        serverChat = backToServer;
        if (!SERVER.equals(id)) {
            platform.open(new YinChatView(id, text));
        }
    }

    private void switchTo(String id) {
        if (id.equals(tab)) {
            return;
        }
        if (SERVER.equals(id)) {
            if (serverChat != null) {
                platform.show(serverChat);
            } else {
                platform.open(null);
            }
        } else {
            platform.open(new YinChatView(id, input.toString()));
        }
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        Hooks.yinChatOpen = true;
        chat.viewing(tab);
        if (GlobalChat.STAFF.equals(tab) && !chat.isStaff()) {
            switchTo(GlobalChat.GLOBAL);
            return;
        }
        blink++;
        // Caixa de texto.
        canvas.fill(2, height - 14, width - 4, 12, 0x80000000);
        String typed = input.toString();
        int room = width - 12;
        String visible = typed;
        while (canvas.textWidth(visible) > room && !visible.isEmpty()) {
            visible = visible.substring(1);
        }
        if (typed.isEmpty()) {
            canvas.text(GlobalChat.STAFF.equals(tab) ? "Mensagem para a equipe... (/ajuda)"
                    : "Mensagem para o Global... (/ajuda)", 4, height - 12, 0xFF666666, false);
        } else {
            canvas.text(visible, 4, height - 12, 0xFFFFFFFF, true);
        }
        if (blink / 15 % 2 == 0) {
            canvas.fill(4 + canvas.textWidth(visible), height - 13, 1, 10, 0xFFFFFFFF);
        }
        // Mensagens, de baixo para cima.
        int chatWidth = Math.min(options.chatWidth(), width - 8);
        int background = options.background();
        int top = tabTop(height);
        int bottom = top - 2;
        int maxRows = Math.max(1, (bottom - 4) / 9);
        List<String> wrapped = new ArrayList<>();
        List<GlobalChat.Line> owners = new ArrayList<>();
        for (GlobalChat.Line line : chat.shown(tab)) {
            for (String part : wrap(canvas, line.text, chatWidth)) {
                wrapped.add(part);
                owners.add(line);
            }
        }
        scroll = Math.max(0, Math.min(scroll, wrapped.size() - maxRows));
        rows.clear();
        rowLines.clear();
        int shown = Math.min(maxRows, wrapped.size());
        if (shown > 0 && background >>> 24 != 0) {
            canvas.fill(2, bottom - shown * 9 - 2, chatWidth + 4, shown * 9 + 2, background);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * 9;
            GlobalChat.Line line = owners.get(index);
            boolean inside = mouseX >= 2 && mouseX < 6 + chatWidth && mouseY >= y && mouseY < y + 9;
            if (selected != null && line.at == selected.at && line.text.endsWith(
                    selected.text.substring(Math.max(0, selected.text.length() - 20)))) {
                canvas.fill(2, y, chatWidth + 4, 9, 0x40FFFFFF);
            } else if (selected == null && inside) {
                canvas.fill(2, y, chatWidth + 4, 9, 0x20FFFFFF);
            }
            canvas.rich(platform.rich(wrapped.get(index)), 4, y + 1, 0xFFFFFFFF, true);
            rows.add(new int[]{y, y + 9});
            rowLines.add(line);
        }
        if (wrapped.isEmpty()) {
            canvas.text(chat.isEnabled() ? "Nenhuma mensagem ainda." : "Ligue o módulo Global Chat para usar o chat do Yin.",
                    4, bottom - 10, 0xFFAAAAAA, true);
        }
        // Abas.
        tabBoxes.clear();
        tabIds.clear();
        int x = 2;
        for (String[] entry : tabs()) {
            String id = entry[0];
            int w = canvas.textWidth(ChatText.plain(entry[1], 40)) + 12;
            boolean on = id.equals(tab);
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + TAB_HEIGHT;
            int accent = GlobalChat.STAFF.equals(id) ? 0xFFD04545 : SERVER.equals(id) ? 0xFFBBBBBB : options.accent();
            canvas.fill(x, top, w, TAB_HEIGHT, on ? 0xD0101014 : hover ? 0xB0202026 : 0x90000000);
            if (on || hover) {
                canvas.fill(x, top + TAB_HEIGHT - 1, w, 1, on ? accent : 0x60FFFFFF);
            }
            canvas.rich(platform.rich(entry[1]), x + 6, top + 3, on ? 0xFFFFFFFF : 0xFFAAAAAA, true);
            tabBoxes.add(new int[]{x, top, x + w, top + TAB_HEIGHT});
            tabIds.add(id);
            x += w + 2;
        }
        drawMenu(canvas, width, height, mouseX, mouseY);
    }

    /** Menu suspenso ao lado do cursor, sempre dentro da tela. */
    private void drawMenu(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        buttons.clear();
        if (selected == null || actions.isEmpty()) {
            return;
        }
        String title = selected.user == null ? "Mensagem" : selected.user;
        int w = canvas.textWidth(title) + 12;
        for (GlobalChat.Action action : actions) {
            w = Math.max(w, canvas.textWidth(action.label) + 16);
        }
        int h = 14 + actions.size() * 12 + 2;
        int x = Math.max(2, Math.min(menuX, width - w - 2));
        int y = Math.max(2, Math.min(menuY - h, tabTop(height) - 2 - h));
        canvas.fill(x, y, w, h, 0xFF141418);
        canvas.fill(x, y, w, 1, options.accent());
        canvas.text(title, x + 6, y + 4, 0xFFFFFFFF, true);
        for (int i = 0; i < actions.size(); i++) {
            GlobalChat.Action action = actions.get(i);
            int top = y + 14 + i * 12;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + 12;
            if (hover) {
                canvas.fill(x + 1, top, w - 2, 12, 0x30FFFFFF);
            }
            canvas.text(action.label, x + 8, top + 2,
                    action.danger ? 0xFFFF6B6B : action.copy ? 0xFFAAAAAA : 0xFFFFFFFF, true);
            buttons.add(new int[]{x, top, x + w, top + 12, i});
        }
    }

    /** Quebra a linha na largura, levando as cores de um pedaço para o próximo. */
    private static List<String> wrap(Canvas canvas, String text, int width) {
        List<String> parts = new ArrayList<>();
        String rest = text;
        String carry = "";
        while (!rest.isEmpty()) {
            String line = carry + rest;
            if (canvas.textWidth(ChatText.legacyOnly(line)) <= width) {
                parts.add(line);
                break;
            }
            int cut = rest.length();
            while (cut > 1 && canvas.textWidth(ChatText.legacyOnly(carry + rest.substring(0, cut))) > width) {
                cut--;
            }
            int space = rest.lastIndexOf(' ', cut);
            if (space > 0) {
                cut = space;
            }
            // Não corta no meio de um código de cor.
            while (cut > 1 && cut < rest.length() && (rest.charAt(cut - 1) == '§' || inHexCode(rest, cut))) {
                cut--;
            }
            String piece = carry + rest.substring(0, cut);
            parts.add(piece);
            carry = codes(piece);
            rest = rest.substring(cut).replaceFirst("^ ", "");
        }
        return parts;
    }

    private static boolean inHexCode(String text, int cut) {
        int start = text.lastIndexOf("§#", cut - 1);
        return start >= 0 && cut < start + 8;
    }

    /** A cor e os estilos em vigor no fim do texto. */
    private static String codes(String text) {
        String color = "";
        StringBuilder styles = new StringBuilder();
        for (int i = 0; i < text.length() - 1; i++) {
            if (text.charAt(i) != '§') {
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == '#' && i + 8 <= text.length()) {
                color = text.substring(i, i + 8);
                styles.setLength(0);
            } else if ("0123456789abcdef".indexOf(code) >= 0) {
                color = "§" + code;
                styles.setLength(0);
            } else if (code == 'r') {
                color = "";
                styles.setLength(0);
            } else if ("lmno".indexOf(code) >= 0) {
                styles.append('§').append(code);
            }
        }
        return color + styles;
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        for (int i = 0; i < tabBoxes.size(); i++) {
            int[] box = tabBoxes.get(i);
            if (mouseX >= box[0] && mouseX < box[2] && mouseY >= box[1] && mouseY < box[3]) {
                switchTo(tabIds.get(i));
                return;
            }
        }
        for (int[] b : buttons) {
            if (mouseX >= b[0] && mouseX < b[2] && mouseY >= b[1] && mouseY < b[3]) {
                GlobalChat.Action action = actions.get(b[4]);
                if (action.copy) {
                    platform.clipboard(action.command);
                } else if (action.fill) {
                    input.setLength(0);
                    input.append(action.command);
                } else {
                    chat.submit(tab, action.command);
                }
                selected = null;
                return;
            }
        }
        if (selected != null) {
            // Clique fora do menu só o fecha.
            selected = null;
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1] && mouseX <= 6 + options.chatWidth()) {
                GlobalChat.Line line = rowLines.get(i);
                actions = chat.actions(line);
                selected = actions.isEmpty() ? null : line;
                menuX = mouseX;
                menuY = mouseY;
                return;
            }
        }
        selected = null;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        scroll = Math.max(0, scroll + direction * 3);
    }

    @Override
    public boolean key(int code, Key kind) {
        switch (kind) {
            case ESCAPE:
                if (selected != null) {
                    selected = null;
                } else {
                    platform.open(null);
                }
                return true;
            case ENTER:
                String text = input.toString().trim();
                if (!text.isEmpty()) {
                    lastSent = text;
                    chat.submit(tab, text);
                }
                input.setLength(0);
                scroll = 0;
                // Como o chat normal: mensagem enviada fecha a tela; comandos ficam para ver a resposta.
                if (!text.isEmpty() && !text.startsWith("/") && options.closeOnSend()) {
                    platform.open(null);
                }
                return true;
            case BACKSPACE:
                if (input.length() > 0) {
                    input.setLength(input.length() - 1);
                }
                return true;
            case PASTE:
                typed(platform.clipboard());
                return true;
            case UP:
                input.setLength(0);
                input.append(lastSent);
                return true;
            default:
                if (code == TAB_KEY) {
                    List<String[]> all = tabs();
                    for (int i = 0; i < all.size(); i++) {
                        if (all.get(i)[0].equals(tab)) {
                            switchTo(all.get((i + 1) % all.size())[0]);
                            break;
                        }
                    }
                    return true;
                }
                return false;
        }
    }

    @Override
    public void typed(String text) {
        for (char c : text.toCharArray()) {
            if (c >= ' ' && c != 127 && input.length() < 300) {
                input.append(c);
            }
        }
    }

    @Override
    public void closed() {
        Hooks.yinChatOpen = false;
        chat.viewing(null);
    }
}
