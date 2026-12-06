package com.yinclient.moderno;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.ResourceLocation;

/** Ícone do cargo escrito com a fonte própria do client, ao lado do nome sobre a cabeça. */
public final class NameIcon {

    private static final Style STYLE = Style.EMPTY.withFont(new FontDescription.Resource(ResourceLocation.fromNamespaceAndPath("yinclient", "roles")));

    private NameIcon() {
    }

    public static Component of(char glyph) {
        return Component.literal(String.valueOf(glyph)).setStyle(STYLE);
    }
}
