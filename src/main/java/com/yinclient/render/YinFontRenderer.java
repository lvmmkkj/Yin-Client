package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Texto com a fonte do Yin (Poppins, licença OFL), no lugar da fonte do Minecraft.
 * Mantém a altura de linha (9) e a linha de base (7) do jogo para que nada saia do lugar.
 * Caracteres que a fonte não tem são desenhados com a fonte do jogo.
 */
public final class YinFontRenderer extends FontRenderer {

    /** Tamanho do "em" em unidades da tela, e onde fica a linha de base. */
    private static final float EM = 9.0F;
    private static final float BASELINE = 7.0F;
    private static final float SHADOW = 0.6F;
    private static final String OBFUSCATED = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final Font regularBase;
    private final Font boldBase;
    private final int[] colors = new int[32];
    private final Random random = new Random();
    /** Páginas de 256 caracteres por estilo, refeitas quando a escala da tela muda. */
    private final Map<Integer, Page> pages = new HashMap<Integer, Page>();
    private int resolution = 2;
    private int scaleKey;

    public YinFontRenderer(Minecraft mc) throws Exception {
        super(mc.gameSettings, new ResourceLocation("textures/font/ascii.png"), mc.getTextureManager(), false);
        regularBase = load("Poppins-Medium.ttf");
        boldBase = load("Poppins-SemiBold.ttf");
        for (int i = 0; i < 32; i++) {
            int j = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + j;
            int g = (i >> 1 & 1) * 170 + j;
            int b = (i & 1) * 170 + j;
            if (i == 6) {
                r += 85;
            }
            if (i >= 16) {
                r /= 4;
                g /= 4;
                b /= 4;
            }
            colors[i] = (r & 255) << 16 | (g & 255) << 8 | b & 255;
        }
    }

