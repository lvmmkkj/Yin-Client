package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.common.Role;

import java.util.ArrayList;
import java.util.List;

/**
 * Chat global do Yin: opções, indicador de canal no HUD e os comandos {@code /yc...}. A
 * conversa usa a mesma ligação com o servidor do client que os ícones do Tab.
 */
final class GlobalChatHud extends Hud {

    private static final int PADDING = 4;

    private final ModeSetting channel = register(new ModeSetting("Canal padrão", "global",
            "global", "brasil", "inglês", "português"));
    private final BooleanSetting hud = register(new BooleanSetting("Mostrar no HUD", true));
    private final BooleanSetting sound = register(new BooleanSetting("Som ao ser mencionado", true));
    private final NumberSetting volume = register(new NumberSetting("Volume da menção (%)", 70, 0, 100, 5));

    private final Platform platform;
    private final GlobalChat chat;
    /** Linhas que chegaram fora de um mundo, mostradas ao entrar. */
    private final List<String> pending = new ArrayList<>();

    GlobalChatHud(Platform platform, StaffService staff) {
        super("Global Chat", Category.UTILITY, 2, 60);
        this.platform = platform;
        setEnabled(true);
        chat = new GlobalChat(staff, new GlobalChat.View() {
            @Override
            public void show(String text) {
                if (pending.size() < 100) {
                    pending.add(text);
                }
            }

            @Override
            public void mentioned() {
                if (sound.get() && volume.get() > 0) {
                    platform.ping((float) (volume.get() / 100.0));
                }
            }

            @Override
            public String playerName() {
                return platform.nickname();
            }

            @Override
            public String icon(Role role) {
                // Os mesmos símbolos dos nomes sobre a cabeça, em branco para não serem tingidos.
                int glyph = role == Role.AJUDANTE ? 1 : role == Role.MODERADOR ? 2
                        : role == Role.DESENVOLVEDOR ? 3 : role == Role.DONO ? 4 : 0;
                return glyph == 0 ? "" : "§f" + (char) (0xE000 + glyph);
            }
        });
    }

    @Override
    public void tick() {
        chat.configure(isEnabled(), channel.get());
        chat.tick();
        flush();
    }

    private void flush() {
        if (platform.inWorld() && !pending.isEmpty()) {
            for (String line : pending) {
                platform.tell(platform.rich(line));
            }
            pending.clear();
        }
    }

    @Override
    protected void disable() {
        chat.configure(false, channel.get());
    }

    /** Recebe tudo o que o jogador digita, mesmo com o módulo desligado, para explicar como ligar. */
    @Override
    public boolean typed(String message, boolean own) {
        if (own && !GlobalChat.isCommand(message)) {
            return false;
        }
        boolean handled = chat.handle(message);
        flush();
        return handled;
    }

    @Override
    public boolean visibleInGame() {
        return hud.get();
    }

    private String shown(Canvas canvas) {
        return "Chat: " + chat.status();
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return Math.max(canvas.textWidth("Chat: #português · 200 online · ativo"), canvas.textWidth(shown(canvas)))
                + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Canvas.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        centered(canvas, shown(canvas), 0, PADDING + 1, contentWidth(canvas));
    }
}
