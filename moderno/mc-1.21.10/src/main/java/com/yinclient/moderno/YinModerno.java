package com.yinclient.moderno;

import com.yinclient.moderno.core.YinCore;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Entrada do client no Minecraft 1.21.10. */
public final class YinModerno implements ClientModInitializer {

    private YinCore core;

    @Override
    public void onInitializeClient() {
        // A fonte do Yin vem como pacote de recursos embutido; o módulo Custom Font liga e desliga.
        FabricLoader.getInstance().getModContainer("yinclient").ifPresent(mod ->
                ResourceManagerHelper.registerBuiltinResourcePack(ResourceLocation.fromNamespaceAndPath("yinclient", "fonte"), mod,
                        Component.literal("Fonte do Yin"), ResourcePackActivationType.DEFAULT_ENABLED));
        GamePlatform platform = new GamePlatform();
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            core = new YinCore(platform);
            platform.attach(core);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (core != null) {
                core.tick();
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (core != null) {
                core.shutdown();
            }
        });
        HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("yinclient", "hud"), (graphics, delta) -> {
            if (core != null) {
                core.renderHud(new GameCanvas(graphics, Minecraft.getInstance().font),
                        graphics.guiWidth(), graphics.guiHeight());
            }
        });
    }
}
