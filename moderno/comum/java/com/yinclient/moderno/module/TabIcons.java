package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.ui.RoleArt;
import com.yinclient.moderno.ui.StaffLoginView;
import com.yinclient.module.Category;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.staff.client.StaffCommands;
import com.yinclient.staff.client.StaffService;
import com.yinclient.staff.client.TeamList;
import com.yinclient.staff.common.Role;
import java.util.function.BiConsumer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

/**
 * Ícones ao lado dos nicks na lista do Tab: cargo da equipe, quem perdeu o acesso aos cosméticos
 * e quem usa o Yin Client. A equipe vem do servidor do client e da lista publicada no repositório.
 */
final class TabIcons extends YinModule {

    private static final int SIZE = 8;

    private final BooleanSetting icon = register(new BooleanSetting("Ícone do Yin Client", true));
    private final BooleanSetting share = register(new BooleanSetting("Mostrar meu ícone aos outros", true));
    private final ColorSetting tint = register(new ColorSetting("Cor do ícone", 0xFF8B7BFF));
    private final BooleanSetting pingNumbers = register(new BooleanSetting("Ping em números", false));

    private final Platform platform;
    private final StaffService staff;
    private final TeamList team;
    private final Map<String, Picture> pictures = new HashMap<>();
    private final Map<String, Boolean> failed = new HashMap<>();
    private boolean sharing = true;
    private BiConsumer<String, String> skinCommands = (command, argument) -> {
    };
    private boolean askPassword;

    void skinCommands(BiConsumer<String, String> handler) {
        skinCommands = handler;
    }

    TabIcons(Platform platform) {
        super("Tab Icons", Category.VISUAL);
        this.platform = platform;
        setEnabled(true);
        team = new TeamList(setting("lista"));
        File directory = platform.gameDirectory().resolve("config").resolve("yinclient").toFile();
        staff = new StaffService(directory, setting("servidor"), new StaffService.Game() {
            @Override
            public String playerName() {
                return platform.nickname();
            }

            @Override
            public void prove(String proofId) throws Exception {
                platform.prove(proofId);
            }
        }, line -> platform.runLater(() -> platform.tell(platform.line(line))), share.get());
    }

    /** Base do sistema: um perfil pronto não pode desligar. */
    @Override
    public boolean locked() {
        return true;
    }

    @Override
    public boolean tabPingNumbers() {
        return pingNumbers.get();
    }

    StaffService staff() {
        return staff;
    }

    private static String setting(String key) {
        Properties properties = new Properties();
        try (InputStream in = TabIcons.class.getResourceAsStream("/yinclient-equipe.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            // Sem a configuração, a equipe simplesmente não aparece.
        }
        return properties.getProperty(key, "").trim();
    }

    /** Os mesmos comandos do 1.8.9; o módulo não precisa estar ligado. */
    @Override
    public boolean typed(String message, boolean own) {
        return StaffCommands.handle(message, new StaffCommands.Actions() {
            @Override
            public void login(String password) {
                if (password.isEmpty()) {
                    askPassword = true;
                } else {
                    staff.login(password);
                }
            }

            @Override
            public void logout() {
                staff.logout();
            }

            @Override
            public void tag(String text) {
                staff.setTag(text);
            }

            @Override
            public void server(String address) {
                try {
                    staff.useServer(address);
                } catch (IllegalArgumentException e) {
                    platform.tell(platform.line("Uso: /servidorstaff <endereço:porta>"));
                }
            }

            @Override
            public void skin(String command, String argument) {
                skinCommands.accept(command, argument);
            }

            @Override
            public void help() {
                StaffService.Member active = staff.getSelf();
                for (String line : StaffCommands.help(active == null ? Role.MEMBRO : active.role)) {
                    platform.tell(platform.line(line));
                }
            }
        });
    }

    @Override
    public void tick() {
        // Aberta no tick seguinte porque o chat fecha a tela logo depois do comando.
        if (askPassword && !platform.screenOpen()) {
            askPassword = false;
            platform.open(new StaffLoginView(platform, staff::login));
        }
        if (sharing != share.get()) {
            sharing = share.get();
        }
        staff.setListed(sharing);
        staff.tick();
        team.tick();
    }

    @Override
    public void shutdown() {
        staff.shutdown();
    }

    /** Qual selo vale para o jogador: a suspensão, o cargo e por último o ícone de quem usa o client. */
    private String kind(String name, UUID id) {
        if (name == null) {
            return null;
        }
        boolean own = name.equalsIgnoreCase(platform.nickname());
        if (team.isBlocked(name, id)) {
            return "suspenso";
        }
        StaffService.Member member = own && staff.getSelf() != null ? staff.getSelf() : staff.find(name);
        if (member == null) {
            member = team.find(id);
        }
        if (member != null) {
            return "cargo-" + member.role.name();
        }
        if (icon.get() && (own ? share.get() : staff.isUser(name))) {
            return "client";
        }
        return null;
    }

    @Override
    public String nameTag(String name, UUID id) {
        if (name == null || team.isBlocked(name, id)) {
            return null;
        }
        boolean own = name.equalsIgnoreCase(platform.nickname());
        StaffService.Member member = own && staff.getSelf() != null ? staff.getSelf() : staff.find(name);
        if (member == null) {
            member = team.find(id);
        }
        if (member == null) {
            return null;
        }
        int glyph = member.role == Role.AJUDANTE ? 1 : member.role == Role.MODERADOR ? 2
                : member.role == Role.DESENVOLVEDOR ? 3 : member.role == Role.DONO ? 4 : member.role == Role.GERENTE ? 5 : 0;
        if (glyph > 0) {
            return String.valueOf((char) (0xE000 + glyph));
        }
        String text = member.role.isStaff() ? member.role.tag(member.tag) : member.role.custom(member.tag);
        return text.isEmpty() ? null : text;
    }

    @Override
    public boolean hasTabIcon(String name, UUID id) {
        return kind(name, id) != null;
    }

    @Override
    public void tabIcon(Canvas canvas, String name, UUID id, int x, int y) {
        String kind = kind(name, id);
        if (kind == null) {
            return;
        }
        int pixels = Math.max(SIZE, SIZE * Math.round(platform.guiScale()));
        String key = kind + (kind.equals("client") ? tint.get() : "") + "@" + pixels;
        Picture picture = pictures.get(key);
        if (picture == null && !failed.containsKey(key)) {
            try {
                byte[] png = kind.equals("suspenso") ? RoleArt.suspended(pixels)
                        : kind.equals("client") ? RoleArt.client(tint.get(), pixels)
                        : RoleArt.role(Role.valueOf(kind.substring(6)), pixels);
                picture = platform.picture(png);
                pictures.put(key, picture);
            } catch (IOException | RuntimeException e) {
                failed.put(key, true);
            }
        }
        if (picture != null) {
            // Um a menos que o espaço: fica da altura das letras.
            canvas.push(x, y + 0.5F, 1);
            canvas.picture(picture, 0, 0, SIZE - 1, SIZE - 1);
            canvas.pop();
        }
    }
}
