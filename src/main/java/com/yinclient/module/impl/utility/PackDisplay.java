package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.TextHudModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.ResourcePackRepository;

import java.util.List;

/** Nome do pacote de recursos em uso. */
public class PackDisplay extends TextHudModule {

    public PackDisplay() {
        super("Pack Display", "Mostra o pacote de texturas em uso.", Category.VISUAL, 99, 27, "Pacote");
    }

    @Override
    protected String value() {
        List<ResourcePackRepository.Entry> packs =
                Minecraft.getMinecraft().getResourcePackRepository().getRepositoryEntries();
        if (packs.isEmpty()) {
            return "Padrão";
        }
        String name = packs.get(packs.size() - 1).getResourcePackName().replaceAll("(?i)\\.zip$|§.", "");
        return name.length() > 32 ? name.substring(0, 32) : name;
    }

    @Override
    protected String standard(String label, String value) {
        return label + ": " + value;
    }

    @Override
    protected String widestValue() {
        return "Padrão";
    }
}
