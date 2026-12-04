package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResource;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Reenvia as texturas de vidro do resource pack para o atlas com o miolo limpo,
 * sem precisar recarregar os recursos do jogo.
 */
public class ClearGlass extends Module {

    /** Opacidade mantida no miolo do vidro colorido, para a cor continuar visível. */
    private static final int STAINED_KEEP = 35;

    private final BooleanSetting stained = register(new BooleanSetting("Vidro colorido", true));
    /** Texturas alteradas no momento. */
    private final List<String> changed = new ArrayList<String>();
    private boolean pending;
    private boolean appliedStained;

    public ClearGlass() {
        super("Clear Glass", "Deixa o vidro limpo, só com a moldura.", Category.VISUAL);
    }

    @Override
    protected void onEnable() {
        // Aplicado no tick: ao carregar o perfil, o atlas pode ainda não existir.
        pending = true;
    }

    @Override
    protected void onTick() {
        if (pending || appliedStained != stained.get()) {
            restore();
            apply();
        }
    }

    @Override
    protected void onDisable() {
        restore();
    }

    @Override
    protected void onTexturesReloaded() {
        // O atlas novo já está com as texturas originais.
        changed.clear();
        pending = true;
    }

    private void apply() {
        pending = false;
        appliedStained = stained.get();
        upload("glass", 0);
        if (appliedStained) {
            for (EnumDyeColor color : EnumDyeColor.values()) {
                String name = color == EnumDyeColor.SILVER ? "silver" : color.getName();
                upload("glass_" + name, STAINED_KEEP);
            }
        }
    }

    private void restore() {
        for (String name : new ArrayList<String>(changed)) {
            upload(name, 100);
        }
        changed.clear();
    }

    /** Reenvia uma textura; com 100% de opacidade mantida, devolve a original. */
    private void upload(String name, int keepPercent) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getTextureMapBlocks() == null) {
            return;
        }
        String icon = "minecraft:blocks/" + name;
        TextureAtlasSprite sprite = mc.getTextureMapBlocks().getAtlasSprite(icon);
        if (!icon.equals(sprite.getIconName())) {
            return;
        }
        int size = sprite.getIconWidth();
        ResourceLocation location = new ResourceLocation("minecraft", "textures/blocks/" + name + ".png");
        try {
            IResource resource = mc.getResourceManager().getResource(location);
            BufferedImage image;
            try (InputStream stream = resource.getInputStream()) {
                image = TextureUtil.readBufferedImage(stream);
            }
            // Texturas animadas empilham quadros; só o primeiro é usado.
            if (image.getWidth() != size || image.getHeight() < size || sprite.getIconHeight() != size) {
                return;
            }
            int[] pixels = image.getRGB(0, 0, size, size, null, 0, size);
            if (keepPercent < 100) {
                pixels = GlassPixels.clear(pixels, size, keepPercent);
            }
            int levels = Math.min(mc.gameSettings.mipmapLevels, Integer.numberOfTrailingZeros(size));
            int[][] data = new int[levels + 1][];
            data[0] = pixels;
            data = TextureUtil.generateMipmapData(levels, size, data);
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            TextureUtil.uploadTextureMipmap(data, size, size, sprite.getOriginX(), sprite.getOriginY(),
                    false, false);
            if (keepPercent < 100) {
                changed.add(name);
            }
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Textura de vidro indisponível: " + name, e);
        }
    }
}
