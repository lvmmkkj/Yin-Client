package com.yinclient.moderno;

import com.mojang.blaze3d.platform.NativeImage;
import com.yinclient.moderno.core.Picture;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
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
        private final ResourceLocation id;
        private final int width;
        private final int height;
        private boolean released;

        private Loaded(ResourceLocation id, int width, int height) {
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
        ResourceLocation id = new ResourceLocation("yinclient", "captura/" + ++count);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
        return new Loaded(id, image.getWidth(), image.getHeight());
    }

    /** O identificador da textura de uma imagem carregada. */
    public static ResourceLocation location(Picture picture) {
        return ((Loaded) picture).id;
    }

    static void draw(GuiGraphics graphics, Picture picture, int x, int y, int width, int height) {
        Loaded loaded = (Loaded) picture;
        if (!loaded.released) {
            // Na 1.20 a imagem não liga a transparência sozinha: sem isso, brilhos e bordas saem opacos.
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            graphics.blit(loaded.id, x, y, width, height, 0.0F, 0.0F, loaded.width, loaded.height, loaded.width, loaded.height);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }
}
