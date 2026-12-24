package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.GlobalChatHud;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.render.Theme;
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
    private static final int LEFT = 2;
    private static final int TEXT_X = 4;
    private static final int ROW = 9;
    private static final int STAFF_COLOR = 0xFFE5636B;
    private static final int TAB_KEY = 258;

    private static Platform platform;
    private static GlobalChat chat;
    private static GlobalChatHud options;
    /** Volta para o chat do servidor que abriu as abas do Yin. */
    private static Object serverChat;
    private static Object gameScreen;
    private static java.util.function.Supplier<String> gameTyped = () -> "";
    private static boolean pointerDown = true;
    private static boolean rightDown;
    private static final String CLOSE = "fechar";
    /** Última aba usada, para a tecla do chat voltar a ela. */
    private static String lastTab = SERVER;
    /** Chat do jogo recém-aberto pela tecla, a trocar pela aba no próximo tick. */
    private static Object pending;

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
    /** As mensagens enviadas, para as setas de cima e de baixo. */
    private static final List<String> SENT = new ArrayList<>();
    private int recall = SENT.size();
    /** Onde se escreve dentro do texto. */
    private int cursor;
    private long typedAt;
    private int screenWidth;
    /** Aberta só para o assistente ou o menu de uma aba: ao fechá-los, volta ao chat do servidor. */
    private boolean closeWithStudio;

    private YinChatView(String tab, String text) {
        this.tab = tab;
        this.input = new StringBuilder(text == null ? "" : text);
        this.cursor = input.length();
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
        list.add(new String[]{SERVER, "Servidor \u270E"});
        if (chat.windows.pinned(false)) {
            list.add(new String[]{GlobalChat.GLOBAL, label(GlobalChat.GLOBAL)});
        }
        if (chat.isStaff() && chat.windows.pinned(true)) {
            list.add(new String[]{GlobalChat.STAFF, label(GlobalChat.STAFF)});
        }
        if (chat.windows.canCreate()) {
            list.add(new String[]{"+", "+"});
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

    /** As abas retas, iguais no chat do servidor e na tela do Yin; a ativa leva a linha da cor do chat. */
    private static void drawTabs(Canvas canvas, List<String[]> strip, String current, int mouseX, int mouseY,
            int height, int shift, List<int[]> boxes, List<String> ids) {
        int top = tabTop(height);
        int x = LEFT + shift;
        for (String[] entry : strip) {
            String id = entry[0];
            int w = canvas.textWidth(ChatText.plain(entry[1], 40)) + 12;
            boolean on = id.equals(current);
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + TAB_HEIGHT;
            canvas.fill(x, top, w, TAB_HEIGHT, on || hover ? 0xB0000000 : 0x80000000);
            if (on) {
                canvas.fill(x, top + TAB_HEIGHT - 1, w, 1, accent(id));
            }
            canvas.rich(platform.rich(entry[1]), x + 6, top + 3, on ? Theme.TEXT : Theme.TEXT_MUTED, true);
            boxes.add(new int[]{x, top, x + w, top + TAB_HEIGHT});
            ids.add(id);
            x += w + 2;
        }
    }

    /** Desenha e atende as abas sobre o chat do servidor, a cada quadro em que ele está aberto. */
    public static void serverTabs(Canvas canvas, int width, int height, int[] pointer) {
        boolean down = pointer != null && (pointer[2] & 1) != 0;
        boolean pressed = down && !pointerDown;
        boolean right = pointer != null && (pointer[2] & 2) != 0;
        boolean rightPressed = right && !rightDown;
        // Sem chat aberto conta como apertado: o clique que o abriu não vale.
        pointerDown = pointer == null || down;
        rightDown = pointer == null || right;
        if (pointer == null || yinOpen() || chat == null || !chat.isEnabled() || chat.windows.overlayOpen()) {
            return;
        }
        List<int[]> boxes = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        // As abas acompanham o chat arrastado.
        int moveX = com.yinclient.staff.client.ChatWindows.shiftX();
        int moveY = com.yinclient.staff.client.ChatWindows.shiftY();
        drawTabs(canvas, tabs(), SERVER, pointer[0], pointer[1], height + moveY, moveX, boxes, ids);
        int[] first = boxes.isEmpty() ? null : boxes.get(0);
        boolean handle = first != null && pointer[0] >= first[0] && pointer[0] < first[2] - 14
                && pointer[1] >= first[1] && pointer[1] < first[3] && !chat.windows.covers(pointer[0], pointer[1]);
        chat.windows.dragServer(down, pointer[0], pointer[1], handle, width, height);
        chat.windows.resizeServer(new ChatPaint(canvas, platform), down, pointer[0], pointer[1], height);
        if (!pressed && !rightPressed || chat.windows.covers(pointer[0], pointer[1])) {
            return;
        }
        for (int i = 0; i < boxes.size(); i++) {
            int[] box = boxes.get(i);
            if (pointer[0] >= box[0] && pointer[0] < box[2] && pointer[1] >= box[1] && pointer[1] < box[3]) {
                if (SERVER.equals(ids.get(i))) {
                    serverMenu(box, pointer[0], pointer[1], rightPressed);
                } else if (pressed) {
                    openTab(ids.get(i), gameTyped.get(), gameScreen);
                }
                return;
            }
        }
    }

    /** O lápis da aba "Servidor" (ou o botão direito nela) abre o menu dela. */
    private static boolean serverMenu(int[] box, int mouseX, int mouseY, boolean right) {
        if (!right && mouseX < box[2] - 14) {
            return false;
        }
        chat.windows.serverMenu(mouseX, mouseY);
        return true;
    }

    private static boolean yinOpen() {
        return Hooks.yinChatOpen;
    }

    /** O chat do servidor abriu: guarda a tela e o que se escreve nela. */
    public static void gameChat(Object screen, java.util.function.Supplier<String> typed) {
        gameScreen = screen;
        gameTyped = typed;
    }

    /** O chat do jogo abriu com a caixa vazia (comandos com "/" continuam nele). */
    public static void gameChatOpened(Object screen, String typed) {
        if (chat != null && chat.isEnabled() && options.keyOpensLastTab() && !SERVER.equals(lastTab)
                && chat.windows.pinned(GlobalChat.STAFF.equals(lastTab))
                && (typed == null || typed.isEmpty())) {
            pending = screen;
        }
    }

    public static void openPending() {
        if (pending != null) {
            Object screen = pending;
            pending = null;
            String id = GlobalChat.STAFF.equals(lastTab) && !chat.isStaff() ? GlobalChat.GLOBAL : lastTab;
            openTab(id, "", screen);
        }
    }

    /** Chamado pelos botões do chat do servidor. */
    public static void openTab(String id, String text, Object backToServer) {
        serverChat = backToServer;
        if ("+".equals(id)) {
            chat.windows.newTab(0, true);
            studio();
            return;
        }
        lastTab = id;
        if (!SERVER.equals(id)) {
            platform.open(new YinChatView(id, text));
        }
    }

    /** A tela por trás do assistente e do menu das abas, quando o pedido vem de uma janela. */
    public static void openStudio() {
        serverChat = gameScreen;
        studio();
    }

    private static void studio() {
        YinChatView view = new YinChatView(GlobalChat.GLOBAL, "");
        view.closeWithStudio = true;
        platform.open(view);
    }

    private void switchTo(String id) {
        if (CLOSE.equals(id)) {
            chat.windows.unpin(GlobalChat.STAFF.equals(tab));
            switchTo(SERVER);
            return;
        }
        if ("+".equals(id)) {
            selected = null;
            chat.windows.newTab(0, true);
            return;
        }
        if (id.equals(tab)) {
            return;
        }
        lastTab = id;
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

    /** Cor de cada chat: a equipe é sempre vermelha, o Global segue a opção do usuário. */
    private static int accent(String id) {
        return GlobalChat.STAFF.equals(id) ? STAFF_COLOR : SERVER.equals(id) ? 0xFF8D94A8
                : 0xFF000000 | options.accent();
    }

    /** Largura das faixas de mensagem. */
    private static int panelWidth(int screenWidth) {
        return Math.min(options.chatWidth() + 2 * TEXT_X, screenWidth - 2 * LEFT);
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        Hooks.yinChatOpen = true;
        Hooks.chatStudio = closeWithStudio;
        if (closeWithStudio) {
            // O menu e o assistente abrem por cima do chat do servidor, sem trocar para o Yin Global.
            screenWidth = width;
            if (chat.windows.overlayOpen()) {
                drawTabs(canvas, tabs(), SERVER, -1, -1,
                        height + com.yinclient.staff.client.ChatWindows.shiftY(),
                        com.yinclient.staff.client.ChatWindows.shiftX(), new ArrayList<>(), new ArrayList<>());
                canvas.raise();
                chat.windows.paintOverlay(new ChatPaint(canvas, platform), width, height, mouseX, mouseY,
                        chat.isStaff());
                canvas.pop();
            } else {
                closeWithStudio = false;
                String chosen = chat.windows.takeOpened();
                switchTo(chosen != null ? chosen : SERVER);
            }
            return;
        }
        chat.viewing(tab);
        if (GlobalChat.STAFF.equals(tab) && !chat.isStaff()) {
            switchTo(GlobalChat.GLOBAL);
            return;
        }
        screenWidth = width;
        int accent = accent(tab);
        // Caixa de texto, como a do jogo.
        canvas.fill(LEFT, height - 14, width - 2 * LEFT, 12, 0x80000000);
        String typed = input.toString();
        cursor = Math.min(cursor, typed.length());
        int room = width - 2 * TEXT_X - 6;
        // O texto rola para o cursor ficar sempre à vista.
        int from = 0;
        while (canvas.textWidth(typed.substring(from, cursor)) > room) {
            from++;
        }
        String visible = typed.substring(from);
        while (canvas.textWidth(visible) > room) {
            visible = visible.substring(0, visible.length() - 1);
        }
        if (typed.isEmpty()) {
            canvas.text(GlobalChat.STAFF.equals(tab) ? "Mensagem para a equipe... (/ajuda)"
                    : "Mensagem para o Global... (/ajuda)", TEXT_X + 8, height - 12, Theme.TEXT_MUTED, true);
        } else {
            canvas.text(visible, TEXT_X, height - 12, 0xFFE0E0E0, true);
        }
        // Pisca pelo relógio, não pelos quadros; fica aceso enquanto se digita.
        long now = System.currentTimeMillis();
        if (now - typedAt < 500 || now / 500 % 2 == 0) {
            int at = TEXT_X + canvas.textWidth(typed.substring(from, cursor));
            if (cursor == typed.length()) {
                canvas.text("_", at, height - 12, 0xFFE0E0E0, true);
            } else {
                canvas.fill(at - 1, height - 13, 1, 10, 0xFFE0E0E0);
            }
        }
        // Mensagens, de baixo para cima, cada uma na sua faixa como no chat do servidor.
        int panel = panelWidth(width);
        int top = tabTop(height);
        int bottom = top - 3;
        int maxRows = Math.max(1, Math.min(18, (bottom - 4) / ROW));
        List<String> wrapped = new ArrayList<>();
        List<GlobalChat.Line> owners = new ArrayList<>();
        for (GlobalChat.Line line : chat.shown(tab)) {
            for (String part : wrap(canvas, line.text, panel - 2 * TEXT_X)) {
                wrapped.add(part);
                owners.add(line);
            }
        }
        scroll = Math.max(0, Math.min(scroll, wrapped.size() - maxRows));
        rows.clear();
        rowLines.clear();
        int shown = Math.min(maxRows, wrapped.size());
        // A opacidade é a da opção; o módulo Chat Background vale aqui também.
        int back = Hooks.chatBackground(options.background());
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * ROW;
            GlobalChat.Line line = owners.get(index);
            boolean chosen = selected != null && line.at == selected.at
                    && line.text.endsWith(selected.text.substring(Math.max(0, selected.text.length() - 20)));
            boolean hover = selected == null && mouseX >= LEFT && mouseX < LEFT + panel && mouseY >= y
                    && mouseY < y + ROW;
            if (back >>> 24 != 0) {
                canvas.fill(LEFT, y, panel, ROW, back);
            }
            if (chosen || hover) {
                canvas.fill(LEFT, y, panel, ROW, chosen ? 0x38FFFFFF : 0x18FFFFFF);
            }
            canvas.rich(platform.rich(wrapped.get(index)), TEXT_X, y + 1, 0xFFFFFFFF, true);
            rows.add(new int[]{y, y + ROW});
            rowLines.add(line);
        }
        if (wrapped.isEmpty()) {
            canvas.text(chat.isEnabled() ? "Nenhuma mensagem ainda." : "Ligue o módulo Global Chat.",
                    TEXT_X, bottom - ROW, Theme.TEXT_MUTED, true);
        } else if (scroll > 0) {
            canvas.text("rolado " + scroll, TEXT_X, bottom - (shown + 1) * ROW, Theme.TEXT_MUTED, true);
        }
        tabBoxes.clear();
        tabIds.clear();
        List<String[]> strip = tabs();
        if (!SERVER.equals(tab)) {
            boolean staff = GlobalChat.STAFF.equals(tab);
            // Aberta por outro caminho sem estar na barra: aparece enquanto está na tela.
            if (!chat.windows.pinned(staff)) {
                int at = !strip.isEmpty() && "+".equals(strip.get(strip.size() - 1)[0]) ? strip.size() - 1
                        : strip.size();
                strip.add(at, new String[]{tab, label(tab)});
            }
            if (chat.windows.pinned(staff)) {
                strip.add(new String[]{CLOSE, "Fechar"});
            }
        }
        drawTabs(canvas, strip, tab, mouseX, mouseY, height, 0, tabBoxes, tabIds);
        drawMenu(canvas, width, height, mouseX, mouseY);
        if (chat.windows.overlayOpen()) {
            canvas.raise();
            chat.windows.paintOverlay(new ChatPaint(canvas, platform), width, height, mouseX, mouseY,
                    chat.isStaff());
            canvas.pop();
        }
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
        canvas.fill(x, y, w, h, 0xE0000000);
        canvas.text(title, x + 6, y + 4, accent(tab), true);
        canvas.fill(x + 1, y + 13, w - 2, 1, Theme.BORDER);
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
    public static List<String> wrap(Canvas canvas, String text, int width) {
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
        if (chat.windows.overlayOpen()) {
            if (button == 0) {
                chat.windows.overlayClick(mouseX, mouseY);
            }
            return;
        }
        for (int i = 0; i < tabBoxes.size(); i++) {
            int[] box = tabBoxes.get(i);
            if (mouseX >= box[0] && mouseX < box[2] && mouseY >= box[1] && mouseY < box[3]) {
                if (!SERVER.equals(tabIds.get(i)) || !serverMenu(box, mouseX, mouseY, button == 1)) {
                    switchTo(tabIds.get(i));
                }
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
                    cursor = input.length();
                } else {
                    chat.submit(tab, action.command);
                }
                selected = null;
                return;
            }
        }
        if (chat.windows.covers(mouseX, mouseY)) {
            return;
        }
        if (selected != null) {
            // Clique fora do menu só o fecha.
            selected = null;
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1] && mouseX >= LEFT && mouseX < LEFT + panelWidth(screenWidth)) {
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
        if (chat.windows.overlayOpen()) {
            if (kind == Key.ESCAPE) {
                chat.windows.closeOverlay();
            } else if (kind == Key.ENTER) {
                chat.windows.overlayEnter();
            } else if (kind == Key.BACKSPACE) {
                chat.windows.erase();
            } else if (kind == Key.PASTE) {
                chat.windows.type(platform.clipboard());
            }
            return true;
        }
        typedAt = System.currentTimeMillis();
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
                    SENT.remove(text);
                    SENT.add(text);
                    recall = SENT.size();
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
                if (cursor > 0) {
                    // 9: um emoji ocupa duas posições e sai inteiro.
                    int start = input.offsetByCodePoints(cursor, -1);
                    input.delete(start, cursor);
                    cursor = start;
                }
                return true;
            case DELETE:
                if (cursor < input.length()) {
                    input.delete(cursor, input.offsetByCodePoints(cursor, 1));
                }
                return true;
            case LEFT:
                cursor = cursor > 0 ? input.offsetByCodePoints(cursor, -1) : 0;
                return true;
            case RIGHT:
                cursor = cursor < input.length() ? input.offsetByCodePoints(cursor, 1) : cursor;
                return true;
            case PASTE:
                typed(platform.clipboard());
                return true;
            case UP:
            case DOWN:
                recall = Math.max(0, Math.min(SENT.size(), recall + (kind == Key.UP ? -1 : 1)));
                input.setLength(0);
                input.append(recall < SENT.size() ? SENT.get(recall) : "");
                cursor = input.length();
                return true;
            default:
                if (code == TAB_KEY) {
                    List<String[]> all = tabs();
                    for (int i = 0; i < all.size(); i++) {
                        if (all.get(i)[0].equals(tab)) {
                            String next = all.get((i + 1) % all.size())[0];
                            switchTo("+".equals(next) ? SERVER : next);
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
        typedAt = System.currentTimeMillis();
        if (chat.windows.overlayOpen()) {
            chat.windows.type(text);
            return;
        }
        for (char c : text.toCharArray()) {
            if (c >= ' ' && c != 127 && input.length() < 300) {
                input.insert(cursor++, c);
            }
        }
    }

    @Override
    public void closed() {
        Hooks.yinChatOpen = false;
        Hooks.chatStudio = false;
        chat.viewing(null);
        chat.windows.closeOverlay();
    }
}
