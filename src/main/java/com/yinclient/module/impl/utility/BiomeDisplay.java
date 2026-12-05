package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;

public class BiomeDisplay extends TextHudModule {

    public BiomeDisplay() {
        super("Biome Display", "Mostra o bioma em que você está.", Category.UTILITY, 50, 22, "Bioma");
    }

    @Override
    protected String value() {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.theWorld == null || viewer == null) {
            return isPreview() ? "Plains" : "-";
        }
        BlockPos position = new BlockPos(viewer.posX, viewer.posY, viewer.posZ);
        // Fora dos pedaços carregados, o cliente devolveria um bioma inventado.
        if (!mc.theWorld.isBlockLoaded(position)) {
            return "-";
        }
        return mc.theWorld.getBiomeGenForCoords(position).biomeName;
    }

    @Override
    protected String widestValue() {
        return "Extreme Hills";
    }

    @Override
    protected String standard(String label, String value) {
        return label + ": " + value;
    }
}
