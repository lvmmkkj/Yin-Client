package com.yinclient.moderno;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.core.Picture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;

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
        int width = image.getWidth();
        int height = image.getHeight();
        try {
            TextureResources texture = TextureResources.from2dImage(() -> "yin captura", image,
                    com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.yinclient.moderno.core.Hooks.sharpPicture
                        ? com.mojang.renderpearl.api.textures.FilterMode.NEAREST
                        : com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        } finally {
            image.close();
        }
        return new Loaded(id, width, height);
    }

    /** O identificador da textura de uma imagem carregada. */
    public static Identifier location(Picture picture) {
        return ((Loaded) picture).id;
    }

    static void draw(GuiGraphicsExtractor graphics, Picture picture, int x, int y, int width, int height) {
        Loaded loaded = (Loaded) picture;
        if (!loaded.released) {
            graphics.blit(GuiPipeline.TEXTURED, loaded.id, x, y, 0.0F, 0.0F, width, height, loaded.width, loaded.height, loaded.width, loaded.height);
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
        graphics.blitSprite(GuiPipeline.TEXTURED, Identifier.fromNamespaceAndPath(space, "mob_effect/" + path),
                x, y, 18, 18);
    }
}
