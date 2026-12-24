package com.yinclient.ui.staff;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.utility.GlobalChatModule;
import com.yinclient.staff.client.ChatWindows;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.common.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Abas Global e Staff do chat do Yin. As abas aparecem em cima do chat do servidor (ver
 * {@code MixinGuiChat}); clicar numa mensagem mostra as ações de moderação para o cargo de quem vê.
 */
public class YinChatScreen extends GuiScreen {

    private static final int TAB_HEIGHT = 13;
    private static final int LEFT = 4;
    private static final int PAD = 6;
    /** Altura de linha e margem do chat do próprio jogo. */
    private static final int ROW = 9;
    private static final int TEXT_X = 4;
    private static final int STAFF_COLOR = 0xFFE5636B;

    private final String tab;
    private GuiTextField input;
    private final String startText;
    private int scroll;
    private int recall = -1;
    /** Aberta só para o assistente ou o menu de uma aba: ao fechá-los, volta ao chat do servidor. */
    private boolean closeWithStudio;
    /** Mensagem com o menu aberto e onde o menu foi aberto. */
    private GlobalChat.Line selected;
    private int menuX;
    private int menuY;
    private List<GlobalChat.Action> actions = new ArrayList<GlobalChat.Action>();
    /** Linhas desenhadas no último quadro, de baixo para cima, com a mensagem de cada uma. */
    private final List<int[]> rows = new ArrayList<int[]>();
    private final List<GlobalChat.Line> rowLines = new ArrayList<GlobalChat.Line>();
    private final List<int[]> buttons = new ArrayList<int[]>();

    public YinChatScreen(String tab, String startText) {
        this.tab = tab;
        this.startText = startText == null ? "" : startText;
    }

    private static GlobalChat chat() {
        return ClientCore.getInstance().getGlobalChat();
    }

    private static GlobalChatModule options() {
        return ClientCore.getInstance().getChatModule();
    }

    // ---------- Abas, desenhadas também em cima do chat do servidor ----------

    private static String[] tabs(GlobalChat chat) {
        return chat.isStaff() ? new String[]{"servidor", GlobalChat.GLOBAL, GlobalChat.STAFF}
                : new String[]{"servidor", GlobalChat.GLOBAL};
    }

    /** As abas e, depois delas, o "+" de um chat à parte. */
    private static String[] strip(GlobalChat chat) {
        // Só o servidor, o que foi escolhido no "+" e o próprio "+".
        List<String> ids = new ArrayList<String>();
        for (String id : tabs(chat)) {
            if ("servidor".equals(id) || chat.windows.pinned(GlobalChat.STAFF.equals(id))) {
                ids.add(id);
            }
        }
        net.minecraft.client.gui.GuiScreen open = Minecraft.getMinecraft().currentScreen;
        String current = open instanceof YinChatScreen ? ((YinChatScreen) open).tab : null;
        if (current != null && !ids.contains(current)) {
            ids.add(current);
        }
        if (chat.windows.canCreate()) {
            ids.add("+");
        }
        if (current != null) {
            boolean staff = GlobalChat.STAFF.equals(current);
            if (chat.windows.pinned(staff)) {
                ids.add("fechar");
            }
        }
        return ids.toArray(new String[0]);
    }

    private static String label(String id) {
        if ("+".equals(id)) {
            return "+";
        }
        if ("servidor".equals(id)) {
            return "Servidor \u270E";
        }
        if ("fechar".equals(id)) {
            return "Fechar";
        }
        return GlobalChat.STAFF.equals(id) ? "Staff" : "Yin Global";
    }

    /** Cor de cada chat: a equipe é sempre vermelha, o Global segue a opção do usuário. */
    private static int accent(String id) {
        return GlobalChat.STAFF.equals(id) ? STAFF_COLOR : !GlobalChat.GLOBAL.equals(id) ? 0xFF8D94A8
                : 0xFF000000 | options().accent();
    }

