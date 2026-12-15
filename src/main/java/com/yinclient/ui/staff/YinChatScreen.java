package com.yinclient.ui.staff;

import com.yinclient.core.ClientCore;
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
    private static final int CHAT_WIDTH = 330;

    private final String tab;
    private GuiTextField input;
    private final String startText;
    private int scroll;
    private String selected;
    private List<GlobalChat.Action> actions = new ArrayList<GlobalChat.Action>();
    /** Linhas desenhadas no último quadro, de baixo para cima, com o autor de cada uma. */
    private final List<int[]> rows = new ArrayList<int[]>();
    private final List<String> rowUsers = new ArrayList<String>();
    private final List<int[]> buttons = new ArrayList<int[]>();

    public YinChatScreen(String tab, String startText) {
        this.tab = tab;
        this.startText = startText == null ? "" : startText;
    }

    private static GlobalChat chat() {
        return ClientCore.getInstance().getGlobalChat();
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

    public static void drawTabs(FontRenderer font, String current, int mouseX, int mouseY) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled()) {
            return;
        }
        int x = 2;
        for (String id : tabs(chat)) {
            String text = label(chat, id);
            int width = font.getStringWidth(text) + 10;
            boolean on = id.equals(current);
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= 2 && mouseY < 2 + TAB_HEIGHT;
            int color = on ? (GlobalChat.STAFF.equals(id) ? 0xE0B03030 : "servidor".equals(id) ? 0xE0404040 : 0xE08E44AD)
                    : hover ? 0xC0303030 : 0x90000000;
            Gui.drawRect(x, 2, x + width, 2 + TAB_HEIGHT, color);
            if (on) {
                Gui.drawRect(x, 1 + TAB_HEIGHT, x + width, 2 + TAB_HEIGHT, 0xFFFFFFFF);
            }
            font.drawStringWithShadow(text, x + 5, 4, on ? 0xFFFFFF : 0xAAAAAA);
            x += width + 2;
        }
    }

    /** @return a aba no ponto, ou {@code null} */
    public static String tabAt(FontRenderer font, int mouseX, int mouseY) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled() || mouseY < 2 || mouseY >= 2 + TAB_HEIGHT) {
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
        int chatWidth = Math.min(CHAT_WIDTH, width - 8);
        int bottom = height - (selected == null ? 16 : 30);
        int maxRows = Math.max(1, (bottom - 2 - TAB_HEIGHT - 4) / 9);
        List<String> wrapped = new ArrayList<String>();
        List<String> owners = new ArrayList<String>();
        for (GlobalChat.Line line : chat.lines(tab)) {
            for (String part : fontRendererObj.listFormattedStringToWidth(ChatText.legacyOnly(line.text), chatWidth)) {
                wrapped.add(part);
                owners.add(line.user);
            }
        }
        scroll = Math.max(0, Math.min(scroll, wrapped.size() - maxRows));
        rows.clear();
        rowUsers.clear();
        int shown = Math.min(maxRows, wrapped.size());
        if (shown > 0) {
            drawRect(2, bottom - shown * 9 - 2, 2 + chatWidth + 4, bottom, 0x80000000);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - (i + 1) * 9;
            String user = owners.get(index);
            if (user != null && user.equals(selected)) {
                drawRect(2, y, 2 + chatWidth + 4, y + 9, 0x40FFFFFF);
            } else if (user != null && mouseX < 6 + chatWidth && mouseY >= y && mouseY < y + 9 && mouseX >= 2) {
                drawRect(2, y, 2 + chatWidth + 4, y + 9, 0x20FFFFFF);
            }
            fontRendererObj.drawStringWithShadow(wrapped.get(index), 4, y + 1, 0xFFFFFF);
            rows.add(new int[]{y, y + 9});
            rowUsers.add(user);
        }
        if (wrapped.isEmpty()) {
            fontRendererObj.drawStringWithShadow(chat.isEnabled() ? "§7Nenhuma mensagem ainda."
                    : "§7Ligue o módulo Global Chat para usar o chat do Yin.", 4, bottom - 10, 0xFFFFFF);
        }
        buttons.clear();
        if (selected != null) {
            int x = 4;
            int y = height - 28;
            fontRendererObj.drawStringWithShadow("§f" + selected + "§7:", x, y + 2, 0xFFFFFF);
            x += fontRendererObj.getStringWidth(selected + ":") + 6;
            for (int i = 0; i < actions.size(); i++) {
                String text = actions.get(i).label;
                int w = fontRendererObj.getStringWidth(text) + 8;
                boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 12;
                drawRect(x, y, x + w, y + 12, hover ? 0xE08E44AD : 0xC0202020);
                fontRendererObj.drawStringWithShadow(text, x + 4, y + 2, 0xFFFFFF);
                buttons.add(new int[]{x, y, x + w, y + 12, i});
                x += w + 3;
            }
        }
        drawTabs(fontRendererObj, tab, mouseX, mouseY);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        String other = tabAt(fontRendererObj, mouseX, mouseY);
        if (other != null) {
            if (!other.equals(tab)) {
                open(other, input.getText());
            }
            return;
        }
        for (int[] b : buttons) {
            if (mouseX >= b[0] && mouseX < b[2] && mouseY >= b[1] && mouseY < b[3]) {
                GlobalChat.Action action = actions.get(b[4]);
                if (action.fill) {
                    input.setText(action.command);
                } else {
                    chat().submit(tab, action.command);
                }
                selected = null;
                return;
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            int[] row = rows.get(i);
            if (mouseY >= row[0] && mouseY < row[1] && mouseX <= 6 + Math.min(CHAT_WIDTH, width - 8)) {
                String user = rowUsers.get(i);
                List<GlobalChat.Action> list = chat().actions(user);
                selected = list.isEmpty() || user.equals(selected) ? null : user;
                actions = list;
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
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            String text = input.getText().trim();
            if (!text.isEmpty()) {
                mc.ingameGUI.getChatGUI().addToSentMessages(text);
                chat().submit(tab, text);
            }
            input.setText("");
            scroll = 0;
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
