package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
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
    private static final int CHAT_WIDTH = 330;
    private static final int TAB_KEY = 258;

    private static Platform platform;
    private static GlobalChat chat;
    /** Volta para o chat do servidor que abriu as abas do Yin. */
    private static Object serverChat;

    private final String tab;
    private final StringBuilder input;
    private int scroll;
    private String selected;
    private List<GlobalChat.Action> actions = new ArrayList<>();
    private final List<int[]> rows = new ArrayList<>();
    private final List<String> rowUsers = new ArrayList<>();
    private final List<int[]> buttons = new ArrayList<>();
    private final List<int[]> tabBoxes = new ArrayList<>();
    private final List<String> tabIds = new ArrayList<>();
    private String lastSent = "";
    private int blink;

    private YinChatView(String tab, String text) {
        this.tab = tab;
        this.input = new StringBuilder(text == null ? "" : text);
    }

    public static void attach(Platform game, GlobalChat global) {
        platform = game;
        chat = global;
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
        int chatWidth = Math.min(CHAT_WIDTH, width - 8);
        int bottom = height - (selected == null ? 16 : 32);
        int maxRows = Math.max(1, (bottom - TAB_HEIGHT - 8) / 9);
        List<String> wrapped = new ArrayList<>();
        List<String> owners = new ArrayList<>();
        for (GlobalChat.Line line : chat.lines(tab)) {
            for (String part : wrap(canvas, line.text, chatWidth)) {
                wrapped.add(part);
                owners.add(line.user);
            }
        }
        scroll = Math.max(0, Math.min(scroll, wrapped.size() - maxRows));
        rows.clear();
        rowUsers.clear();
        int shown = Math.min(maxRows, wrapped.size());
        if (shown > 0) {
            canvas.fill(2, bottom - shown * 9 - 2, chatWidth + 4, shown * 9 + 2, 0x80000000);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * 9;
            String user = owners.get(index);
            boolean inside = mouseX >= 2 && mouseX < 6 + chatWidth && mouseY >= y && mouseY < y + 9;
            if (user != null && user.equals(selected)) {
                canvas.fill(2, y, chatWidth + 4, 9, 0x40FFFFFF);
            } else if (user != null && inside) {
                canvas.fill(2, y, chatWidth + 4, 9, 0x20FFFFFF);
            }
            canvas.rich(platform.rich(wrapped.get(index)), 4, y + 1, 0xFFFFFFFF, true);
            rows.add(new int[]{y, y + 9});
            rowUsers.add(user);
        }
        if (wrapped.isEmpty()) {
            canvas.text(chat.isEnabled() ? "Nenhuma mensagem ainda." : "Ligue o módulo Global Chat para usar o chat do Yin.",
                    4, bottom - 10, 0xFFAAAAAA, true);
        }
        // Ações para quem falou.
        buttons.clear();
        if (selected != null) {
            int x = 4;
            int y = height - 30;
            canvas.text(selected + ":", x, y + 3, 0xFFFFFFFF, true);
            x += canvas.textWidth(selected + ":") + 6;
            for (int i = 0; i < actions.size(); i++) {
                String text = actions.get(i).label;
                int w = canvas.textWidth(text) + 8;
                boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 13;
                canvas.fill(x, y, w, 13, hover ? 0xE08E44AD : 0xC0202020);
                canvas.text(text, x + 4, y + 3, 0xFFFFFFFF, true);
                buttons.add(new int[]{x, y, x + w, y + 13, i});
                x += w + 3;
            }
        }
        // Abas.
        tabBoxes.clear();
        tabIds.clear();
        int x = 2;
        for (String[] entry : tabs()) {
            String id = entry[0];
            int w = canvas.textWidth(ChatText.plain(entry[1], 40)) + 12;
            boolean on = id.equals(tab);
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= 2 && mouseY < 2 + TAB_HEIGHT;
            int color = on ? (GlobalChat.STAFF.equals(id) ? 0xE0B03030 : 0xE08E44AD) : hover ? 0xC0303030 : 0x90000000;
            canvas.fill(x, 2, w, TAB_HEIGHT, color);
            if (on) {
                canvas.fill(x, 1 + TAB_HEIGHT, w, 1, 0xFFFFFFFF);
            }
            canvas.rich(platform.rich(entry[1]), x + 6, 5, on ? 0xFFFFFFFF : 0xFFAAAAAA, true);
            tabBoxes.add(new int[]{x, 2, x + w, 2 + TAB_HEIGHT});
            tabIds.add(id);
            x += w + 2;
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
                if (action.fill) {
                    input.setLength(0);
                    input.append(action.command);
                } else {
                    chat.submit(tab, action.command);
                }
                selected = null;
                return;
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1]) {
                String user = rowUsers.get(i);
                List<GlobalChat.Action> list = chat.actions(user);
                selected = list.isEmpty() || user.equals(selected) ? null : user;
                actions = list;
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
                platform.open(null);
                return true;
            case ENTER:
                String text = input.toString().trim();
                if (!text.isEmpty()) {
                    lastSent = text;
                    chat.submit(tab, text);
                }
                input.setLength(0);
                scroll = 0;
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
        chat.viewing(null);
    }
}
