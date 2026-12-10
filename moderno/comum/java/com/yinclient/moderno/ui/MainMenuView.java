package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Menus;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.Skins;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.MainMenuLayout;
import com.yinclient.ui.menu.SocialLinks;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

/** Tela inicial do client: ações à esquerda e a marca animada no espaço livre. */
public final class MainMenuView implements View {

    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private static final long ENTRANCE = 420;
    private static final long STAGGER = 45;

    private final YinCore core;
    private final Platform platform;
    private final SocialLinks social = SocialLinks.load();
    private final List<Hit> hits = new ArrayList<>();
    private Hit accountHit;
    private final Map<Object, Float> lit = new HashMap<>();
    private final long openedAt = System.currentTimeMillis();
    private Picture logo;
    private EmblemArt smallArt;
    private EmblemArt bigArt;
    private float bigRadius = -1;
    private int bigAccent;
    private byte[] logoBytes;
    private int logoAccent;
    private boolean logoTried;
    private long last = openedAt;
    private float factor = 1;
    private int menuWidth;
    private int menuHeight;
    private int mouseX;
    private int mouseY;

    public MainMenuView(YinCore core) {
        this.core = core;
        this.platform = core.platform();
    }

    private static final class Hit {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final Runnable action;

        private Hit(int x, int y, int width, int height, Runnable action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.action = action;
        }

        private boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    /** Traços do símbolo grande para o raio e a cor atuais; refeitos quando um dos dois muda. */
    private EmblemArt emblemArt(float radius) {
        int accent = Theme.ACCENT;
        if (bigArt == null || Math.round(radius) != Math.round(bigRadius) || accent != bigAccent) {
            try {
                EmblemArt fresh = EmblemArt.create(platform, radius, accent);
                if (bigArt != null) {
                    bigArt.release();
                }
                bigArt = fresh;
                bigRadius = radius;
                bigAccent = accent;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar o símbolo: " + e.getMessage());
            }
        }
        return bigArt;
    }

    private void loadLogo() {
        logoTried = true;
        try (InputStream in = MainMenuView.class.getResourceAsStream("/assets/yinclient/icons/logo.png")) {
            if (in != null) {
                logoBytes = in.readAllBytes();
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível carregar a marca: " + e.getMessage());
        }
    }

    /** A marca é branca na imagem; aqui ela ganha a cor de destaque, como na 1.8.9. */
    private void tintLogo() {
        int accent = Theme.ACCENT;
        if (logoBytes == null || (logo != null && accent == logoAccent)) {
            return;
        }
        logoAccent = accent;
        try {
            logo = platform.picture(tint(logoBytes, accent));
        } catch (IOException | RuntimeException e) {
            System.err.println("[Yin Client] Não foi possível pintar a marca: " + e.getMessage());
        }
    }

    private static byte[] tint(byte[] png, int argb) throws IOException {
        BufferedImage source = ImageIO.read(new ByteArrayInputStream(png));
        if (source == null) {
            return png;
        }
        // O jogo amplia a marca sem suavizar; ampliada antes, com interpolação, as bordas ficam lisas.
        int size = 512;
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = image.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();
        int rgb = argb & 0x00FFFFFF;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                image.setRGB(x, y, image.getRGB(x, y) & 0xFF000000 | rgb);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Override
    public void render(Canvas canvas, int width, int height, int rawX, int rawY) {
        if (!logoTried) {
            loadLogo();
        }
        tintLogo();
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1F, (now - last) / 1000.0F);
        last = now;
        // Os menus do client têm escala própria, limitada pela altura da janela.
        int gameScale = Math.max(1, Math.round(platform.guiScale()));
        factor = MenuScale.of(gameScale, platform.windowHeight()) / (float) gameScale;
        menuWidth = Math.round(width / factor);
        menuHeight = Math.round(height / factor);
        mouseX = Math.round(rawX / factor);
        mouseY = Math.round(rawY / factor);
        hits.clear();

        canvas.push(0, 0, factor);
        MenuBackground.draw(platform, canvas, menuWidth, menuHeight, mouseX, mouseY);
        MainMenuLayout layout = new MainMenuLayout(menuWidth, menuHeight);
        // Sombra à esquerda, para os botões se destacarem do fundo.
        int shade = Math.min(menuWidth, layout.left * 2 + layout.width + 40);
        canvas.fill(0, 0, shade, menuHeight, 0x90070910);
        if (layout.emblem > 0) {
            EmblemArt art = emblemArt(layout.emblem);
            if (art != null) {
                MenuBackground.emblem(platform, canvas, logo, art, layout.emblemX, layout.emblemY, layout.emblem);
            }
        }
        column(canvas, layout, dt);
        account(canvas, dt);
        socials(canvas, layout);
        footer(canvas);
        canvas.pop();
    }

    private void column(Canvas canvas, MainMenuLayout layout, float dt) {
        int x = layout.left + slide(0);
        int y = layout.top;
        if (smallArt == null) {
            try {
                smallArt = EmblemArt.create(platform, 14, Theme.ACCENT);
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar a borda da marca: " + e.getMessage());
            }
        }
        if (smallArt != null) {
            MenuBackground.logo(canvas, logo, smallArt, x + 14, y + 15, 14);
        }
        canvas.push(x + 35, y + 4, 2);
        canvas.text("YIN", 0, 0, Theme.ACCENT, true);
        canvas.text(" CLIENT", canvas.textWidth("YIN"), 0, Theme.TEXT, true);
        canvas.pop();
        canvas.text("Minecraft " + platform.gameVersion(), x + 36, y + 24, Theme.TEXT_MUTED, false);
        y += 46;

        int step = MainMenuLayout.BUTTON_HEIGHT + MainMenuLayout.SPACING;
        button(canvas, dt, 0, layout.left + slide(1), y, layout.width, "Um jogador", false,
                () -> platform.openGame(Menus.Destination.SINGLEPLAYER));
        y += step;
        button(canvas, dt, 1, layout.left + slide(2), y, layout.width, "Multijogador", false,
                () -> platform.openGame(Menus.Destination.MULTIPLAYER));
        y += step;
        button(canvas, dt, 2, layout.left + slide(3), y, layout.width, "Mods do Yin Client", true,
                () -> platform.open(new MenuView(core)));
        y += step;
        int half = (layout.width - MainMenuLayout.SPACING) / 2;
        int rowX = layout.left + slide(5);
        button(canvas, dt, 3, rowX, y, half, "Opções", false, () -> platform.openGame(Menus.Destination.OPTIONS));
        button(canvas, dt, 4, rowX + half + MainMenuLayout.SPACING, y, layout.width - half - MainMenuLayout.SPACING,
                "Sair", false, () -> platform.openGame(Menus.Destination.QUIT));
        y += step + 2;
        link(canvas, dt, layout.left + slide(6), y, "Idioma", () -> platform.openGame(Menus.Destination.LANGUAGE));
        com.yinclient.module.impl.visual.cosmetics.YinCosmetics cosmetics = null;
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module instanceof com.yinclient.module.impl.visual.cosmetics.YinCosmetics) {
                cosmetics = (com.yinclient.module.impl.visual.cosmetics.YinCosmetics) module;
            }
        }
        if (cosmetics != null) {
            com.yinclient.module.impl.visual.cosmetics.YinCosmetics shown = cosmetics;
            link(canvas, dt, layout.left + slide(6) + canvas.textWidth("Idioma") + 14, y, "Cosméticos",
                    () -> platform.open(new CosmeticsView(platform, shown)));
        }
    }

