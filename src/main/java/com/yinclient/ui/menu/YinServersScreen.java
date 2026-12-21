package com.yinclient.ui.menu;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.ui.widget.TextInput;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.network.OldServerPinger;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.client.FMLClientHandler;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lista de servidores no desenho do protótipo, sobre o mesmo servers.dat do jogo. A tela
 * clássica continua a um clique, para conexão direta e jogos na rede local.
 */
public class YinServersScreen extends GuiScreen {

    private static final int ROW = 34;

    private final GuiScreen parent;
    private final Focus focus = new Focus();
    private final OldServerPinger pinger = new OldServerPinger();
    private final TextInput name = new TextInput("", 32, value -> {
    });
    private final TextInput address = new TextInput("", 128, value -> {
    });

    private ExecutorService pool;
    private Canvas canvas;
    private ServerList servers;
    private int pixelScale = 1;
    private int selected;
    private int scroll;
    private int maxScroll;
    private boolean adding;
    /** Segundo clique confirma a remoção. */
    private boolean removing;

    public YinServersScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        // Sem isto o Forge quebra ao entrar direto num servidor, sem passar pela lista do jogo.
        FMLClientHandler.instance().setupServerList();
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
        servers = new ServerList(mc);
        servers.loadServerList();
        if (pool == null) {
            pool = Executors.newFixedThreadPool(4);
            refresh();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        focus.clear();
        pinger.clearPendingNetworks();
        if (pool != null) {
            pool.shutdownNow();
            pool = null;
        }
    }

    @Override
    public void updateScreen() {
        pinger.pingPendingNetworks();
    }

    private void refresh() {
        for (int i = 0; i < servers.countServers(); i++) {
            final ServerData server = servers.getServerData(i);
            server.pingToServer = -2;
            server.serverMOTD = "";
            server.populationInfo = "";
            pool.submit(() -> {
                try {
                    pinger.ping(server);
                } catch (UnknownHostException e) {
                    server.pingToServer = -1;
                    server.serverMOTD = "Endereço não encontrado";
                } catch (Exception e) {
                    server.pingToServer = -1;
                    server.serverMOTD = "Sem resposta";
                }
            });
        }
    }

    private int menuX(int rawX) {
        return rawX / pixelScale;
    }

    private int menuY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        float factor = pixelScale / (float) gameScale;
        GlStateManager.pushMatrix();
        GlStateManager.scale(factor, factor, 1.0F);
        MenuBackground.draw(screenWidth, screenHeight);
        canvas.begin(menuX(Mouse.getX()), menuY(Mouse.getY()));

        int width = Math.min(440, screenWidth - 16);
        int height = Math.min(300, screenHeight - 16);
        int x = (screenWidth - width) / 2;
        int y = (screenHeight - height) / 2;
        RenderUtils.roundedRect(x, y, width, height, 12, 0xE60A0C12);
        RenderUtils.roundedBorder(x, y, width, height, 12, Glass.BORDER);

        fontRendererObj.drawString("Servidores", x + 12, y + 9, Theme.TEXT);
        fontRendererObj.drawString("Ping em tempo real e favoritos", x + 12, y + 20, Theme.TEXT_MUTED);
        int right = x + width - 12;
        right = button(right, y + 11, "Voltar", false, () -> mc.displayGuiScreen(parent));
        right = button(right - 4, y + 11, "+ Adicionar", true, () -> openModal(true));
        right = button(right - 4, y + 11, "Atualizar", false, this::refresh);
        button(right - 4, y + 11, "Clássica", false, () -> mc.displayGuiScreen(new GuiMultiplayer(this)));
        RenderUtils.rect(x, y + 34, width, 1, Glass.BORDER);

