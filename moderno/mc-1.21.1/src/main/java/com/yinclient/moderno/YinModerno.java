package com.yinclient.moderno;

import com.yinclient.moderno.core.YinCore;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;

/** Entrada do client no Minecraft 1.21.1. */
public final class YinModerno implements ClientModInitializer {

    private YinCore core;

    /**
     * Nestas versões a interface usa profundidade, e o chat esconderia o HUD mesmo desenhado depois.
     * Com ela limpa, o HUD fica por cima, como nas versões mais novas.
     */
    private static void front(net.minecraft.client.gui.GuiGraphics graphics) {
        graphics.flush();
        com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
        org.lwjgl.opengl.GL11.glClear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
    }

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
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            if (core != null) {
                front(graphics);
                core.renderHud(new GameCanvas(graphics, Minecraft.getInstance().font),
                        graphics.guiWidth(), graphics.guiHeight());
            }
        });
    }
}