    /** @return deslocamento da entrada: os itens deslizam um depois do outro. */
    private int slide(int order) {
        float time = (System.currentTimeMillis() - openedAt - order * STAGGER) / (float) ENTRANCE;
        float left = 1 - Math.max(0, Math.min(1, time));
        return Math.round(-(menuWidth / 3) * left * left * left);
    }

    private float glow(Object key, boolean hovered, float dt) {
        float value = lit.getOrDefault(key, 0.0F);
        value += ((hovered ? 1 : 0) - value) * Math.min(1, dt * 14);
        lit.put(key, value);
        return value;
    }

    private void button(Canvas canvas, float dt, int key, int x, int y, int width, String label, boolean primary,
                        Runnable action) {
        int height = MainMenuLayout.BUTTON_HEIGHT;
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        float on = glow(key, hovered, dt);
        int rest = primary ? Theme.ACCENT : 0xB0000000 | Theme.CONTROL & 0x00FFFFFF;
        int over = primary ? Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, 0.18F) : 0xF0000000 | Theme.CONTROL_HOVER & 0x00FFFFFF;
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS + 1, Shapes.mix(rest, over, on));
        if (!primary && on > 0.01F) {
            int bar = Math.round((height - 8) * on);
            canvas.fill(x, y + (height - bar) / 2, 2, bar, Theme.ACCENT);
        }
        int color = primary ? Theme.ON_ACCENT : Theme.TEXT;
        int textY = y + (height - 8) / 2;
        canvas.text(label, x + 10 + Math.round(3 * on), textY, color, false);
        // A seta aparece nos botões largos.
        if (width > 120 && on > 0.2F) {
            canvas.text(">", x + width - 12, textY, color, false);
        }
        hits.add(new Hit(x, y, width, height, action));
    }

    private void link(Canvas canvas, float dt, int x, int y, String label, Runnable action) {
        int wide = canvas.textWidth(label);
        boolean hovered = mouseX >= x && mouseX < x + wide && mouseY >= y - 2 && mouseY < y + 10;
        canvas.text(label, x, y, hovered ? Theme.TEXT : Theme.TEXT_MUTED, false);
        if (hovered) {
            canvas.fill(x, y + 9, wide, 1, Theme.ACCENT);
        }
        hits.add(new Hit(x, y - 2, wide, 12, action));
    }

    /** Cartão no canto superior direito: quem está jogando. */
    private void account(Canvas canvas, float dt) {
        String name = platform.nickname();
        int card = Math.max(100, 20 + canvas.textWidth(name));
        int x = menuWidth - card - 8;
        Shapes.rounded(canvas, x, 8, card, 24, Theme.RADIUS + 2, 0xB0000000 | Theme.PANEL & 0x00FFFFFF);
        Skins skins = null;
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module instanceof Skins) {
                skins = (Skins) module;
            }
        }
        boolean changeable = skins != null && platform.offlineAccount();
        canvas.text(changeable ? "Conta · trocar a skin" : "Conta", x + 10, 11, Theme.TEXT_MUTED, false);
        canvas.text(name, x + 10, 21, Theme.TEXT, false);
        accountHit = changeable ? new Hit(x, 8, card, 24, skins::open) : null;
    }

    /** Redes do desenvolvedor no canto inferior direito, acima do aviso da Mojang. */
    private void socials(Canvas canvas, MainMenuLayout layout) {
        if (social.links().isEmpty()) {
            return;
        }
        // Os atalhos quebram de linha para nunca invadir a coluna de botões.
        int limit = menuWidth - (layout.left + layout.width + 12) - 6;
        List<List<SocialLinks.Link>> rows = new ArrayList<>();
        int used = limit + 1;
        for (SocialLinks.Link item : social.links()) {
            int chip = canvas.textWidth(item.name) + 24;
            if (used + chip + 4 > limit) {
                rows.add(new ArrayList<>());
                used = 0;
            }
            rows.get(rows.size() - 1).add(item);
            used += chip + 4;
        }
        int y = menuHeight - 28 - rows.size() * 20;
        if (!social.author().isEmpty()) {
            String label = "Desenvolvido por " + social.author();
            canvas.text(label, menuWidth - 6 - canvas.textWidth(label), y - 12, Theme.TEXT_MUTED, false);
        }
        for (List<SocialLinks.Link> row : rows) {
            int x = menuWidth - 6;
            for (int i = row.size() - 1; i >= 0; i--) {
                SocialLinks.Link item = row.get(i);
                int wide = canvas.textWidth(item.name) + 24;
                x -= wide;
                chip(canvas, item, x, y, wide);
                x -= 4;
            }
            y += 20;
        }
    }

    private void chip(Canvas canvas, SocialLinks.Link item, int x, int y, int width) {
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 16;
        float on = glow(item, hovered, 0.05F);
        Shapes.rounded(canvas, x, y, width, 16, 8, Shapes.mix(0xB0000000 | Theme.CONTROL & 0x00FFFFFF,
                0xF0000000 | Theme.CONTROL_HOVER & 0x00FFFFFF, on));
        Shapes.circle(canvas, x + 9, y + 8, 3 + on, item.color);
        canvas.text(item.name, x + 17, y + 4, Shapes.mix(Theme.TEXT_MUTED, Theme.TEXT, on), false);
        hits.add(new Hit(x, y, width, 16, () -> platform.openLink(item.address.toString())));
    }

    private void footer(Canvas canvas) {
        String version = "Yin Client " + platform.clientVersion();
        canvas.text(version, 6, menuHeight - 12, Theme.TEXT_MUTED, false);
        int right = menuWidth - 6 - canvas.textWidth(COPYRIGHT);
        // Em janelas estreitas o aviso sobe uma linha, sem cobrir a versão.
        boolean fits = right > 12 + canvas.textWidth(version);
        canvas.text(COPYRIGHT, right, menuHeight - (fits ? 12 : 23), Theme.TEXT_MUTED, false);
    }

    @Override
    public void click(int rawX, int rawY, int button) {
        if (button != 0) {
            return;
        }
        int x = Math.round(rawX / factor);
        int y = Math.round(rawY / factor);
        if (accountHit != null && accountHit.contains(x, y)) {
            platform.click();
            accountHit.action.run();
            return;
        }
        for (Hit hit : hits) {
            if (hit.contains(x, y)) {
                platform.click();
                hit.action.run();
                return;
            }
        }
    }

    @Override
    public boolean key(int code, Key kind) {
        // Esc não fecha a tela inicial.
        if (kind != Key.ESCAPE && platform.menuKeyDown()) {
            platform.open(new MenuView(core));
        }
        return kind == Key.ESCAPE;
    }

    @Override
    public void closed() {
        if (logo != null) {
            logo.release();
            logo = null;
        }
    }
}
