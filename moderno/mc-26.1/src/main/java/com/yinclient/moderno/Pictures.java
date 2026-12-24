package com.yinclient.moderno;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.core.Picture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Imagens carregadas pelo client nesta versão do jogo. */
public final class Pictures {

    private static int count;

    private Pictures() {
    }

    private static final class Loaded implements Picture {
        private final Identifier id;
        private final int width;
        private final int height;
        private boolean released;

        private Loaded(Identifier id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }

        @Override
        public int width() {
            return width;
        }

        @Override
        public int height() {
            return height;
        }

        @Override
        public void release() {
            if (!released) {
                released = true;
                Minecraft.getInstance().getTextureManager().release(id);
            }
        }
    }

    public static Picture load(byte[] png) throws IOException {
        NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
        Identifier id = Identifier.fromNamespaceAndPath("yinclient", "captura/" + ++count);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "yin captura", image) {
            {
                // Sem o filtro, imagem reduzida ou ampliada serrilha.
                sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                        .getClampToEdge(com.yinclient.moderno.core.Hooks.sharpPicture
                        ? com.mojang.blaze3d.textures.FilterMode.NEAREST
                        : com.mojang.blaze3d.textures.FilterMode.LINEAR);
            }
        });
        return new Loaded(id, image.getWidth(), image.getHeight());
    }

    /** O identificador da textura de uma imagem carregada. */
    public static Identifier location(Picture picture) {
        return ((Loaded) picture).id;
    }

    static void draw(GuiGraphicsExtractor graphics, Picture picture, int x, int y, int width, int height) {
        Loaded loaded = (Loaded) picture;
        if (!loaded.released) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, loaded.id, x, y, 0.0F, 0.0F, width, height, loaded.width, loaded.height, loaded.width, loaded.height);
        }
    }

    /** Ícone do efeito de poção, pelo nome de tradução dele ("effect.minecraft.speed"), em 18x18. */
    static void effect(GuiGraphicsExtractor graphics, String descriptionId, int x, int y) {
        int dot = descriptionId.indexOf('.');
        int second = dot < 0 ? -1 : descriptionId.indexOf('.', dot + 1);
        if (second < 0) {
            return;
        }
        String space = descriptionId.substring(dot + 1, second);
        String path = descriptionId.substring(second + 1);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(space, "mob_effect/" + path),
                x, y, 18, 18);
    }
}
