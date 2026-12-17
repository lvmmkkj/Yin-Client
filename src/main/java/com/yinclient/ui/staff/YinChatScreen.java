package com.yinclient.ui.staff;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.utility.GlobalChatModule;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.common.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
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

    private static final int TAB_HEIGHT = 12;

    private final String tab;
    private GuiTextField input;
    private final String startText;
    private int scroll;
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

    private static String label(GlobalChat chat, String id) {
        if ("servidor".equals(id)) {
            return "Servidor";
        }
        int unread = chat.unread(id);
        String name = GlobalChat.STAFF.equals(id) ? "Staff" : "Yin Global";
        return unread > 0 ? name + " §e" + Math.min(unread, 99) : name;
    }

    /** Topo das abas: logo acima da caixa de texto, longe do HUD e das linhas do chat. */
    public static int tabTop(int screenHeight) {
        return screenHeight - 16 - TAB_HEIGHT - 1;
    }

    public static void drawTabs(FontRenderer font, String current, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled()) {
            return;
        }
        int top = tabTop(screenHeight);
        int x = 2;
        for (String id : tabs(chat)) {
            String text = label(chat, id);
            int width = font.getStringWidth(text) + 10;
            boolean on = id.equals(current);
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + TAB_HEIGHT;
            int accent = GlobalChat.STAFF.equals(id) ? 0xFFD04545 : "servidor".equals(id) ? 0xFFBBBBBB
                    : 0xFF000000 | options().accent();
            Gui.drawRect(x, top, x + width, top + TAB_HEIGHT, on ? 0xD0101014 : hover ? 0xB0202026 : 0x90000000);
            if (on || hover) {
                Gui.drawRect(x, top + TAB_HEIGHT - 1, x + width, top + TAB_HEIGHT, on ? accent : 0x60FFFFFF);
            }
            font.drawStringWithShadow(text, x + 5, top + 2, on ? 0xFFFFFF : 0xAAAAAA);
            x += width + 2;
        }
    }

    /** @return a aba no ponto, ou {@code null} */
    public static String tabAt(FontRenderer font, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        int top = tabTop(screenHeight);
        if (chat == null || !chat.isEnabled() || mouseY < top || mouseY >= top + TAB_HEIGHT) {
            return null;
        }
        int x = 2;
        for (String id : tabs(chat)) {
            int width = font.getStringWidth(label(chat, id)) + 10;
            if (mouseX >= x && mouseX < x + width) {
                return id;
            }
            x += width + 2;
        }
        return null;
    }

    /** Abre a aba pedida; a do servidor volta para o chat normal. */
    public static void open(String id, String text) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen("servidor".equals(id) ? new GuiChat(text == null ? "" : text) : new YinChatScreen(id, text));
    }

    // ---------- Tela ----------

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        input = new GuiTextField(0, fontRendererObj, 4, height - 12, width - 4, 12);
        input.setMaxStringLength(300);
        input.setEnableBackgroundDrawing(false);
        input.setFocused(true);
        input.setCanLoseFocus(false);
        input.setText(startText);
        chat().viewing(tab);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        chat().viewing(null);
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

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        GlobalChat chat = chat();
        drawRect(2, height - 14, width - 2, height - 2, 0x80000000);
        input.drawTextBox();
        if (input.getText().isEmpty()) {
            fontRendererObj.drawString(GlobalChat.STAFF.equals(tab) ? "§8Mensagem para a equipe... (/ajuda)"
                    : "§8Mensagem para o Global... (/ajuda)", 4, height - 12, 0x555555);
        }
        int chatWidth = Math.min(options().chatWidth(), width - 8);
        int background = options().background();
        int bottom = tabTop(height) - 2;
        int maxRows = Math.max(1, (bottom - 4) / 9);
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
        if (shown > 0 && background >>> 24 != 0) {
            drawRect(2, bottom - shown * 9 - 2, 2 + chatWidth + 4, bottom, background);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * 9;
            GlobalChat.Line line = owners.get(index);
            if (selected != null && line.at == selected.at && line.text.endsWith(selected.text.substring(Math.max(0, selected.text.length() - 20)))) {
                drawRect(2, y, 2 + chatWidth + 4, y + 9, 0x40FFFFFF);
            } else if (selected == null && mouseX < 6 + chatWidth && mouseY >= y && mouseY < y + 9 && mouseX >= 2) {
                drawRect(2, y, 2 + chatWidth + 4, y + 9, 0x20FFFFFF);
            }
            fontRendererObj.drawStringWithShadow(wrapped.get(index), 4, y + 1, 0xFFFFFF);
            rows.add(new int[]{y, y + 9});
            rowLines.add(line);
        }
        if (wrapped.isEmpty()) {
            fontRendererObj.drawStringWithShadow(chat.isEnabled() ? "§7Nenhuma mensagem ainda."
                    : "§7Ligue o módulo Global Chat para usar o chat do Yin.", 4, bottom - 10, 0xFFFFFF);
        }
        drawTabs(fontRendererObj, tab, mouseX, mouseY, height);
        drawMenu(mouseX, mouseY);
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
        drawRect(x, y, x + w, y + h, 0xFF141418);
        drawRect(x, y, x + w, y + 1, 0xFF000000 | options().accent());
        fontRendererObj.drawStringWithShadow("§l" + title, x + 6, y + 4, 0xFFFFFF);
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
        String other = tabAt(fontRendererObj, mouseX, mouseY, height);
        if (other != null) {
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
        if (selected != null) {
            // Clique fora do menu só o fecha.
            selected = null;
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1] && mouseX <= 6 + Math.min(options().chatWidth(), width - 8)) {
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
        if (keyCode == Keyboard.KEY_ESCAPE && selected != null) {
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
            String[] all = tabs(chat());
            for (int i = 0; i < all.length; i++) {
                if (all[i].equals(tab)) {
                    open(all[(i + 1) % all.length], input.getText());
                    return;
                }
            }
        } else if (keyCode == Keyboard.KEY_PRIOR) {
            scroll += 7;
        } else if (keyCode == Keyboard.KEY_NEXT) {
            scroll = Math.max(0, scroll - 7);
        } else {
            input.textboxKeyTyped(typedChar, keyCode);
        }
    }
}
