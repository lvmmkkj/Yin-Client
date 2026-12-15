package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.GlobalChat;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.common.Role;

/**
 * Chat do Yin: opções, indicador no HUD e as abas Global e Staff em cima do chat
 * ({@link com.yinclient.moderno.ui.YinChatView}). A conversa usa a mesma ligação com o servidor
 * do client que os ícones do Tab.
 */
final class GlobalChatHud extends Hud {

    private static final int PADDING = 4;

    private final BooleanSetting hud = register(new BooleanSetting("Mostrar no HUD", true));
    private final BooleanSetting sound = register(new BooleanSetting("Som ao ser mencionado", true));
    private final NumberSetting volume = register(new NumberSetting("Volume da menção (%)", 70, 0, 100, 5));

    private final Platform platform;
    private final GlobalChat chat;

    GlobalChatHud(Platform platform, StaffService staff) {
        super("Global Chat", Category.UTILITY, 2, 60);
        this.platform = platform;
        setEnabled(true);
        chat = new GlobalChat(staff, new GlobalChat.View() {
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
        com.yinclient.moderno.ui.YinChatView.attach(platform, chat);
    }

    @Override
    public void tick() {
        chat.configure(isEnabled());
        chat.tick();
    }

    @Override
    protected void disable() {
        chat.configure(false);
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
        return Math.max(canvas.textWidth("Chat: 200 online · 99 novas · staff 99"), canvas.textWidth(shown(canvas)))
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