    private static Font load(String file) throws Exception {
        InputStream in = YinFontRenderer.class.getResourceAsStream("/assets/yinclient/font/" + file);
        if (in == null) {
            throw new IllegalStateException("fonte ausente: " + file);
        }
        try {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } finally {
            in.close();
        }
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public int drawString(String text, float x, float y, int color, boolean dropShadow) {
        if (text == null) {
            return 0;
        }
        updateResolution();
        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }
        // Como a fonte do jogo: telas como a lista de poções do inventário contam com o alfa religado aqui.
        GlStateManager.enableAlpha();
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableTexture2D();
        float end;
        if (dropShadow) {
            int shadow = (color & 0xFCFCFC) >> 2 | color & 0xFF000000;
            render(text, x + SHADOW, y + SHADOW, shadow, true);
            end = render(text, x, y, color, false);
        } else {
            end = render(text, x, y, color, false);
        }
        if (!blend) {
            GlStateManager.disableBlend();
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        return (int) Math.ceil(end + (dropShadow ? 1 : 0));
    }

    private float render(String text, float x, float y, int color, boolean shadow) {
        float alpha = (color >> 24 & 255) / 255.0F;
        int current = color;
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        boolean obfuscated = false;
        float pos = x;
        setColor(current, alpha);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                int code = "0123456789abcdefklmnor".indexOf(Character.toLowerCase(text.charAt(i + 1)));
                i++;
                if (code < 16) {
                    bold = italic = underline = strike = obfuscated = false;
                    if (code < 0) {
                        code = 15;
                    }
                    current = colors[code + (shadow ? 16 : 0)];
                    setColor(current, alpha);
                } else if (code == 16) {
                    obfuscated = true;
                } else if (code == 17) {
                    bold = true;
                } else if (code == 18) {
                    strike = true;
                } else if (code == 19) {
                    underline = true;
                } else if (code == 20) {
                    italic = true;
                } else {
                    bold = italic = underline = strike = obfuscated = false;
                    current = color;
                    setColor(current, alpha);
                }
                continue;
            }
            if (obfuscated && c != ' ') {
                c = OBFUSCATED.charAt(random.nextInt(OBFUSCATED.length()));
            }
            float start = pos;
            Glyph glyph = glyph(c, bold);
            if (glyph == null) {
                // A fonte do jogo cuida do que a Poppins não tem (símbolos, outros alfabetos).
                super.drawString(String.valueOf(c), pos, y, current & 0xFFFFFF | (int) (alpha * 255) << 24, false);
                pos += super.getCharWidth(c);
                setColor(current, alpha);
                GlStateManager.enableBlend();
            } else {
                drawGlyph(glyph, pos, y, italic);
                pos += glyph.advance;
            }
            if (underline || strike) {
                float lineY = strike ? y + 3.5F : y + BASELINE + 1.0F;
                GlStateManager.disableTexture2D();
                GL11.glBegin(GL11.GL_QUADS);
                GL11.glVertex2f(start, lineY);
                GL11.glVertex2f(start, lineY + 0.75F);
                GL11.glVertex2f(pos, lineY + 0.75F);
                GL11.glVertex2f(pos, lineY);
                GL11.glEnd();
                GlStateManager.enableTexture2D();
            }
        }
        return pos;
    }

    private static void setColor(int color, float alpha) {
        GlStateManager.color((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, alpha);
    }

    private void drawGlyph(Glyph g, float x, float y, boolean italic) {
        if (g.width == 0) {
            return;
        }
        GlStateManager.bindTexture(g.page.texture);
        float left = x + g.offsetX;
        float top = y + BASELINE - g.offsetY;
        float w = g.width / (float) resolution;
        float h = g.height / (float) resolution;
        float skew = italic ? 1.0F : 0.0F;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(g.u0, g.v0);
        GL11.glVertex2f(left + skew, top);
        GL11.glTexCoord2f(g.u0, g.v1);
        GL11.glVertex2f(left, top + h);
        GL11.glTexCoord2f(g.u1, g.v1);
        GL11.glVertex2f(left + w, top + h);
        GL11.glTexCoord2f(g.u1, g.v0);
        GL11.glVertex2f(left + w + skew, top);
        GL11.glEnd();
    }

    @Override
    public void drawSplitString(String text, int x, int y, int wrapWidth, int color) {
        for (Object line : listFormattedStringToWidth(text, wrapWidth)) {
            drawString((String) line, (float) x, (float) y, color, false);
            y += FONT_HEIGHT;
        }
    }

    // ---------------------------------------------------------------- medidas

    @Override
    public int getStringWidth(String text) {
        if (text == null) {
            return 0;
        }
        return (int) Math.ceil(width(text));
    }

    private float width(String text) {
        float total = 0;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                if (code == 'l') {
                    bold = true;
                } else if (code == 'r' || "0123456789abcdef".indexOf(code) >= 0) {
                    bold = false;
                }
                continue;
            }
            total += advance(c, bold);
        }
        return total;
    }

    private float advance(char c, boolean bold) {
        Glyph g = glyph(c, bold);
        return g != null ? g.advance : super.getCharWidth(c);
    }

    @Override
    public int getCharWidth(char c) {
        if (c == '§') {
            return -1;
        }
        return Math.round(advance(c, false));
    }

    @Override
    public String trimStringToWidth(String text, int width, boolean reverse) {
        StringBuilder out = new StringBuilder();
        float total = 0;
        boolean bold = false;
        boolean code = false;
        int start = reverse ? text.length() - 1 : 0;
        int step = reverse ? -1 : 1;
        for (int i = start; i >= 0 && i < text.length(); i += step) {
            char c = text.charAt(i);
            if (code) {
                code = false;
                char k = Character.toLowerCase(c);
                if (k == 'l') {
                    bold = true;
                } else if (k == 'r' || "0123456789abcdef".indexOf(k) >= 0) {
                    bold = false;
                }
            } else if (c == '§') {
                code = true;
            } else {
                total += advance(c, bold);
                if (total > width) {
                    break;
                }
            }
            if (reverse) {
                out.insert(0, c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    // ---------------------------------------------------------------- glifos

    /** A escala da interface define a resolução dos glifos: nítidos em qualquer tamanho de GUI. */
    private void updateResolution() {
        Minecraft mc = Minecraft.getMinecraft();
        int key = mc.displayWidth * 31 + mc.displayHeight * 7 + mc.gameSettings.guiScale;
        if (key == scaleKey) {
            return;
        }
        scaleKey = key;
        int wanted = Math.max(2, Math.min(4, new ScaledResolution(mc).getScaleFactor()));
        if (wanted != resolution) {
            resolution = wanted;
            clear();
        }
    }

    private void clear() {
        for (Page page : pages.values()) {
            if (page.texture > 0) {
                TextureUtil.deleteTexture(page.texture);
            }
        }
        pages.clear();
    }

    private Glyph glyph(char c, boolean bold) {
        int key = (c >> 8) << 1 | (bold ? 1 : 0);
        Page page = pages.get(key);
        if (page == null) {
            page = new Page(c >> 8, bold);
            pages.put(key, page);
        }
        return page.glyphs[c & 255];
    }

    private final class Page {
        final Glyph[] glyphs = new Glyph[256];
        int texture;

        Page(int index, boolean bold) {
            Font font = (bold ? boldBase : regularBase).deriveFont(Font.PLAIN, EM * resolution);
            BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = hints(probe.createGraphics());
            pg.setFont(font);
            FontMetrics metrics = pg.getFontMetrics();
            FontRenderContext context = pg.getFontRenderContext();
            int ascent = metrics.getAscent();
            int cellHeight = ascent + metrics.getDescent() + 4;
            pg.dispose();

            List<Glyph> found = new ArrayList<Glyph>();
            int atlasWidth = 1024;
            int x = 0;
            int y = 0;
            for (int i = 0; i < 256; i++) {
                char c = (char) (index << 8 | i);
                if (c < 32 || c == '§' || !font.canDisplay(c) || Character.isISOControl(c)) {
                    continue;
                }
                float advance = (float) font.createGlyphVector(context, String.valueOf(c)).getGlyphMetrics(0).getAdvance();
                int pad = 2 + resolution;
                int cellWidth = c == ' ' ? 0 : (int) Math.ceil(advance) + pad * 2;
                if (x + cellWidth > atlasWidth) {
                    x = 0;
                    y += cellHeight;
                }
                Glyph g = new Glyph();
                g.page = this;
                g.c = c;
                g.x = x;
                g.y = y;
                g.width = cellWidth;
                g.height = c == ' ' ? 0 : cellHeight;
                g.advance = advance / resolution;
                g.offsetX = -pad / (float) resolution;
                g.offsetY = (ascent + 2) / (float) resolution;
                g.pad = pad;
                glyphs[i] = g;
                found.add(g);
                x += cellWidth;
            }
            if (found.isEmpty()) {
                return;
            }
            int atlasHeight = y + cellHeight;
            BufferedImage image = new BufferedImage(atlasWidth, atlasHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = hints(image.createGraphics());
            g2.setFont(font);
            g2.setColor(Color.WHITE);
            for (Glyph g : found) {
                if (g.width > 0) {
                    g2.drawString(String.valueOf(g.c), g.x + g.pad, g.y + 2 + ascent);
                }
                g.u0 = g.x / (float) atlasWidth;
                g.v0 = g.y / (float) atlasHeight;
                g.u1 = (g.x + g.width) / (float) atlasWidth;
                g.v1 = (g.y + g.height) / (float) atlasHeight;
            }
            g2.dispose();
            texture = TextureUtil.glGenTextures();
            TextureUtil.uploadTextureImageAllocate(texture, image, true, true);
        }
    }

    private static Graphics2D hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    private static final class Glyph {
        Page page;
        char c;
        int x;
        int y;
        int width;
        int height;
        int pad;
        float advance;
        float offsetX;
        float offsetY;
        float u0;
        float v0;
        float u1;
        float v1;
    }
}
