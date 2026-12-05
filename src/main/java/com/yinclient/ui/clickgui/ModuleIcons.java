package com.yinclient.ui.clickgui;

import com.yinclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/** Ícone de cada módulo, usando itens do próprio jogo. */
final class ModuleIcons {

    private static final Map<String, ItemStack> ICONS = new HashMap<String, ItemStack>();
    private static final ItemStack FALLBACK = new ItemStack(Items.paper);

    static {
        ICONS.put("ToggleSneak / Sprint", new ItemStack(Items.iron_boots));
        ICONS.put("Fullbright", new ItemStack(Blocks.torch));
        ICONS.put("Keystrokes", new ItemStack(Items.sign));
        ICONS.put("CPS Counter", new ItemStack(Items.wooden_sword));
        ICONS.put("Coordinates", new ItemStack(Items.map));
        ICONS.put("ArmorStatus", new ItemStack(Items.diamond_chestplate));
        ICONS.put("PotionStatus", new ItemStack(Items.potionitem));
        ICONS.put("Ping Display", new ItemStack(Items.repeater));
        ICONS.put("Session Timer", new ItemStack(Items.clock));
        ICONS.put("FOV Changer", new ItemStack(Items.item_frame));
        ICONS.put("Flight Speed", new ItemStack(Items.firework_charge));
        ICONS.put("Screenshot Uploader", new ItemStack(Items.painting));
        ICONS.put("Zoom", new ItemStack(Items.ender_eye));
        ICONS.put("Biome Display", new ItemStack(Blocks.sapling));
        ICONS.put("Direction HUD", new ItemStack(Items.compass));
        ICONS.put("Server Address", new ItemStack(Items.name_tag));
        ICONS.put("Time Changer", new ItemStack(Items.clock));
        ICONS.put("Weather Changer", new ItemStack(Items.snowball));
        ICONS.put("Hurt Cam", new ItemStack(Items.rotten_flesh));
        ICONS.put("Block Overlay", new ItemStack(Blocks.grass));
        ICONS.put("FPS Boost", new ItemStack(Items.redstone));
        ICONS.put("FPS Display", new ItemStack(Items.comparator));
        ICONS.put("Particle Limiter", new ItemStack(Items.blaze_powder));
        ICONS.put("Entity Culling", new ItemStack(Blocks.brick_block));
        ICONS.put("Smart Animations", new ItemStack(Items.lava_bucket));
        ICONS.put("Render Distance Limiter", new ItemStack(Items.painting));
        ICONS.put("Reach Display", new ItemStack(Items.fishing_rod));
        ICONS.put("Combo Counter", new ItemStack(Items.iron_sword));
        ICONS.put("Hitboxes", new ItemStack(Blocks.glass));
        ICONS.put("Crosshair", new ItemStack(Items.arrow));
        ICONS.put("Bossbar", new ItemStack(Items.nether_star));
        ICONS.put("Scoreboard", new ItemStack(Items.paper));
        ICONS.put("Health Tags", new ItemStack(Items.golden_apple));
        ICONS.put("Mouse Strokes", new ItemStack(Items.feather));
        ICONS.put("Clear Water", new ItemStack(Items.water_bucket));
        ICONS.put("Clear Glass", new ItemStack(Blocks.glass_pane));
        ICONS.put("Minimal View Bobbing", new ItemStack(Items.leather_boots));
        ICONS.put("World Info", new ItemStack(Items.book));
        ICONS.put("AutoGG", new ItemStack(Items.cake));
        ICONS.put("Cosmetics", new ItemStack(Items.leather_chestplate));
        ICONS.put("Nick Display", new ItemStack(Items.name_tag));
        ICONS.put("Chat Background", new ItemStack(Items.writable_book));
        ICONS.put("AutoText", new ItemStack(Items.writable_book));
        ICONS.put("Cooldowns", new ItemStack(Items.ender_pearl));
        ICONS.put("Freelook", new ItemStack(Items.spawn_egg));
        ICONS.put("Nick Hider", new ItemStack(Items.skull, 1, 3));
    }

    private ModuleIcons() {
    }

    static void draw(Module module, int x, int y) {
        ItemStack icon = ICONS.containsKey(module.getName()) ? ICONS.get(module.getName()) : FALLBACK;
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(icon, x, y);
        RenderHelper.disableStandardItemLighting();
        // O item grava profundidade; limpá-la impede que cubra o que for desenhado depois.
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.disableDepth();
        GlStateManager.enableAlpha();
    }
}