    private static String unread(GlobalChat chat, String id) {
        int count = GlobalChat.GLOBAL.equals(id) || GlobalChat.STAFF.equals(id) ? chat.unread(id) : 0;
        return count > 0 ? String.valueOf(Math.min(count, 99)) : "";
    }

    private static int tabWidth(FontRenderer font, GlobalChat chat, String id) {
        String count = unread(chat, id);
        return font.getStringWidth(label(id)) + 18 + (count.isEmpty() ? 0 : font.getStringWidth(count) + 9);
    }

    /** Topo das abas: logo acima da caixa de texto, longe do HUD e das linhas do chat. */
    public static int tabTop(int screenHeight) {
        return screenHeight - 14 - TAB_HEIGHT;
    }

    public static void drawTabs(FontRenderer font, String current, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled()) {
            return;
        }
        int top = tabTop(screenHeight) + movedY();
        int x = LEFT + movedX();
        for (String id : strip(chat)) {
            int width = tabWidth(font, chat, id);
            boolean on = id.equals(current);
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + TAB_HEIGHT;
            int accent = accent(id);
            drawRect(x, top, x + width, top + TAB_HEIGHT, on || hover ? 0xB0000000 : 0x80000000);
            if (on) {
                drawRect(x, top + TAB_HEIGHT - 1, x + width, top + TAB_HEIGHT, accent);
            }
            font.drawStringWithShadow(label(id), x + 9, top + 3, on ? 0xFFFFFF : 0xAAAAAA);
            String count = unread(chat, id);
            if (!count.isEmpty()) {
                int badge = font.getStringWidth(count) + 6;
                drawRect(x + width - badge - 3, top + 2, x + width - 3, top + TAB_HEIGHT - 2, accent);
                font.drawString(count, x + width - badge, top + 3, 0xFFFFFFFF);
            }
            x += width + 3;
        }
    }

    /** @return a aba no ponto, ou {@code null} */
    public static String tabAt(FontRenderer font, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        int top = tabTop(screenHeight) + movedY();
        if (chat == null || !chat.isEnabled() || mouseY < top || mouseY >= top + TAB_HEIGHT) {
            return null;
        }
        int x = LEFT + movedX();
        for (String id : strip(chat)) {
            int width = tabWidth(font, chat, id);
            if (mouseX >= x && mouseX < x + width) {
                return id;
            }
            x += width + 3;
        }
        return null;
    }

    private static boolean overServerChat() {
        net.minecraft.client.gui.GuiScreen open = Minecraft.getMinecraft().currentScreen;
        return open instanceof GuiChat
                || open instanceof YinChatScreen && ((YinChatScreen) open).closeWithStudio;
    }

    /** As abas acompanham o chat arrastado, só sobre o chat do servidor. */
    private static int movedX() {
        return overServerChat() ? ChatWindows.shiftX() : 0;
    }

    private static int movedY() {
        return overServerChat() ? ChatWindows.shiftY() : 0;
    }

    /** A cada quadro do chat do servidor: puxar a aba "Servidor" leva o chat. */
    public static void dragServer(FontRenderer font, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled()) {
            return;
        }
        boolean handle = "servidor".equals(tabAt(font, mouseX, mouseY, screenHeight))
                && mouseX < LEFT + movedX() + tabWidth(font, chat, "servidor") - 18
                && !chat.windows.covers(mouseX, mouseY);
        chat.windows.dragServer(org.lwjgl.input.Mouse.isButtonDown(0), mouseX, mouseY, handle, screenWidth,
                screenHeight);
        chat.windows.resizeServer(new ChatPaint(), org.lwjgl.input.Mouse.isButtonDown(0), mouseX, mouseY,
                screenHeight);
    }

    /** O lápis da aba "Servidor" (ou o botão direito nela) abre o menu dela. */
    public static boolean serverMenuAt(FontRenderer font, int mouseX, int mouseY, int screenHeight, int button) {
        if (!"servidor".equals(tabAt(font, mouseX, mouseY, screenHeight))
                || button != 1 && mouseX < LEFT + movedX() + tabWidth(font, chat(), "servidor") - 18) {
            return false;
        }
        chat().windows.serverMenu(mouseX, mouseY);
        return true;
    }

    /** Aba escolhida por último: o servidor, o Yin Global ou o Staff. */
    private static String lastTab = "servidor";

    public static String lastTab() {
        GlobalChat chat = chat();
        // Aba fechada da barra não reabre com a tecla do chat.
        if (chat != null && !"servidor".equals(lastTab) && !chat.windows.pinned(GlobalChat.STAFF.equals(lastTab))) {
            return "servidor";
        }
        // Quem saiu da equipe cai no Global.
        return GlobalChat.STAFF.equals(lastTab) && (chat == null || !chat.isStaff()) ? GlobalChat.GLOBAL : lastTab;
    }

    /** Abre a aba pedida; a do servidor volta para o chat normal. */
    public static void open(String id, String text) {
        if ("+".equals(id)) {
            chat().windows.newTab(0, true);
            openStudio();
            return;
        }
        lastTab = id;
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen("servidor".equals(id) ? new GuiChat(text == null ? "" : text) : new YinChatScreen(id, text));
    }

    /** A tela por trás do assistente e do menu das abas, aberta a partir do chat do servidor. */
    public static void openStudio() {
        YinChatScreen screen = new YinChatScreen(GlobalChat.GLOBAL, "");
        screen.closeWithStudio = true;
        Minecraft.getMinecraft().displayGuiScreen(screen);
    }

    // ---------- Tela ----------

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        input = new GuiTextField(0, fontRendererObj, TEXT_X, height - 12, width - 2 * TEXT_X, 12);
        input.setMaxStringLength(300);
        input.setEnableBackgroundDrawing(false);
        input.setFocused(true);
        input.setCanLoseFocus(false);
        input.setText(startText);
        chat().viewing(closeWithStudio ? null : tab);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        chat().viewing(null);
        chat().windows.closeOverlay();
        // Os chats à parte se editam aqui: grava o perfil como o menu faz.
        ClientCore.getInstance().getProfiles().save();
    }

    @Override
    public void updateScreen() {
        input.updateCursorCounter();
        if (GlobalChat.STAFF.equals(tab) && !chat().isStaff()) {
            open(GlobalChat.GLOBAL, input.getText());
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** Largura do painel de mensagens. */
    private int panelWidth() {
        return Math.min(options().chatWidth(), width - 2 * (LEFT + PAD)) + 2 * PAD;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        GlobalChat chat = chat();
        if (closeWithStudio) {
            // O menu e o assistente abrem por cima do chat do servidor, sem trocar para o Yin Global.
            if (chat.windows.overlayOpen()) {
                drawTabs(fontRendererObj, "servidor", -1, -1, height);
                chat.windows.paintOverlay(new ChatPaint(), width, height, mouseX, mouseY, chat.isStaff());
            } else {
                String chosen = chat.windows.takeOpened();
                open(chosen == null ? "servidor" : chosen, "");
            }
            return;
        }
        int accent = accent(tab);
        drawRect(2, height - 14, width - 2, height - 2, Integer.MIN_VALUE);
        input.drawTextBox();
        if (input.getText().isEmpty()) {
            fontRendererObj.drawString(GlobalChat.STAFF.equals(tab) ? "Mensagem para a equipe... (/ajuda)"
                    : "Mensagem para o Global... (/ajuda)", TEXT_X + 8, height - 11, 0x808080);
        }
        int panel = panelWidth();
        int chatWidth = panel - 2 * PAD;
        int bottom = tabTop(height) - 3;
        int maxRows = Math.max(1, Math.min(20, (bottom - 4) / ROW));
        List<String> wrapped = new ArrayList<String>();
        List<GlobalChat.Line> owners = new ArrayList<GlobalChat.Line>();
        for (GlobalChat.Line line : chat.shown(tab)) {
            for (String part : fontRendererObj.listFormattedStringToWidth(ChatText.legacyOnly(line.text), chatWidth)) {
                wrapped.add(part);
                owners.add(line);
            }
        }
        scroll = Math.max(0, Math.min(scroll, wrapped.size() - maxRows));
        rows.clear();
        rowLines.clear();
        int shown = Math.min(maxRows, wrapped.size());
        // O mesmo fundo por linha do chat do servidor, com o módulo Chat Background valendo aqui também.
        int back = ClientCore.getInstance().getModules().chatBackground(options().background());
        if (scroll > 0) {
            drawRect(2, bottom - (shown + 1) * ROW, 2 + panel, bottom - shown * ROW, back);
            fontRendererObj.drawStringWithShadow("§7rolado " + scroll, TEXT_X, bottom - (shown + 1) * ROW + 1, 0xFFFFFF);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * ROW;
            GlobalChat.Line line = owners.get(index);
            boolean chosen = selected != null && line.at == selected.at
                    && line.text.endsWith(selected.text.substring(Math.max(0, selected.text.length() - 20)));
            boolean hover = selected == null && mouseX >= 2 && mouseX < 2 + panel && mouseY >= y
                    && mouseY < y + ROW;
            if (back >>> 24 != 0) {
                drawRect(2, y, 2 + panel, y + ROW, back);
            }
            if (chosen || hover) {
                drawRect(2, y, 2 + panel, y + ROW, chosen ? 0x38FFFFFF : 0x18FFFFFF);
            }
            com.yinclient.render.RoleBadge.chatLine(fontRendererObj, wrapped.get(index), TEXT_X, y + 1);
            rows.add(new int[]{y, y + ROW});
            rowLines.add(line);
        }
        if (wrapped.isEmpty()) {
            drawRect(2, bottom - ROW, 2 + panel, bottom, back);
            fontRendererObj.drawStringWithShadow(chat.isEnabled() ? "§7Nenhuma mensagem ainda."
                    : "§7Ligue o módulo Global Chat.", TEXT_X, bottom - ROW + 1, 0xFFFFFF);
        }
        drawTabs(fontRendererObj, tab, mouseX, mouseY, height);
        drawMenu(mouseX, mouseY);
        if (chat.windows.overlayOpen()) {
            chat.windows.paintOverlay(new ChatPaint(), width, height, mouseX, mouseY, chat.isStaff());
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** Menu suspenso ao lado do cursor, sempre dentro da tela. */
    private void drawMenu(int mouseX, int mouseY) {
        buttons.clear();
        if (selected == null || actions.isEmpty()) {
            return;
        }
        String title = selected.user == null ? "Mensagem" : selected.user;
        int w = fontRendererObj.getStringWidth(title) + 12;
        for (GlobalChat.Action action : actions) {
            w = Math.max(w, fontRendererObj.getStringWidth(action.label) + 16);
        }
        int h = 14 + actions.size() * 12 + 2;
        int x = Math.max(2, Math.min(menuX, width - w - 2));
        int y = Math.max(2, Math.min(menuY - h, tabTop(height) - 2 - h));
        drawRect(x, y, x + w, y + h, 0xE0000000);
        fontRendererObj.drawStringWithShadow("§l" + title, x + 6, y + 4, accent(tab));
        drawRect(x + 1, y + 13, x + w - 1, y + 14, 0x40FFFFFF);
        for (int i = 0; i < actions.size(); i++) {
            GlobalChat.Action action = actions.get(i);
            int top = y + 14 + i * 12;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + 12;
            if (hover) {
                drawRect(x + 1, top, x + w - 1, top + 12, 0x30FFFFFF);
            }
            fontRendererObj.drawStringWithShadow(action.label, x + 8, top + 2,
                    action.danger ? 0xFF6B6B : action.copy ? 0xAAAAAA : 0xFFFFFF);
            buttons.add(new int[]{x, top, x + w, top + 12, i});
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        if (chat().windows.overlayOpen()) {
            if (button == 0) {
                chat().windows.overlayClick(mouseX, mouseY);
            }
            return;
        }
        if (serverMenuAt(fontRendererObj, mouseX, mouseY, height, button)) {
            return;
        }
        String other = tabAt(fontRendererObj, mouseX, mouseY, height);
        if (other != null) {
            if ("fechar".equals(other)) {
                chat().windows.unpin(GlobalChat.STAFF.equals(tab));
                open("servidor", "");
                return;
            }
            if ("+".equals(other)) {
                selected = null;
                chat().windows.newTab(0, true);
                return;
            }
            if (!other.equals(tab)) {
                open(other, input.getText());
            }
            return;
        }
        for (int[] b : buttons) {
            if (mouseX >= b[0] && mouseX < b[2] && mouseY >= b[1] && mouseY < b[3]) {
                GlobalChat.Action action = actions.get(b[4]);
                if (action.copy) {
                    setClipboardString(action.command);
                } else if (action.fill) {
                    input.setText(action.command);
                } else {
                    chat().submit(tab, action.command);
                }
                selected = null;
                return;
            }
        }
        if (chat().windows.covers(mouseX, mouseY)) {
            return;
        }
        if (selected != null) {
            // Clique fora do menu só o fecha.
            selected = null;
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1] && mouseX >= 2 && mouseX < 2 + panelWidth()) {
                GlobalChat.Line line = rowLines.get(i);
                actions = chat().actions(line);
                selected = actions.isEmpty() ? null : line;
                menuX = mouseX;
                menuY = mouseY;
                return;
            }
        }
        selected = null;
        input.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scroll += wheel > 0 ? (isShiftKeyDown() ? 1 : 7) : (isShiftKeyDown() ? -1 : -7);
            scroll = Math.max(0, scroll);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (chat().windows.overlayOpen()) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                chat().windows.closeOverlay();
            } else if (keyCode == Keyboard.KEY_RETURN) {
                chat().windows.overlayEnter();
            } else if (keyCode == Keyboard.KEY_BACK) {
                chat().windows.erase();
            } else if (isKeyComboCtrlV(keyCode)) {
                chat().windows.type(getClipboardString());
            } else {
                chat().windows.type(String.valueOf(typedChar));
            }
        } else if (keyCode == Keyboard.KEY_ESCAPE && selected != null) {
            selected = null;
        } else if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            String text = input.getText().trim();
            if (!text.isEmpty()) {
                mc.ingameGUI.getChatGUI().addToSentMessages(text);
                chat().submit(tab, text);
            }
            input.setText("");
            scroll = 0;
            // Como o chat normal: mensagem enviada fecha a tela; comandos ficam para ver a resposta.
            if (!text.isEmpty() && !text.startsWith("/") && options().closeOnSend()) {
                mc.displayGuiScreen(null);
            }
        } else if (keyCode == Keyboard.KEY_TAB) {
            // Só as abas que estão na barra.
            List<String> all = new ArrayList<String>(java.util.Arrays.asList(strip(chat())));
            all.retainAll(java.util.Arrays.asList(tabs(chat())));
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).equals(tab)) {
                    open(all.get((i + 1) % all.size()), input.getText());
                    return;
                }
            }
        } else if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            List<String> sent = mc.ingameGUI.getChatGUI().getSentMessages();
            int from = recall < 0 ? sent.size() : recall;
            recall = Math.max(0, Math.min(sent.size(), from + (keyCode == Keyboard.KEY_UP ? -1 : 1)));
            input.setText(recall < sent.size() ? sent.get(recall) : "");
        } else if (keyCode == Keyboard.KEY_PRIOR) {
            scroll += 7;
        } else if (keyCode == Keyboard.KEY_NEXT) {
            scroll = Math.max(0, scroll - 7);
        } else {
            input.textboxKeyTyped(typedChar, keyCode);
        }
    }
}
