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
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("yinclient", "captura/" + ++count);
        DynamicTexture texture = new DynamicTexture(image);
        // Sem o filtro, imagem reduzida ou ampliada serrilha.
        texture.setFilter(!com.yinclient.moderno.core.Hooks.sharpPicture, false);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new Loaded(id, image.getWidth(), image.getHeight());
    }

    /** O identificador da textura de uma imagem carregada. */
    public static ResourceLocation location(Picture picture) {
        return ((Loaded) picture).id;
    }

    static void draw(GuiGraphics graphics, Picture picture, int x, int y, int width, int height) {
        Loaded loaded = (Loaded) picture;
        if (!loaded.released) {
            // Na 1.21.1 a imagem não liga a transparência sozinha: sem isso, brilhos e bordas saem opacos.
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            graphics.blit(loaded.id, x, y, width, height, 0.0F, 0.0F, loaded.width, loaded.height, loaded.width, loaded.height);
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        }
    }

    /** Ícone do efeito de poção, pelo nome de tradução dele ("effect.minecraft.speed"), em 18x18. */
    static void effect(GuiGraphics graphics, String descriptionId, int x, int y) {
        int dot = descriptionId.indexOf('.');
        int second = dot < 0 ? -1 : descriptionId.indexOf('.', dot + 1);
        if (second < 0) {
            return;
        }
        String space = descriptionId.substring(dot + 1, second);
        String path = descriptionId.substring(second + 1);
        net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath(space, path))
                .ifPresent(effect -> {
                    com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                    com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
                    graphics.blit(x, y, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(effect));
                    com.mojang.blaze3d.systems.RenderSystem.disableBlend();
                });
    }
}
