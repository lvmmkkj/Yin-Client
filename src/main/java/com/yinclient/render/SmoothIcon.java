package com.yinclient.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Uma camada de ícone, descrita em um quadro de 16x16 e desenhada com bordas suaves no
 * tamanho exato em que aparece na tela. A camada é branca; a cor é escolhida ao desenhar.
 */
public final class SmoothIcon {

    /** O quadro em que os desenhos são descritos. */
    public static final int GRID = 16;
    /** Resolução usada dentro do mundo, onde o tamanho na tela muda com a distância. */
    private static final int WORLD_PIXELS = 64;
    private static final int MIN_PIXELS = 8;
    /** Alto o bastante para o nome da tela inicial; os ícones pequenos ficam bem abaixo disso. */
    private static final int MAX_PIXELS = 1024;

    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private final Painter painter;
    private final Map<Integer, Integer> textures = new HashMap<Integer, Integer>();

    public SmoothIcon(Painter painter) {
        this.painter = painter;
    }

    /** O desenho em uma imagem quadrada do tamanho pedido. */
    public BufferedImage image(int pixels) {
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        graphics.scale(pixels / (double) GRID, pixels / (double) GRID);
        graphics.setColor(java.awt.Color.WHITE);
        painter.paint(graphics);
        graphics.dispose();
        return image;
    }

    /** Ocupa {@code size} unidades a partir de (x, y), na cor dada. */
    public void draw(float x, float y, float size, int color) {
        int pixels = pixels(size);
        Integer texture = textures.get(pixels);
        if (texture == null) {
            texture = upload(image(pixels));
            textures.put(pixels, texture);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.bindTexture(texture);
        RenderUtils.glColor(color);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, y + size, 0).tex(0, 1).endVertex();
        buffer.pos(x + size, y + size, 0).tex(1, 1).endVertex();
        buffer.pos(x + size, y, 0).tex(1, 0).endVertex();
        buffer.pos(x, y, 0).tex(0, 0).endVertex();
        tessellator.draw();
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Quantos pixels da tela o ícone ocupa agora. */
    private static int pixels(float size) {
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
        // Com perspectiva, o desenho está dentro do mundo.
        if (MATRIX.get(11) != 0) {
            return WORLD_PIXELS;
        }
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        double zoom = Math.sqrt(MATRIX.get(0) * MATRIX.get(0) + MATRIX.get(1) * MATRIX.get(1)
                + MATRIX.get(2) * MATRIX.get(2));
        int scale = Screen.of(Minecraft.getMinecraft()).getScaleFactor();
        return Math.max(MIN_PIXELS, Math.min(MAX_PIXELS, (int) Math.round(size * zoom * scale)));
    }

    private static int upload(BufferedImage image) {
        int size = image.getWidth();
        ByteBuffer pixels = BufferUtils.createByteBuffer(size * size * 4);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                // Branco também no que é transparente, para a borda não escurecer na filtragem.
                pixels.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) (image.getRGB(x, y) >>> 24));
            }
        }
        pixels.flip();
        int texture = GL11.glGenTextures();
        GlStateManager.bindTexture(texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_GENERATE_MIPMAP, GL11.GL_TRUE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, size, size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE,
                pixels);
        return texture;
    }

    public interface Painter {
        void paint(Graphics2D graphics);
    }
}
