package com.yinclient.ui.staff;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.utility.GlobalChatModule;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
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
    private static final int ROW = 10;
    private static final int HEADER = 16;
    private static final int STAFF_COLOR = 0xFFE5636B;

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

    private static String label(String id) {
        if ("servidor".equals(id)) {
            return "Servidor";
        }
        return GlobalChat.STAFF.equals(id) ? "Staff" : "Yin Global";
    }

    /** Cor de cada chat: a equipe é sempre vermelha, o Global segue a opção do usuário. */
    private static int accent(String id) {
        return GlobalChat.STAFF.equals(id) ? STAFF_COLOR : "servidor".equals(id) ? 0xFF8D94A8
                : 0xFF000000 | options().accent();
    }

    private static String unread(GlobalChat chat, String id) {
        int count = "servidor".equals(id) ? 0 : chat.unread(id);
        return count > 0 ? String.valueOf(Math.min(count, 99)) : "";
    }

    private static int tabWidth(FontRenderer font, GlobalChat chat, String id) {
        String count = unread(chat, id);
        return font.getStringWidth(label(id)) + 18 + (count.isEmpty() ? 0 : font.getStringWidth(count) + 9);
    }

    /** Topo das abas: logo acima da caixa de texto, longe do HUD e das linhas do chat. */
    public static int tabTop(int screenHeight) {
        return screenHeight - 18 - TAB_HEIGHT - 2;
    }

    public static void drawTabs(FontRenderer font, String current, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        if (chat == null || !chat.isEnabled()) {
            return;
        }
        ClientCore.getInstance().getAppearance().applyTheme();
        int top = tabTop(screenHeight);
        int x = LEFT;
        for (String id : tabs(chat)) {
            int width = tabWidth(font, chat, id);
            boolean on = id.equals(current);
            boolean hover = mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + TAB_HEIGHT;
            int accent = accent(id);
            RenderUtils.roundedRect(x, top, width, TAB_HEIGHT, 6,
                    on ? 0xF0000000 | Theme.CONTROL & 0xFFFFFF : hover ? 0xE0000000 | Theme.SURFACE_HOVER & 0xFFFFFF
                            : 0xC0000000 | Theme.PANEL & 0xFFFFFF);
            if (on) {
                RenderUtils.roundedBorder(x, top, width, TAB_HEIGHT, 6, accent & 0x00FFFFFF | 0xB0000000);
            }
            RenderUtils.circle(x + 7, top + TAB_HEIGHT / 2F, 2, accent);
            font.drawString(label(id), x + 12, top + 3, on ? Theme.TEXT : Theme.TEXT_MUTED);
            String count = unread(chat, id);
            if (!count.isEmpty()) {
                int badge = font.getStringWidth(count) + 6;
                RenderUtils.roundedRect(x + width - badge - 3, top + 2, badge, TAB_HEIGHT - 4, 4, accent);
                font.drawString(count, x + width - badge, top + 3, 0xFFFFFFFF);
            }
            x += width + 3;
        }
    }

    /** @return a aba no ponto, ou {@code null} */
    public static String tabAt(FontRenderer font, int mouseX, int mouseY, int screenHeight) {
        GlobalChat chat = chat();
        int top = tabTop(screenHeight);
        if (chat == null || !chat.isEnabled() || mouseY < top || mouseY >= top + TAB_HEIGHT) {
            return null;
        }
        int x = LEFT;
        for (String id : tabs(chat)) {
            int width = tabWidth(font, chat, id);
            if (mouseX >= x && mouseX < x + width) {
                return id;
            }
            x += width + 3;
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
        input = new GuiTextField(0, fontRendererObj, LEFT + PAD, height - 13, width - 2 * (LEFT + PAD), 12);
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

    /** Largura do painel de mensagens. */
    private int panelWidth() {
        return Math.min(options().chatWidth(), width - 2 * (LEFT + PAD)) + 2 * PAD;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        GlobalChat chat = chat();
        ClientCore.getInstance().getAppearance().applyTheme();
        int accent = accent(tab);
        RenderUtils.roundedRect(LEFT, height - 18, width - 2 * LEFT, 16, 6, 0xE0000000 | Theme.PANEL & 0xFFFFFF);
        RenderUtils.roundedBorder(LEFT, height - 18, width - 2 * LEFT, 16, 6, accent & 0x00FFFFFF | 0x90000000);
        input.drawTextBox();
        if (input.getText().isEmpty()) {
            fontRendererObj.drawString(GlobalChat.STAFF.equals(tab) ? "Mensagem para a equipe... (/ajuda)"
                    : "Mensagem para o Global... (/ajuda)", LEFT + PAD + 2, height - 13, Theme.TEXT_MUTED);
        }
        int panel = panelWidth();
        int chatWidth = panel - 2 * PAD;
        int bottom = tabTop(height) - 3;
        int maxRows = Math.max(1, Math.min(18, (bottom - 4 - HEADER - PAD) / ROW));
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
        // Poucas mensagens não encolhem o painel até sumir.
        int body = Math.max(Math.min(4, maxRows), shown) * ROW + PAD;
        int top = bottom - body - HEADER;
        int alpha = options().background() >>> 24;
        if (alpha != 0) {
            // A opacidade segue a opção do fundo do chat.
            int fill = Math.min(0xF0, alpha + 0x60) << 24;
            RenderUtils.roundedRect(LEFT, top, panel, body + HEADER, 7, fill | Theme.PANEL & 0xFFFFFF);
            RenderUtils.roundedBorder(LEFT, top, panel, body + HEADER, 7, Theme.BORDER);
            RenderUtils.rect(LEFT + 1, top + HEADER - 1, panel - 2, 1, Theme.BORDER);
        }
        RenderUtils.circle(LEFT + PAD + 2, top + HEADER / 2F, 2.5F, accent);
        String title = GlobalChat.STAFF.equals(tab) ? "Chat da equipe" : "Yin Global";
        fontRendererObj.drawStringWithShadow(title, LEFT + PAD + 9, top + 4, Theme.TEXT);
        String hint = scroll > 0 ? "rolado " + scroll : "Tab troca de aba";
        int hintX = LEFT + panel - PAD - fontRendererObj.getStringWidth(hint);
        if (hintX > LEFT + PAD + 12 + fontRendererObj.getStringWidth(title)) {
            fontRendererObj.drawString(hint, hintX, top + 4, Theme.TEXT_MUTED);
        }
        for (int i = 0; i < shown; i++) {
            int index = wrapped.size() - 1 - scroll - i;
            if (index < 0) {
                break;
            }
            int y = bottom - 3 - (i + 1) * ROW;
            GlobalChat.Line line = owners.get(index);
            boolean chosen = selected != null && line.at == selected.at
                    && line.text.endsWith(selected.text.substring(Math.max(0, selected.text.length() - 20)));
            boolean hover = selected == null && mouseX >= LEFT && mouseX < LEFT + panel && mouseY >= y
                    && mouseY < y + ROW;
            if (chosen || hover) {
                RenderUtils.roundedRect(LEFT + 3, y, panel - 6, ROW, 3, chosen ? 0x38FFFFFF : 0x18FFFFFF);
                RenderUtils.rect(LEFT + 3, y + 2, 1, ROW - 4, accent);
            }
            fontRendererObj.drawStringWithShadow(wrapped.get(index), LEFT + PAD, y + 1, 0xFFFFFF);
            rows.add(new int[]{y, y + ROW});
            rowLines.add(line);
        }
        if (wrapped.isEmpty()) {
            fontRendererObj.drawString(chat.isEnabled() ? "Nenhuma mensagem ainda."
                    : "Ligue o módulo Global Chat.", LEFT + PAD, bottom - 14, Theme.TEXT_MUTED);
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
        RenderUtils.roundedRect(x, y, w, h, 6, 0xFF000000 | Theme.PANEL & 0xFFFFFF);
        RenderUtils.roundedBorder(x, y, w, h, 6, Theme.BORDER);
        fontRendererObj.drawStringWithShadow("§l" + title, x + 6, y + 4, accent(tab));
        RenderUtils.rect(x + 1, y + 13, w - 2, 1, Theme.BORDER);
        for (int i = 0; i < actions.size(); i++) {
            GlobalChat.Action action = actions.get(i);
            int top = y + 14 + i * 12;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + 12;
            if (hover) {
                RenderUtils.roundedRect(x + 3, top, w - 6, 12, 3, 0x30FFFFFF);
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
            if (mouseY >= row[0] && mouseY < row[1] && mouseX >= LEFT && mouseX < LEFT + panelWidth()) {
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