        list(x + 8, y + 40, width - 16, height - 40 - 30);
        bottom(x, y + height - 26, width);
        if (adding) {
            modal(screenWidth, screenHeight);
        }
        GlStateManager.popMatrix();
    }

    private int button(int right, int y, String label, boolean primary, Runnable action) {
        int width = fontRendererObj.getStringWidth(label) + 14;
        int x = right - width;
        boolean hovered = canvas.hovered(x, y, width, 16);
        if (primary) {
            Glass.primary(x, y, width, 16, hovered);
        } else {
            Glass.panel(x, y, width, 16, 5, hovered);
        }
        fontRendererObj.drawString(label, x + 7, y + 4, primary ? Theme.ON_ACCENT : Theme.TEXT);
        canvas.area(x, y, width, 16, (mx, b) -> action.run());
        return x;
    }

    private void list(int x, int y, int width, int height) {
        int count = servers.countServers();
        if (count == 0) {
            fontRendererObj.drawString("Nenhum servidor salvo. Use \"Adicionar\".", x + 4, y + 6, Theme.TEXT_MUTED);
            return;
        }
        selected = Math.max(0, Math.min(selected, count - 1));
        maxScroll = Math.max(0, count * (ROW + 4) - 4 - height);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        canvas.clip(y, y + height);
        try (Scissor ignored = new Scissor(x, y, width, height, pixelScale)) {
            for (int i = 0; i < count; i++) {
                int rowY = y + i * (ROW + 4) - scroll;
                if (rowY + ROW >= y && rowY <= y + height) {
                    row(i, x, rowY, width);
                }
            }
        }
        canvas.unclip();
    }

    private void row(final int index, int x, int y, int width) {
        ServerData server = servers.getServerData(index);
        Glass.panel(x, y, width, ROW, 8, index == selected);
        String initials = server.serverName.length() < 2 ? server.serverName
                : server.serverName.substring(0, 2).toUpperCase(java.util.Locale.ROOT);
        RenderUtils.roundedRect(x + 6, y + 6, 22, 22, 6, 0xFF1E293B);
        fontRendererObj.drawString(initials, x + 17 - fontRendererObj.getStringWidth(initials) / 2, y + 13,
                Theme.ACCENT);

        String ping = server.pingToServer == -2 ? "..." : server.pingToServer < 0 ? "offline" : server.pingToServer + " ms";
        int color = server.pingToServer < 0 ? Theme.TEXT_MUTED
                : server.pingToServer < 60 ? 0xFF34D399 : server.pingToServer < 130 ? 0xFFFBBF24 : 0xFFFB7185;
        String players = server.populationInfo == null ? "" : server.populationInfo;
        int info = Math.max(fontRendererObj.getStringWidth(players), fontRendererObj.getStringWidth(ping));
        int textWidth = width - 34 - info - 40;
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(server.serverName + "  \u00a77" + server.serverIP,
                textWidth), x + 34, y + 7, Theme.TEXT);
        String motd = server.serverMOTD == null ? "" : server.serverMOTD.split("\n")[0].trim();
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(motd, textWidth), x + 34, y + 19, Theme.TEXT_MUTED);
        int infoRight = x + width - 26;
        fontRendererObj.drawString(players, infoRight - fontRendererObj.getStringWidth(players), y + 7, Theme.TEXT);
        fontRendererObj.drawString(ping, infoRight - fontRendererObj.getStringWidth(ping), y + 19, color);

        canvas.area(x, y, width, ROW, (mx, b) -> {
            if (selected == index && b == 0) {
                join();
            }
            selected = index;
            removing = false;
        });
        // A estrela leva o servidor para o topo da lista: os primeiros viram o Quick Join.
        fontRendererObj.drawString("\u2605", x + width - 16, y + 13, index < 3 ? 0xFFFBBF24 : 0xFF475569);
        canvas.area(x + width - 20, y + 8, 16, 18, (mx, b) -> {
            for (int i = index; i > 0; i--) {
                servers.swapServers(i, i - 1);
            }
            servers.saveServerList();
            selected = 0;
        });
    }

    private void bottom(int x, int y, int width) {
        RenderUtils.rect(x, y, width, 1, Glass.BORDER);
        boolean any = servers.countServers() > 0;
        String label = any ? "Selecionado: " + servers.getServerData(selected).serverName
                : "Selecione um servidor para entrar";
        int right = x + width - 12;
        if (any) {
            right = button(right, y + 5, "Entrar no Servidor", true, this::join);
            right = button(right - 4, y + 5, removing ? "Confirmar" : "Remover", false, this::remove);
        }
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(label, right - x - 20), x + 12, y + 9,
                Theme.TEXT_MUTED);
    }

    private void join() {
        if (servers.countServers() > 0) {
            FMLClientHandler.instance().connectToServer(this, servers.getServerData(selected));
        }
    }

    private void remove() {
        if (removing) {
            servers.removeServerData(selected);
            servers.saveServerList();
        }
        removing = !removing;
    }

    private void openModal(boolean open) {
        adding = open;
        name.set("");
        address.set("");
        focus.input = open ? name : null;
    }

    private void modal(int screenWidth, int screenHeight) {
        // Cobre a tela e absorve os cliques de baixo.
        RenderUtils.rect(0, 0, screenWidth, screenHeight, 0x99000000);
        canvas.area(0, 0, screenWidth, screenHeight, (mx, b) -> {
        });
        int width = Math.min(200, screenWidth - 16);
        int x = (screenWidth - width) / 2;
        int y = (screenHeight - 118) / 2;
        RenderUtils.roundedRect(x, y, width, 118, 10, 0xF80A0C12);
        RenderUtils.roundedBorder(x, y, width, 118, 10, Glass.BORDER);
        fontRendererObj.drawString("Adicionar Servidor", x + 10, y + 10, Theme.TEXT);
        fontRendererObj.drawString("Nome do Servidor", x + 10, y + 27, Theme.TEXT_MUTED);
        canvas.textBox(x + 10, y + 38, width - 20, name, name.get(), "Ex: Meu Servidor", (mx, b) -> focus.input = name);
        fontRendererObj.drawString("Endereço IP", x + 10, y + 57, Theme.TEXT_MUTED);
        canvas.textBox(x + 10, y + 68, width - 20, address, address.get(), "jogar.servidor.com",
                (mx, b) -> focus.input = address);
        int right = button(x + width - 10, y + 94, "Salvar", true, this::save);
        button(right - 4, y + 94, "Cancelar", false, () -> openModal(false));
    }

    private void save() {
        String ip = address.get().trim();
        if (ip.isEmpty()) {
            return;
        }
        String title = name.get().trim();
        servers.addServerData(new ServerData(title.isEmpty() ? ip : title, ip, false));
        servers.saveServerList();
        selected = servers.countServers() - 1;
        openModal(false);
        refresh();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        TextInput typing = focus.input;
        focus.clear();
        if (!canvas.click(menuX(Mouse.getEventX()), menuY(Mouse.getEventY()), button) || adding && focus.input == null) {
            focus.input = adding ? typing : null;
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - Integer.signum(wheel) * 24));
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            if (adding) {
                openModal(false);
            } else {
                mc.displayGuiScreen(parent);
            }
        } else if (key == Keyboard.KEY_RETURN) {
            if (adding) {
                save();
            } else {
                join();
            }
        } else if (key == Keyboard.KEY_TAB && adding) {
            focus.input = focus.input == name ? address : name;
        } else if (focus.input != null) {
            focus.input.keyTyped(character, key);
        }
    }
}
