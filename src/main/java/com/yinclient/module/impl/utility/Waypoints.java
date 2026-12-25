package com.yinclient.module.impl.utility;

import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Marcações por servidor: lista no HUD com distância e um feixe no lugar (escondido atrás de blocos). */
public class Waypoints extends HudModule {

    private static final int PADDING = 4;
    private static final int LINE = 10;

    private final KeybindSetting mark = register(new KeybindSetting("Marcar aqui", KeybindSetting.NONE));
    private final KeybindSetting remove = register(new KeybindSetting("Apagar a mais perto", KeybindSetting.NONE));
    private final ColorSetting beam = register(new ColorSetting("Cor do feixe", 0xFF55FFFF));
    private final StringSetting data = register(new StringSetting("Marcações", "", WaypointList.MAX_LENGTH));

    public Waypoints() {
        super("Waypoints", "Marca lugares e mostra a distância até eles.", Category.UTILITY, 1, 55);
    }

    @Override
    public boolean listed(Setting<?> setting) {
        return setting != data && super.listed(setting);
    }

    private static String place() {
        Minecraft mc = Minecraft.getMinecraft();
        String server = mc.getCurrentServerData() == null ? null : mc.getCurrentServerData().serverIP;
        return WaypointList.place(server, Integer.toString(mc.thePlayer.dimension));
    }

    @Override
    protected void onKeyDown(int code) {
        Minecraft mc = Minecraft.getMinecraft();
        if (code == KeybindSetting.NONE || mc.thePlayer == null) {
            return;
        }
        if (code == mark.get()) {
            data.set(WaypointList.add(data.get(), place(), MathHelper.floor_double(mc.thePlayer.posX),
                    MathHelper.floor_double(mc.thePlayer.posY), MathHelper.floor_double(mc.thePlayer.posZ)));
        } else if (code == remove.get()) {
            data.set(WaypointList.removeNearest(data.get(), place(), mc.thePlayer.posX, mc.thePlayer.posZ));
        }
    }

    private List<String> lines() {
        Minecraft mc = Minecraft.getMinecraft();
        List<String> lines = new ArrayList<String>();
        if (mc.thePlayer != null) {
            for (WaypointList.Point p : WaypointList.at(data.get(), place())) {
                if (lines.size() == 8) {
                    break;
                }
                lines.add(WaypointList.describe(p, mc.thePlayer.posX, mc.thePlayer.posZ, mc.thePlayer.rotationYaw));
            }
        }
        if (lines.isEmpty()) {
            lines.add("Sem marcações");
        }
        return lines;
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        int widest = 60;
        for (String line : lines()) {
            widest = Math.max(widest, font.getStringWidth(line));
        }
        return widest + 2 * PADDING;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return lines().size() * LINE + 2 * PADDING - 1;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        box(0, 0, contentWidth(font), contentHeight(font));
        List<String> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            text(font, lines.get(i), PADDING, PADDING + i * LINE);
        }
    }

    @Override
    protected void onRender3D(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (mc.thePlayer == null || viewer == null) {
            return;
        }
        List<WaypointList.Point> points = WaypointList.at(data.get(), place());
        if (points.isEmpty()) {
            return;
        }
        double cameraX = viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks;
        double cameraY = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        double cameraZ = viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks;

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glLineWidth(3.0F);
        try {
            int argb = beam.current();
            GlStateManager.color((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F,
                    (argb >>> 24) / 255F);
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer buffer = tessellator.getWorldRenderer();
            buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
            for (WaypointList.Point p : points) {
                double x = p.x + 0.5 - cameraX;
                double z = p.z + 0.5 - cameraZ;
                buffer.pos(x, p.y - cameraY, z).endVertex();
                buffer.pos(x, p.y + 256 - cameraY, z).endVertex();
            }
            tessellator.draw();
        } finally {
            GL11.glLineWidth(1.0F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
        }
    }
}
